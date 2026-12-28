<div align="center">

<img src="docs/images/icon.png" width="128" alt="Ícone do Bifrost">

# Bifrost

**Selecione um texto em qualquer app. Traduza ou melhore a escrita ali mesmo.**

<a href="../../releases/latest"><img src="docs/images/badges/versao.svg" height="24" alt="Versão 1.4.0"></a>
<img src="docs/images/badges/macos.svg" height="24" alt="macOS 14 ou superior">
<img src="docs/images/badges/windows.svg" height="24" alt="Windows 10 ou superior">
<img src="docs/images/badges/kotlin.svg" height="24" alt="Kotlin com Compose Desktop">

[Baixar](../../releases/latest) · [Como usar](#como-usar) · [Privacidade](#privacidade) · [Desenvolver](#desenvolver)

<br>

<img src="docs/images/sugestao.png" width="414" alt="Sugestão com os botões Traduzir para espanhol e Melhorar">

<br><br>

<img src="docs/images/traducao.png" width="448" alt="Tradução pronta, com os botões Copiar e Substituir">

</div>

## O que ele faz

O Bifrost fica em segundo plano, na barra do Mac ou na bandeja do Windows. Quando você seleciona um texto, ele aparece ao lado com a ação certa, sem tirar você do app em que está.

- **Tradução por regras:** português vira espanhol, espanhol vira português, ou o par que você definir entre 16 idiomas.
- **Melhoria de escrita:** mais profissional, mais claro, mais curto ou com a gramática corrigida.
- **Suas próprias ações:** crie as suas, edite as padrão e restaure o original quando quiser.
- **Melhorar e traduzir em sequência:** melhore e depois traduza, ou traduza e depois melhore, mantendo o idioma.
- **Ajuste manual:** edite o resultado antes de copiar ou substituir.
- **Só onde você quer:** escolha em quais apps ele funciona.
- **Sua IA:** usa o Claude Code ou o Codex já instalados, outra CLI ou uma API compatível com a da OpenAI. No Claude e no Codex, você escolhe o modelo.

<div align="center">
<img src="docs/images/painel.png" width="260" alt="Painel principal">
<img src="docs/images/acoes.png" width="260" alt="Ações de texto">
<img src="docs/images/apps.png" width="260" alt="Escolha dos apps em que o Bifrost funciona">
</div>

## Instalar

Você precisa de um agente de IA: o [Claude Code](https://code.claude.com/docs/en/setup) ou o Codex CLI com login feito, outra CLI ou uma chave de API.

| Sistema | Arquivo | Depois de baixar |
|---|---|---|
| **Mac** com Apple Silicon, macOS 14+ | [`.dmg`](../../releases/latest) | Arraste para Aplicativos e autorize em **Ajustes > Privacidade e Segurança > Acessibilidade** |
| **Windows** x64, 10 (1809) ou superior | [`.exe`](../../releases/latest) | Execute o instalador. No aviso do SmartScreen, use **Mais informações > Executar assim mesmo** |

> [!NOTE]
> Os instaladores ainda não têm certificado de distribuição. Em outros Macs, o macOS pode bloquear a primeira abertura.
> No Windows, o Claude Code precisa ser a instalação nativa (`claude.exe`).

## Como usar

1. Abra o painel pelo ícone ou pelo atalho: <kbd>⌥</kbd> <kbd>Espaço</kbd> no Mac, <kbd>Ctrl</kbd> <kbd>Alt</kbd> <kbd>Espaço</kbd> no Windows.
2. Em **Onde funciona**, adicione os apps. A lista começa vazia, e fora dela nenhuma sugestão aparece.
3. Em **Agente de IA**, escolha o agente e use **Testar conexão**. O lápis ao lado do Claude ou do Codex troca o modelo.
4. Selecione um texto em um desses apps e escolha **Traduzir** ou **Melhorar**.
5. Use **Substituir** para trocar o texto no lugar, ou **Copiar**.

## Privacidade

- O texto só vai para a IA depois do seu clique. O idioma é detectado no próprio computador.
- Fora dos apps permitidos, a seleção não é lida. Campos de senha são ignorados.
- Os textos não são guardados pelo Bifrost. A chave de API fica no Keychain ou no Gerenciador de Credenciais.
- O agente escolhido pode enviar o texto ao provedor dele, conforme as regras desse serviço.

> [!IMPORTANT]
> Em apps como o Slack, o Bifrost lê mensagens copiando a seleção e depois restaura a área de transferência. Gerenciadores de área de transferência e o histórico do Windows (<kbd>Win</kbd> <kbd>V</kbd>) podem guardar esses trechos. Para evitar, desligue **Ler mensagens copiando** em Preferências.

## Desenvolver

Requer JDK 17. No Mac, também o Xcode Command Line Tools.

```bash
./gradlew :core:jvmTest :app:test   # testes
./build-dmg.sh                      # Mac: gera dist/Bifrost-<versão>.dmg
gradlew.bat :app:packageExe         # Windows: gera o instalador
```

O `build-dmg.sh` assina com um certificado Apple Development do seu Keychain. O instalador do Windows também é gerado e testado a cada envio para a `main`, pelo workflow [`windows`](.github/workflows/windows.yml).

| Pasta | Conteúdo |
|---|---|
| [`core`](core) | Regras, ações, prompts, configurações e agentes de IA |
| [`app`](app) | Telas em Compose Desktop e integração com cada sistema |
| [`app/native`](app/native) | Integração com o macOS, em Swift |
| [`app/.../platform/windows`](app/src/main/kotlin/dev/bifrost/app/platform/windows) | Integração com o Windows, via JNA |
| [`docs`](docs) | Design, planos e telas |

## Créditos

Fonte [Inter Tight](https://github.com/rsms/inter) (SIL OFL) e ícones [Lucide](https://lucide.dev) (ISC).
