package dev.bifrost.app

import dev.bifrost.core.AppRef
import dev.bifrost.core.EngineKind
import dev.bifrost.core.ScopeMode
import dev.bifrost.core.Settings
import dev.bifrost.core.SettingsStore
import java.awt.BasicStroke
import java.awt.CheckboxMenuItem
import java.awt.Color
import java.awt.Menu
import java.awt.MenuItem
import java.awt.PopupMenu
import java.awt.RenderingHints
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.image.BufferedImage

class BifrostTray(
    private val store: SettingsStore,
    private val onSettingsChanged: () -> Unit,
    private val onQuit: () -> Unit,
) {
    private val menu = PopupMenu()
    private var activeApp: AppRef? = null

    fun install() {
        SystemTray.getSystemTray().add(TrayIcon(icon(), "Bifrost", menu))
        rebuild()
    }

    fun showActiveApp(app: AppRef?) {
        activeApp = app
        rebuild()
    }

    private fun rebuild() {
        val settings = store.settings.value
        menu.removeAll()
        menu.add(option("Bifrost ativo", settings.enabled) { current, on -> current.copy(enabled = on) })
        activeApp?.let { menu.add(appOption(it, "Usar no ${it.name}", settings)) }
        menu.addSeparator()
        menu.add(appsMenu(settings))
        menu.add(engineMenu(settings))
        menu.addSeparator()
        menu.add(MenuItem("Sair do Bifrost").apply { addActionListener { onQuit() } })
    }

    private fun appsMenu(settings: Settings) = Menu("Apps").apply {
        add(modeOption("Só nos apps escolhidos", ScopeMode.ONLY_SELECTED, settings))
        add(modeOption("Em todos, exceto os escolhidos", ScopeMode.ALL_EXCEPT_SELECTED, settings))
        addSeparator()
        if (settings.scope.listed.isEmpty()) add(MenuItem("Nenhum app escolhido").apply { isEnabled = false })
        settings.scope.listed.sortedBy { it.name.lowercase() }.forEach { app ->
            add(MenuItem("Remover ${app.name}").apply {
                addActionListener {
                    change { it.copy(scope = it.scope.withoutApp(app)) }
                }
            })
        }
    }

    private fun engineMenu(settings: Settings) = Menu("Agente de IA").apply {
        EngineKind.entries.forEach { kind ->
            add(option(kind.label, settings.engine == kind) { current, _ -> current.copy(engine = kind) })
        }
    }

    private fun modeOption(label: String, mode: ScopeMode, settings: Settings) =
        option(label, settings.scope.mode == mode) { current, _ ->
            current.copy(scope = current.scope.copy(mode = mode))
        }

    private fun appOption(app: AppRef, label: String, settings: Settings) =
        option(label, settings.scope.allows(app.bundleId)) { current, on ->
            current.copy(scope = current.scope.withAllowed(app, on))
        }

    private fun option(label: String, checked: Boolean, onToggle: (Settings, Boolean) -> Settings) =
        CheckboxMenuItem(label, checked).apply {
            addItemListener { change { current -> onToggle(current, state) } }
        }

    private fun change(transform: (Settings) -> Settings) {
        store.update(transform)
        rebuild()
        onSettingsChanged()
    }

    private fun icon() = BufferedImage(36, 36, BufferedImage.TYPE_INT_ARGB).apply {
        createGraphics().run {
            setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            color = Color(0xBEAEFF)
            stroke = BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
            listOf(4, 9, 14).forEach { inset ->
                val width = 36 - inset * 2
                drawArc(inset, inset + 3, width, width, 0, 180)
                drawLine(inset, 21, inset, 29)
                drawLine(36 - inset, 21, 36 - inset, 29)
            }
            dispose()
        }
    }
}
