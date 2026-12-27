import AppKit
import ApplicationServices

@_cdecl("bf_diagnose")
public func diagnose() {
    setvbuf(stdout, nil, _IONBF, 0)
    guard let app = NSRunningApplication.runningApplications(withBundleIdentifier: "com.tinyspeck.slackmacgap").first
    else { return print("slack not running") }
    let before = snapshotPasteboard().count
    print("electron=\(isElectron(app)) frontmost=\(app.isActive)")
    for attempt in 1...3 {
        let reported = webAreas(in: app).lazy.compactMap { pageSelection($0) }.first?.text
        let start = Date()
        let copied = copySelection(from: app)
        print("attempt=\(attempt) reported=\(reported?.count ?? -1) copied=\(copied?.count ?? -1) same=\(reported == copied) ms=\(Int(Date().timeIntervalSince(start) * 1000))")
        if copied == nil, !app.isActive { app.activate(); usleep(700_000) }
    }
    print("clipboardItems before=\(before) after=\(snapshotPasteboard().count)")
}
