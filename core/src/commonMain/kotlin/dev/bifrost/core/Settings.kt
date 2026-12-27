package dev.bifrost.core

import kotlinx.serialization.Serializable

@Serializable
data class TranslationRule(val source: Language, val target: Language) {
    init {
        require(source != target) { "Origem e destino precisam ser diferentes" }
    }

    fun reversed() = TranslationRule(target, source)
}

enum class EngineKind(val label: String, val command: String) {
    CLAUDE("Claude Code", "claude"),
    CODEX("Codex CLI", "codex"),
}

@Serializable
data class Settings(
    val enabled: Boolean = true,
    val rules: List<TranslationRule> = DEFAULT_RULES,
    val actions: List<TextAction> = BuiltInAction.entries.map(BuiltInAction::original),
    val scope: AppScope = AppScope(),
    val engine: EngineKind = EngineKind.CLAUDE,
    val readByCopying: Boolean = true,
) {
    fun isActiveIn(bundleId: String) = enabled && scope.allows(bundleId)

    fun targetFor(source: Language): Language? = rules.firstOrNull { it.source == source }?.target

    val visibleActions: List<TextAction>
        get() = actions.filter { it.visible }

    fun withRule(rule: TranslationRule, includeReverse: Boolean = false): Settings {
        val added = if (includeReverse) listOf(rule, rule.reversed()) else listOf(rule)
        val replaced = added.map { it.source }.toSet()
        return copy(rules = rules.filterNot { it.source in replaced } + added)
    }

    fun withoutRule(source: Language) = copy(rules = rules.filterNot { it.source == source })

    fun withAction(action: TextAction): Settings {
        val exists = actions.any { it.id == action.id }
        return copy(actions = if (exists) actions.map { if (it.id == action.id) action else it } else actions + action)
    }

    fun withoutAction(id: String) = copy(actions = actions.filterNot { it.id == id && it.builtIn == null })

    fun withRestoredAction(id: String) = copy(
        actions = actions.map { action ->
            val original = action.builtIn?.original()
            if (action.id == id && original != null) original.copy(visible = action.visible) else action
        },
    )

    fun withMissingBuiltIns(): Settings {
        val present = actions.mapNotNull { it.builtIn }.toSet()
        return copy(actions = actions + (BuiltInAction.entries - present).map(BuiltInAction::original))
    }

    companion object {
        val DEFAULT_RULES = listOf(
            TranslationRule(Language.PORTUGUESE, Language.SPANISH),
            TranslationRule(Language.SPANISH, Language.PORTUGUESE),
        )
    }
}
