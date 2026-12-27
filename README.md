# Bifrost

Traduz e melhora o texto selecionado em qualquer app, usando a CLI de IA instalada no computador.

## Instalar
Baixe a versão mais recente em **Releases**.
- **Mac (Apple Silicon, macOS 14+)**: `.dmg`. Arraste para Aplicativos e autorize em Ajustes > Privacidade e Segurança > Acessibilidade.
- **Windows (x64, 10 1809+)**: `.exe`. O instalador não é assinado; no aviso do SmartScreen, use Mais informações > Executar assim mesmo.

O Claude Code (instalação nativa) ou o Codex CLI precisa estar instalado e com login feito.

## Desenvolver
- Testes: `./gradlew :core:jvmTest :app:test`
- Mac: `./build-dmg.sh`
- Windows: `gradlew.bat :app:packageExe`, ou o workflow `windows`

Design e planos em `docs/superpowers`.
