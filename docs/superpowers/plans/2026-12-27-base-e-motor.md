# Base e motor: plano de implementação

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** App Bifrost com configurações persistidas, apps permitidos, regras de idioma e motor Claude/Codex.

**Architecture:** `core` (KMP, alvo JVM) contém regras, prompts e motores, sem dependência de tela ou de macOS. `app` (Compose Desktop) contém janela, menu da barra e integração nativa em Swift.

**Tech Stack:** Kotlin 2.5.0, Compose 1.13.0, coroutines 1.11.0, serialization 1.13.0, JNA 5.19.1, Swift.

**Spec:** `docs/superpowers/specs/2026-12-27-bifrost-design.md`

## Global Constraints
- macOS 14 ou superior; pacote `dev.bifrost.app`.
- Texto só vai para a CLI após o clique.
- Fora dos apps permitidos, a seleção não é lida nem copiada.
- Sem `!!`, sem `Any`, sem comentários; complexidade máxima 10 por função.

## Review Focus
- Texto que contém `</source_text>` não escapa do delimitador.
- Configuração corrompida vira cópia de segurança e o app abre com o padrão.
- Cancelar ou esgotar o tempo encerra o processo da CLI.
- Espaços e quebras nas pontas da seleção sobrevivem à substituição.
- Processo pré-aquecido que morreu não gera erro ao usuário: um novo é usado.

### Task 1: Domínio (`core/src/commonMain`)
**Produces:** `Language`, `TranslationRule`, `Settings`, `AppScope.allows(bundleId)`, `TextAction`, `Settings.restoreAction(id)`.
- [x] Testes de regras, escopo e ações; implementação; testes verdes.

### Task 2: Prompts e serviço (`core/src/commonMain`)
**Produces:** `TextRequest`, `PromptBuilder.build(request): EnginePrompt`, `TextEngine`, `TextService.run(request): String`, `EngineException(reason)`.
- [x] Testes de delimitador, espaços, vazio e limite de tamanho; implementação; testes verdes.

### Task 3: Persistência e motores (`core/src/jvmMain`)
**Consumes:** `Settings`, `TextEngine`. **Produces:** `SettingsStore(path)`, `ExecutableLocator`, `ClaudeEngine`, `CodexEngine`, `createEngine(kind)`.
- [x] Testes com CLIs falsas: sucesso, sem login, morte do processo, tempo esgotado e cancelamento.
- [x] Teste real opcional com `BIFROST_LIVE=1`.

### Task 4: App (`app`)
**Consumes:** todos acima. Integração nativa vinda do protótipo validado, menu da barra com app atual e apps permitidos, sugestão usando a regra do idioma detectado.
- [x] Empacotar, assinar e abrir; conferir detecção de idioma.
- [ ] Validação manual do Guilherme e remoção de `prototype/`.
