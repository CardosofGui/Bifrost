package dev.bifrost.app

import dev.bifrost.app.platform.Selection
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import dev.bifrost.app.overlay.OfferContext
import dev.bifrost.app.overlay.Operation
import dev.bifrost.app.overlay.OverlayActions
import dev.bifrost.app.overlay.OverlayContent
import dev.bifrost.app.overlay.OverlayState
import dev.bifrost.app.overlay.toTranslationContext
import dev.bifrost.app.panel.ApiDraft
import dev.bifrost.app.panel.PANEL_HEIGHT
import dev.bifrost.app.panel.PANEL_WIDTH
import dev.bifrost.app.panel.PanelActions
import dev.bifrost.app.panel.PanelContent
import dev.bifrost.app.panel.PanelState
import dev.bifrost.app.panel.Screen
import dev.bifrost.app.platform.PlatformLabels
import dev.bifrost.core.AppRef
import dev.bifrost.core.AppScope
import dev.bifrost.core.BuiltInAction
import dev.bifrost.core.CliModel
import dev.bifrost.core.CustomCli
import dev.bifrost.core.EngineConfig
import dev.bifrost.core.EngineKind
import dev.bifrost.core.Language
import dev.bifrost.core.Settings
import dev.bifrost.core.TextAction
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class ScreenRenderTest {
    private val output = File("build/screens").apply { mkdirs() }
    private val custom = TextAction("topics", "Resumir em tópicos", "Destaca até três pontos.")
    private val ollama = CustomCli("o", "Ollama", "ollama run llama3.2")
    private val settings = Settings(
        customClis = listOf(ollama),
        actions = BuiltInAction.entries.map(BuiltInAction::original) + custom,
        scope = AppScope(allowed = listOf(AppRef("a", "Slack"), AppRef("b", "Notas"), AppRef("c", "Google Chrome"), AppRef("d", "Visual Studio Code"))),
    )
    private val context = OfferContext(
        Selection("Você pode revisar a apresentação até amanhã?", 1, 0.0, 0.0, 10.0, 10.0, editable = true),
        Language.PORTUGUESE, Language.SPANISH,
    )

    private fun render(name: String, width: Int, height: Int, content: @Composable () -> Unit) {
        val scene = ImageComposeScene(width * 2, height * 2, Density(2f), content = content)
        try {
            scene.render(0)
            val data = checkNotNull(scene.render(1_000_000_000).encodeToData())
            File(output, "$name.png").writeBytes(data.bytes)
        } finally {
            scene.close()
        }
    }

    private fun overlay(name: String, state: OverlayState) {
        var measured = IntSize.Zero
        render("overlay-$name", 470, 480) { OverlayContent(state, NoOverlayActions) { measured = it } }
        assertTrue(measured.width in 1..940 && measured.height in 1..960, "$name mediu $measured")
    }

    @Test
    fun overlayStatesFit() {
        val translate = Operation.Translate(Language.SPANISH)
        overlay("offer", OverlayState.Offer(context))
        overlay("languages", OverlayState.ChooseLanguage(context))
        overlay("actions", OverlayState.ChooseAction(context, settings.visibleActions))
        overlay("working", OverlayState.Working(context, translate))
        overlay("result", OverlayState.Result(context, translate, "¿Puedes revisar la presentación para mañana?"))
        overlay("long", OverlayState.Result(context, Operation.Improve(settings.actions[2]), "Pode revisar os slides até amanhã? ".repeat(40)))
        val improved = OverlayState.Result(context, Operation.Improve(settings.actions[0]), "Você poderia revisar a apresentação até amanhã, por favor?")
        overlay("improved", improved)
        overlay("improved-translated", OverlayState.Result(improved.toTranslationContext(null), translate, "¿Podría revisar la presentación para mañana, por favor?"))
        val translated = OverlayState.Result(context, translate, "¿Puedes revisar la presentación para mañana?")
        overlay("editing", OverlayState.Editing(translated))
        overlay("changed", translated.copy(notice = "A seleção mudou. Copie o texto ou selecione o original de novo."))
        overlay("failure", OverlayState.Failure(context, translate, "Faça login na CLI pelo Terminal"))
    }

    @Test
    fun panelScreensRender() {
        val edited = BuiltInAction.SHORTER.original().copy(instructions = "Encurte o texto sem perder a ideia central. Use no máximo duas frases.")
        val screens = mapOf(
            "home" to Screen.Home, "rule" to Screen.Rule(settings.rules.first()), "actions" to Screen.Actions,
            "new-action" to Screen.ActionEditor(null), "edit-action" to Screen.ActionEditor(edited), "agent" to Screen.Agent,
            "agent-api" to Screen.AgentApi, "cli-editor" to Screen.CliEditor(ollama),
            "model-claude" to Screen.Model(EngineKind.CLAUDE), "model-codex" to Screen.Model(EngineKind.CODEX),
            "apps" to Screen.Apps, "preferences" to Screen.Preferences,
        )
        screens.forEach { (name, target) ->
            val state = PanelState(PlatformLabels.MAC).apply {
                settings = this@ScreenRenderTest.settings
                screen = target
                installedCommands = setOf(EngineConfig.Claude, EngineConfig.Codex)
                codexModels = (1..9).map { CliModel("gpt-$it", "GPT-$it") }
                apiDraft = ApiDraft("https://api.exemplo.com/v1", "modelo-rapido", "segredo")
                runningApps = listOf(AppRef("p", "Paseo"), AppRef("a", "Slack"), AppRef("s", "Safari"))
            }
            render("panel-$name", PANEL_WIDTH, PANEL_HEIGHT) { PanelContent(state, NoPanelActions) }
        }
    }
}

internal object NoOverlayActions : OverlayActions {
    override fun translate(result: OverlayState.Result) = Unit
    override fun improve(result: OverlayState.Result) = Unit
    override fun edit(result: OverlayState.Result) = Unit
    override fun finishEditing(result: OverlayState.Result) = Unit
    override fun goBack(context: OfferContext) = Unit
    override fun chooseLanguage(context: OfferContext) = Unit
    override fun chooseAction(context: OfferContext) = Unit
    override fun run(context: OfferContext, operation: Operation) = Unit
    override fun replace(result: OverlayState.Result) = Unit
    override fun copy(result: OverlayState.Result) = Unit
    override fun createAction() = Unit
    override fun manageActions() = Unit
    override fun close() = Unit
}

private object NoPanelActions : PanelActions {
    override fun change(transform: (Settings) -> Settings) = Unit
    override fun open(screen: Screen) = Unit
    override fun testConnection(config: EngineConfig) = Unit
    override fun editApi(draft: ApiDraft) = Unit
    override fun testApi() = Unit
    override fun loadModels() = Unit
    override fun connectApi() = Unit
    override fun forgetApiKey() = Unit
    override fun setLoginItem(enabled: Boolean) = Unit
    override fun close() = Unit
    override fun quit() = Unit
}
