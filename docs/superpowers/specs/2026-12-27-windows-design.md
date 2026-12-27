# Bifrost para Windows: design

Complementa `2026-12-27-bifrost-design.md`. O comportamento é o mesmo do Mac; aqui ficam só as diferenças.

## Objetivo
Selecionar, escolher a ação e substituir o texto no Windows, com as mesmas telas, regras, ações e motores. O app do Mac não pode regredir.

## Fora do escopo
Windows ARM, Microsoft Store, atualização automática, assinatura do instalador e sincronização de configurações entre computadores.

## Restrições
- Windows 10 1809 ou superior, x64 (mínimo do Claude Code: Windows 10 1809).
- O instalador precisa ser gerado em Windows. O código pode ser compilado no Mac.
- Um app comum não lê nem controla programas abertos como administrador. O Bifrost não vai pedir elevação.

## Abordagens para a parte nativa
| Opção | Troca | Decisão |
|---|---|---|
| APIs do Windows direto do Kotlin, via JNA | Um só projeto, compila no Mac, sem compilador C++; chamadas COM da UI Automation são trabalhosas | Escolhida: validada no Windows Server 2025 |
| DLL em C++ | Acesso natural à UI Automation; exige Visual Studio Build Tools e segunda linguagem | Reserva, se o protótipo falhar |
| Processo auxiliar em C# | Código simples; mais um processo e mais memória | Descartada |

## Diferenças por recurso
| Recurso | Mac | Windows |
|---|---|---|
| Perceber a seleção | Monitor de eventos | Raw Input, que não atrasa o mouse como um hook global atrasaria |
| Ler a seleção | Accessibility | UI Automation (`TextPattern.GetSelection`); intervalo vazio significa sem seleção |
| Leitura por cópia em apps Electron | Cmd+C | Ctrl+Insert, fora de campo editável. Nunca Ctrl+C, que interrompe comandos em terminais |
| Substituir | Accessibility ou colar | Colar com Ctrl+V e restaurar a área de transferência |
| Janela sem roubar o foco | `POPUP` sem foco | O mesmo, mais `WS_EX_NOACTIVATE` e `WS_EX_TOOLWINDOW` |
| Identidade do app | bundle id | Nome do executável em minúsculas, como `slack.exe` |
| Atalho | Option+Espaço | Ctrl+Alt+Espaço, porque Alt+Espaço abre o menu da janela |
| Abrir com o sistema | SMAppService | `HKCU\Software\Microsoft\Windows\CurrentVersion\Run` |
| Chave da API | Keychain | Gerenciador de Credenciais |
| Configurações | Application Support | `%APPDATA%\Bifrost\settings.json` |
| Detecção de idioma | NaturalLanguage | Serviço do Windows (ELS), com marcas de português e espanhol em textos curtos |
| Permissão de Acessibilidade | Necessária | Não existe |
| Painel | Abaixo da barra | Acima da bandeja, junto à barra de tarefas |

## CLIs
- Procurar em `PATH` com o separador do sistema e em `%USERPROFILE%\.local\bin`, preferindo `.exe` a `.cmd`.
- Um `.cmd` passa pelo `cmd.exe`, que reinterpreta argumentos. O texto selecionado nunca vai como argumento para um `.cmd`: só pela entrada. CLI personalizada com `{prompt}` em `.cmd` é recusada com explicação.
- O Claude recebe instruções por argumento, portanto exige `claude.exe`. Se só houver `claude.cmd`, a tela orienta instalar a versão nativa.

## Riscos
1. UI Automation via JNA pode ser instável ou lenta: é o primeiro teste.
2. Slack e outros Electron podem informar seleção atrasada, como no Mac: copiar já é o caminho previsto.
3. Chrome ativa UI Automation por padrão desde a versão 138. Apps com Chromium mais antigo podem não expor texto.
4. Escalas diferentes por monitor: a UI Automation usa pixels físicos, e o AWT, lógicos.
5. O instalador sem assinatura mostra o aviso do SmartScreen.

## Resultado
- Validado no GitHub Actions (Windows Server 2025, escala 100%): Bloco de Notas clássico, Edge e um app Electron; instalador, painel, sugestão, tradução com CLI simulada e substituição.
- Idioma, em 38 frases curtas: ELS 3 erros, todos em inglês; Lingua 5 a 11 erros e 80 MB. O Mac erra 2.
- Campos clássicos (`Edit`) não expõem `TextPattern`; são lidos por mensagens do Windows.
- Apps Electron só expõem o campo depois da primeira consulta; a leitura é antecipada ao ativar o app e repetida até o campo aparecer.
- A cópia feita em apps Electron pode entrar no histórico do Windows (Win + V); a tela de preferências avisa.
- Não validado: Claude e Codex reais no Windows, Slack, VS Code, Bloco de Notas do Windows 11, apps WebView2, escalas e monitores mistos, reinício do PC.
