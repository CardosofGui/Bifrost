package dev.bifrost.core

fun createEngine(
    config: EngineConfig,
    apiKey: (origin: String) -> String? = { null },
    locator: ExecutableLocator = ExecutableLocator(),
): TextEngine = when (config) {
    is EngineConfig.BuiltIn -> builtInEngine(config, locator)
    is EngineConfig.Cli -> customEngine(config.cli, locator)
    is EngineConfig.Api -> apiEngine(config.api, apiKey)
}

private fun builtInEngine(config: EngineConfig.BuiltIn, locator: ExecutableLocator): TextEngine {
    val executable = locator.find(config.command) ?: throw EngineException(EngineFailure.NOT_INSTALLED, config.kind.label)
    if (config.model.isNotEmpty() && !isValidModel(config.model)) throw EngineException(EngineFailure.INVALID_CONFIGURATION, config.model)
    if (config.kind == EngineKind.CLAUDE) {
        if (executable.isBatchScript()) throw EngineException(EngineFailure.UNSAFE_SCRIPT, "instale o Claude Code nativo")
        return ClaudeEngine(executable, config.model.ifEmpty { ClaudeModel.HAIKU.id })
    }
    val model = if (config.model.isEmpty()) emptyList() else listOf("--model", config.model)
    return OneShotCliEngine(
        listOf(
            executable.toString(), "exec", "--ephemeral", "--skip-git-repo-check", "--ignore-user-config", "--ignore-rules",
            "--sandbox", "read-only", "-c", "model_reasoning_effort=low",
        ) + model + "-",
    )
}

private val windowsShells = setOf("cmd", "powershell", "pwsh", "wscript", "cscript")

private fun runsThroughShell(words: List<String>): Boolean {
    val program = words.first().substringAfterLast('/').substringAfterLast('\\').lowercase().removeSuffix(".exe")
    return program in windowsShells || words.drop(1).any { word -> listOf(".cmd", ".bat").any { word.endsWith(it, ignoreCase = true) } }
}

private fun customEngine(cli: CustomCli, locator: ExecutableLocator): TextEngine {
    val words = parseCommandLine(cli.commandLine) ?: throw EngineException(EngineFailure.INVALID_CONFIGURATION, cli.name)
    val executable = locator.find(words.first()) ?: throw EngineException(EngineFailure.NOT_INSTALLED, words.first())
    if ((executable.isBatchScript() || runsThroughShell(words)) && words.any { PROMPT_PLACEHOLDER in it }) {
        throw EngineException(EngineFailure.UNSAFE_SCRIPT, "remova $PROMPT_PLACEHOLDER do comando")
    }
    return OneShotCliEngine(listOf(executable.toString()) + words.drop(1))
}

private fun apiEngine(api: ApiConfig, apiKey: (String) -> String?): TextEngine {
    val endpoint = api.endpoint?.takeIf { api.isComplete } ?: throw EngineException(EngineFailure.INVALID_CONFIGURATION)
    return ApiEngine(ApiClient(endpoint) { apiKey(endpoint.origin) }, api.model.trim())
}
