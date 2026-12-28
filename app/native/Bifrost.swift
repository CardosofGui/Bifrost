import AppKit
import ApplicationServices
import Carbon.HIToolbox
import NaturalLanguage
import Security
import ServiceManagement

private let minimumLanguageConfidence = 0.8
private let messagingTimeout: Float = 0.5
private let textRoles: Set<String> = [kAXTextAreaRole, kAXTextFieldRole, kAXComboBoxRole]
private let syntheticEventMark: Int64 = 0x42464F53
private let selectionKeys: Set<UInt16> = [115, 116, 119, 121, 123, 124, 125, 126]
private let selectAllKey: UInt16 = 0
private var observers: [Any] = []
private var shortcutHandler: (() -> Void)?
private var mouseDownLocation = NSPoint.zero

private enum WatchEvent: Int32 {
    case selectionMayHaveChanged = 0
    case userInteracted = 1
    case activeAppChanged = 2
    case shortcutPressed = 3
    case selectedAll = 4
}

private struct ActiveApp: Encodable {
    let pid: Int32
    let bundleId: String
    let name: String
}

private struct Selection: Encodable {
    let text: String
    let pid: Int32
    let x: Double
    let y: Double
    let width: Double
    let height: Double
    let editable: Bool
}

private struct SelectedText {
    let text: String
    let bounds: CGRect
    let editable: Bool
}

private func attribute(_ element: AXUIElement, _ name: String) -> CFTypeRef? {
    var value: CFTypeRef?
    return AXUIElementCopyAttributeValue(element, name as CFString, &value) == .success ? value : nil
}

private func focusedElement(of app: NSRunningApplication) -> AXUIElement? {
    let root = AXUIElementCreateApplication(app.processIdentifier)
    AXUIElementSetMessagingTimeout(root, messagingTimeout)
    guard let value = attribute(root, kAXFocusedUIElementAttribute),
          CFGetTypeID(value) == AXUIElementGetTypeID() else { return nil }
    return unsafeDowncast(value, to: AXUIElement.self)
}

private func isSecure(_ element: AXUIElement) -> Bool {
    attribute(element, kAXSubroleAttribute) as? String == kAXSecureTextFieldSubrole
}

private func parameterized(_ element: AXUIElement, _ name: String, _ parameter: CFTypeRef) -> CFTypeRef? {
    var value: CFTypeRef?
    let status = AXUIElementCopyParameterizedAttributeValue(element, name as CFString, parameter, &value)
    return status == .success ? value : nil
}

private func rect(from value: CFTypeRef?) -> CGRect {
    let pointer = CGRect(origin: CGEvent(source: nil)?.location ?? .zero, size: .zero)
    guard let value, CFGetTypeID(value) == AXValueGetTypeID() else { return pointer }
    var result = CGRect.zero
    AXValueGetValue(unsafeDowncast(value, to: AXValue.self), .cgRect, &result)
    return result.isEmpty ? pointer : result
}

private func isEditable(_ element: AXUIElement) -> Bool {
    guard let role = attribute(element, kAXRoleAttribute) as? String, textRoles.contains(role) else { return false }
    return [kAXValueAttribute, kAXSelectedTextAttribute].contains { name in
        var settable = DarwinBoolean(false)
        AXUIElementIsAttributeSettable(element, name as CFString, &settable)
        return settable.boolValue
    }
}

private func fieldSelection(_ element: AXUIElement) -> SelectedText? {
    guard let text = attribute(element, kAXSelectedTextAttribute) as? String, !text.isEmpty else { return nil }
    let bounds = attribute(element, kAXSelectedTextRangeAttribute)
        .flatMap { parameterized(element, kAXBoundsForRangeParameterizedAttribute, $0) }
    return SelectedText(text: text, bounds: rect(from: bounds), editable: isEditable(element))
}

private func pageSelection(_ element: AXUIElement) -> SelectedText? {
    guard let range = attribute(element, "AXSelectedTextMarkerRange"),
          let text = parameterized(element, "AXStringForTextMarkerRange", range) as? String, !text.isEmpty
    else { return nil }
    let bounds = parameterized(element, "AXBoundsForTextMarkerRange", range)
    return SelectedText(text: text, bounds: rect(from: bounds), editable: false)
}

private func enclosingWebArea(_ element: AXUIElement) -> AXUIElement? {
    var current = element
    for _ in 0..<60 {
        if attribute(current, kAXRoleAttribute) as? String == "AXWebArea" { return current }
        guard let parent = attribute(current, kAXParentAttribute), CFGetTypeID(parent) == AXUIElementGetTypeID()
        else { return nil }
        current = unsafeDowncast(parent, to: AXUIElement.self)
    }
    return nil
}

private func elementUnderPointer(in app: NSRunningApplication) -> AXUIElement? {
    guard let location = CGEvent(source: nil)?.location else { return nil }
    var element: AXUIElement?
    let root = AXUIElementCreateApplication(app.processIdentifier)
    AXUIElementSetMessagingTimeout(root, messagingTimeout)
    AXUIElementCopyElementAtPosition(root, Float(location.x), Float(location.y), &element)
    return element
}

private func firstSelection(in pages: [AXUIElement]) -> SelectedText? {
    pages.lazy.compactMap { pageSelection($0) ?? fieldSelection($0) }.first
}

private func isDeliberateScroll(_ event: NSEvent) -> Bool {
    event.momentumPhase.isEmpty && abs(event.scrollingDeltaY) >= 3
}

private func webAreas(in app: NSRunningApplication) -> [AXUIElement] {
    let root = AXUIElementCreateApplication(app.processIdentifier)
    AXUIElementSetMessagingTimeout(root, messagingTimeout)
    guard let window = attribute(root, kAXFocusedWindowAttribute) ?? attribute(root, kAXMainWindowAttribute)
            ?? (attribute(root, kAXWindowsAttribute) as? [AXUIElement])?.first,
          CFGetTypeID(window) == AXUIElementGetTypeID() else { return [] }
    var queue = [unsafeDowncast(window, to: AXUIElement.self)]
    var areas: [AXUIElement] = []
    var index = 0
    while index < queue.count, index < 300 {
        let element = queue[index]
        index += 1
        if attribute(element, kAXRoleAttribute) as? String == "AXWebArea" {
            areas.append(element)
        } else {
            queue += attribute(element, kAXChildrenAttribute) as? [AXUIElement] ?? []
        }
    }
    return areas
}

private func frame(of element: AXUIElement) -> CGRect? {
    guard let position = attribute(element, kAXPositionAttribute), CFGetTypeID(position) == AXValueGetTypeID(),
          let size = attribute(element, kAXSizeAttribute), CFGetTypeID(size) == AXValueGetTypeID() else { return nil }
    var origin = CGPoint.zero
    var extent = CGSize.zero
    AXValueGetValue(unsafeDowncast(position, to: AXValue.self), .cgPoint, &origin)
    AXValueGetValue(unsafeDowncast(size, to: AXValue.self), .cgSize, &extent)
    return extent.width > 0 && extent.height > 0 ? CGRect(origin: origin, size: extent) : nil
}

private func copiedSelection(from app: NSRunningApplication, field: AXUIElement) -> SelectedText? {
    copySelection(from: app).map { SelectedText(text: $0, bounds: frame(of: field) ?? rect(from: nil), editable: true) }
}

private func anchored(_ selection: SelectedText, to field: AXUIElement) -> SelectedText {
    guard selection.editable, let bounds = frame(of: field) else { return selection }
    return SelectedText(text: selection.text, bounds: bounds, editable: true)
}

private func findSelection(in app: NSRunningApplication, allowCopy: Bool, preferCopy: Bool) -> SelectedText? {
    let focused = focusedElement(of: app)
    if let focused {
        if isSecure(focused) { return nil }
        if preferCopy, allowCopy, isElectron(app), isEditable(focused) { return copiedSelection(from: app, field: focused) }
        if let selection = fieldSelection(focused) { return preferCopy ? anchored(selection, to: focused) : selection }
    }
    if isElectron(app) {
        guard allowCopy, focused.map(isEditable) != true else { return nil }
        return copySelection(from: app).map { SelectedText(text: $0, bounds: rect(from: nil), editable: false) }
    }
    let nearby = [focused, elementUnderPointer(in: app)].compactMap { $0 }.compactMap(enclosingWebArea)
    return firstSelection(in: nearby) ?? firstSelection(in: webAreas(in: app))
}

private func enableAccessibilityTree(of app: NSRunningApplication?) {
    guard let app else { return }
    let root = AXUIElementCreateApplication(app.processIdentifier)
    AXUIElementSetMessagingTimeout(root, messagingTimeout)
    AXUIElementSetAttributeValue(root, "AXManualAccessibility" as CFString, kCFBooleanTrue)
}

private func isSelectionGesture(_ event: NSEvent) -> Bool {
    let modifiers = event.modifierFlags
    let location = NSEvent.mouseLocation
    let distance = hypot(location.x - mouseDownLocation.x, location.y - mouseDownLocation.y)
    return distance > 3 || event.clickCount >= 2 || modifiers.contains(.shift)
}

private func postCommandKey(_ key: CGKeyCode, to pid: pid_t) {
    for isDown in [true, false] {
        let event = CGEvent(keyboardEventSource: nil, virtualKey: key, keyDown: isDown)
        event?.flags = .maskCommand
        event?.setIntegerValueField(.eventSourceUserData, value: syntheticEventMark)
        event?.postToPid(pid)
    }
}

private func snapshotPasteboard() -> [NSPasteboardItem] {
    (NSPasteboard.general.pasteboardItems ?? []).map { source in
        let copy = NSPasteboardItem()
        for type in source.types {
            if let data = source.data(forType: type) { copy.setData(data, forType: type) }
        }
        return copy
    }
}

private func restorePasteboard(_ items: [NSPasteboardItem]) {
    NSPasteboard.general.clearContents()
    if !items.isEmpty { NSPasteboard.general.writeObjects(items) }
}

private func isElectron(_ app: NSRunningApplication) -> Bool {
    guard let bundle = app.bundleURL else { return false }
    let framework = bundle.appendingPathComponent("Contents/Frameworks/Electron Framework.framework")
    return FileManager.default.fileExists(atPath: framework.path)
}

private func copySelection(from app: NSRunningApplication) -> String? {
    let pasteboard = NSPasteboard.general
    let saved = snapshotPasteboard()
    let original = pasteboard.changeCount
    postCommandKey(8, to: app.processIdentifier)
    for _ in 0..<30 {
        usleep(10_000)
        guard pasteboard.changeCount != original else { continue }
        usleep(20_000)
        let text = pasteboard.string(forType: .string)
        restorePasteboard(saved)
        return text?.isEmpty == false ? text : nil
    }
    return nil
}

private func isSynthetic(_ event: NSEvent) -> Bool {
    event.cgEvent?.getIntegerValueField(.eventSourceUserData) == syntheticEventMark
}

private func replaceDirectly(_ element: AXUIElement, with text: String) -> Bool {
    var settable = DarwinBoolean(false)
    AXUIElementIsAttributeSettable(element, kAXSelectedTextAttribute as CFString, &settable)
    guard settable.boolValue, let before = attribute(element, kAXValueAttribute) as? String else { return false }
    guard AXUIElementSetAttributeValue(element, kAXSelectedTextAttribute as CFString, text as CFString) == .success
    else { return false }
    usleep(60_000)
    return attribute(element, kAXValueAttribute) as? String != before
}

private func replaceByPasting(_ text: String, in pid: pid_t) {
    let saved = snapshotPasteboard()
    NSPasteboard.general.clearContents()
    NSPasteboard.general.setString(text, forType: .string)
    let ownChange = NSPasteboard.general.changeCount
    postCommandKey(9, to: pid)
    usleep(400_000)
    if NSPasteboard.general.changeCount == ownChange { restorePasteboard(saved) }
}

private func encoded(_ value: some Encodable) -> UnsafeMutablePointer<CChar>? {
    guard let data = try? JSONEncoder().encode(value), let json = String(data: data, encoding: .utf8) else { return nil }
    return strdup(json)
}

@_cdecl("bf_is_trusted")
public func isTrusted(_ prompt: Bool) -> Bool {
    AXIsProcessTrustedWithOptions(["AXTrustedCheckOptionPrompt": prompt] as CFDictionary)
}

@_cdecl("bf_active_app")
public func activeApp() -> UnsafeMutablePointer<CChar>? {
    guard let app = NSWorkspace.shared.frontmostApplication, let bundleId = app.bundleIdentifier else { return nil }
    return encoded(ActiveApp(pid: app.processIdentifier, bundleId: bundleId, name: app.localizedName ?? bundleId))
}

@_cdecl("bf_running_apps")
public func runningApps() -> UnsafeMutablePointer<CChar>? {
    let apps = NSWorkspace.shared.runningApplications.compactMap { app -> ActiveApp? in
        guard app.activationPolicy == .regular, let bundleId = app.bundleIdentifier else { return nil }
        return ActiveApp(pid: app.processIdentifier, bundleId: bundleId, name: app.localizedName ?? bundleId)
    }
    return encoded(apps)
}

@_cdecl("bf_activate")
public func activate() {
    DispatchQueue.main.async { NSApp.activate(ignoringOtherApps: true) }
}

@_cdecl("bf_activate_app")
public func activateApp(_ pid: Int32) {
    DispatchQueue.main.async {
        guard let app = NSRunningApplication(processIdentifier: pid) else { return }
        NSApp.yieldActivation(to: app)
        app.activate()
    }
}

@_cdecl("bf_is_already_running")
public func isAlreadyRunning() -> Bool {
    guard let bundleId = Bundle.main.bundleIdentifier, bundleId == "dev.bifrost.app" else { return false }
    return NSRunningApplication.runningApplications(withBundleIdentifier: bundleId).contains { $0.processIdentifier != getpid() }
}

@_cdecl("bf_login_item_status")
public func loginItemStatus() -> Int32 {
    switch SMAppService.mainApp.status {
    case .enabled: return 1
    case .requiresApproval: return 2
    default: return 0
    }
}

@_cdecl("bf_set_login_item")
public func setLoginItem(_ enabled: Bool) -> Bool {
    do {
        if enabled { try SMAppService.mainApp.register() } else { try SMAppService.mainApp.unregister() }
        return true
    } catch {
        NSLog("Bifrost: início automático falhou: %@", error.localizedDescription)
        return false
    }
}

@_cdecl("bf_register_shortcut")
public func registerShortcut(_ callback: @escaping @convention(c) (Int32) -> Void) {
    DispatchQueue.main.async {
        shortcutHandler = { callback(WatchEvent.shortcutPressed.rawValue) }
        var type = EventTypeSpec(eventClass: OSType(kEventClassKeyboard), eventKind: UInt32(kEventHotKeyPressed))
        InstallEventHandler(GetEventDispatcherTarget(), { _, _, _ in
            shortcutHandler?()
            return noErr
        }, 1, &type, nil, nil)
        var reference: EventHotKeyRef?
        let identifier = EventHotKeyID(signature: OSType(0x42464F53), id: 1)
        let status = RegisterEventHotKey(
            UInt32(kVK_Space), UInt32(optionKey), identifier, GetEventDispatcherTarget(), 0, &reference)
        if status != noErr { NSLog("Bifrost: atalho indisponível (%d)", status) }
    }
}

private func secretQuery(_ account: UnsafePointer<CChar>) -> [CFString: Any] {
    [
        kSecClass: kSecClassGenericPassword,
        kSecAttrService: "dev.bifrost.app.api-key",
        kSecAttrAccount: String(cString: account),
    ]
}

@_cdecl("bf_read_secret")
public func readSecret(_ account: UnsafePointer<CChar>) -> UnsafeMutablePointer<CChar>? {
    var query = secretQuery(account)
    query[kSecReturnData] = true
    query[kSecMatchLimit] = kSecMatchLimitOne
    var result: CFTypeRef?
    guard SecItemCopyMatching(query as CFDictionary, &result) == errSecSuccess,
          let data = result as? Data, let secret = String(data: data, encoding: .utf8) else { return nil }
    return strdup(secret)
}

@_cdecl("bf_save_secret")
public func saveSecret(_ account: UnsafePointer<CChar>, _ secret: UnsafePointer<CChar>) -> Bool {
    let query = secretQuery(account)
    let data = Data(String(cString: secret).utf8)
    let status = SecItemUpdate(query as CFDictionary, [kSecValueData: data] as CFDictionary)
    if status == errSecSuccess { return true }
    guard status == errSecItemNotFound else { return false }
    return SecItemAdd(query.merging([kSecValueData: data]) { $1 } as CFDictionary, nil) == errSecSuccess
}

@_cdecl("bf_delete_secret")
public func deleteSecret(_ account: UnsafePointer<CChar>) {
    SecItemDelete(secretQuery(account) as CFDictionary)
}

@_cdecl("bf_prepare_app")
public func prepareApp(_ pid: Int32) {
    enableAccessibilityTree(of: NSRunningApplication(processIdentifier: pid))
}

@_cdecl("bf_detect_language")
public func detectLanguage(
    _ text: UnsafePointer<CChar>, _ supported: UnsafePointer<CChar>, _ preferred: UnsafePointer<CChar>
) -> UnsafeMutablePointer<CChar>? {
    let languages = { (codes: UnsafePointer<CChar>) in
        String(cString: codes).split(separator: ",").map { NLLanguage(String($0)) }
    }
    let recognizer = NLLanguageRecognizer()
    let likely = Set(languages(preferred))
    recognizer.languageConstraints = languages(supported)
    recognizer.languageHints = Dictionary(
        uniqueKeysWithValues: languages(supported).map { ($0, likely.contains($0) ? 1.0 : 0.2) })
    recognizer.processString(String(cString: text))
    let hypotheses = recognizer.languageHypotheses(withMaximum: languages(supported).count)
    guard let best = hypotheses.max(by: { $0.value < $1.value }) else { return nil }
    if best.value >= minimumLanguageConfidence || likely.contains(best.key) { return strdup(best.key.rawValue) }
    let preferredMatch = hypotheses.filter { likely.contains($0.key) }.max { $0.value < $1.value }
    return strdup((preferredMatch ?? best).key.rawValue)
}

@_cdecl("bf_read_selection")
public func readSelection(_ pid: Int32, _ allowCopy: Bool, _ preferCopy: Bool) -> UnsafeMutablePointer<CChar>? {
    guard let app = NSWorkspace.shared.frontmostApplication,
          app.processIdentifier == pid, pid != getpid(),
          let found = findSelection(in: app, allowCopy: allowCopy, preferCopy: preferCopy) else { return nil }
    let selection = Selection(
        text: found.text, pid: app.processIdentifier,
        x: found.bounds.minX, y: found.bounds.minY, width: found.bounds.width, height: found.bounds.height,
        editable: found.editable)
    return encoded(selection)
}

@_cdecl("bf_free")
public func freeString(_ pointer: UnsafeMutablePointer<CChar>?) {
    free(pointer)
}

@_cdecl("bf_replace_selection")
public func replaceSelection(_ text: UnsafePointer<CChar>, _ pid: Int32, _ forcePaste: Bool) -> Int32 {
    guard let app = NSRunningApplication(processIdentifier: pid),
          let element = focusedElement(of: app), !isSecure(element) else { return 0 }
    let replacement = String(cString: text)
    if !forcePaste, replaceDirectly(element, with: replacement) { return 1 }
    replaceByPasting(replacement, in: pid)
    return 2
}

@_cdecl("bf_copy")
public func copyText(_ text: UnsafePointer<CChar>) {
    NSPasteboard.general.clearContents()
    NSPasteboard.general.setString(String(cString: text), forType: .string)
}

private func keyboardSelection(_ event: NSEvent) -> WatchEvent? {
    guard event.type == .keyDown else { return nil }
    let modifiers = event.modifierFlags
    if modifiers.contains(.command), !modifiers.contains(.shift), event.keyCode == selectAllKey { return .selectedAll }
    return modifiers.contains(.shift) && selectionKeys.contains(event.keyCode) ? .selectionMayHaveChanged : nil
}

@_cdecl("bf_watch")
public func watch(_ callback: @escaping @convention(c) (Int32) -> Void) {
    let notify = { (event: WatchEvent) in callback(event.rawValue) }
    DispatchQueue.main.async {
        let gestures = NSEvent.addGlobalMonitorForEvents(matching: [.leftMouseUp]) { event in
            if !isSynthetic(event), isSelectionGesture(event) { notify(.selectionMayHaveChanged) }
        }
        let interactions = NSEvent.addGlobalMonitorForEvents(
            matching: [.leftMouseDown, .rightMouseDown, .keyDown, .scrollWheel]
        ) { event in
            if isSynthetic(event) { return }
            if event.type == .scrollWheel, !isDeliberateScroll(event) { return }
            if event.type == .leftMouseDown { mouseDownLocation = NSEvent.mouseLocation }
            notify(.userInteracted)
            if let selection = keyboardSelection(event) { notify(selection) }
        }
        let center = NSWorkspace.shared.notificationCenter
        let changes = [
            NSWorkspace.didActivateApplicationNotification,
            NSWorkspace.didTerminateApplicationNotification,
            NSWorkspace.didHideApplicationNotification,
            NSWorkspace.activeSpaceDidChangeNotification,
        ].map { name in
            center.addObserver(forName: name, object: nil, queue: .main) { _ in
                notify(.activeAppChanged)
            }
        }
        observers = [gestures, interactions].compactMap { $0 } + changes
    }
}
