# Bifrost: design

## Intenção
App sempre ativo em segundo plano que traduz e melhora qualquer texto selecionado no computador, usando a CLI de IA que o usuário já tem. Uso típico: selecionar, escolher a ação, substituir.

## Objetivos
- Sugestão flutuante ao selecionar texto, sem tirar o foco do app em uso.
- Regras por idioma, como português para espanhol e o inverso.
- Ações de texto padrão editáveis e restauráveis, além de ações do usuário.
- Escolha da CLI. Primeira fase: Claude e Codex. Kimi, Gemini, CLI personalizada e agente por API entram com a tela de agente.
- O usuário escolhe em quais apps o Bifrost funciona.
- Resposta rápida. Meta: primeira tradução curta em até 2 s com o Claude pré-aquecido.

## Fora do escopo
Windows na primeira entrega, App Store, conta ou servidor próprio, histórico na nuvem.

## Anti-objetivos
Enviar texto sem clique do usuário, perder a área de transferência, roubar o foco, deixar o agente executar ferramentas.

## Abordagens
| Opção | Troca | Decisão |
|---|---|---|
| Swift nativo | Mais leve, só Mac | Descartada: Windows é objetivo |
| Tauri ou Electron | Multiplataforma, integração ainda nativa | Descartadas |
| KMP com Compose Desktop | Compartilha telas e motor; consome mais memória | Escolhida pelo Guilherme, Mac primeiro e Windows depois |

## Arquitetura
- `core`: regras, ações, configurações, detecção de idioma, prompts e motor das CLIs.
- `app`: Compose Desktop, barra do sistema, painel, sugestão e resultado.
- `platform`: contrato de integração (permissão, observar seleção, ler, substituir) com implementação macOS em Swift, carregada via JNA. Windows entra como outra implementação.

## Apps permitidos
Pedido do Guilherme em 27/12/2026.
- Dois modos: somente nos apps escolhidos (padrão) ou em todos, exceto os escolhidos.
- A checagem acontece antes de ler ou copiar a seleção. Fora do escopo, nada é lido.
- O menu da barra liga ou desliga o app em uso. A tela completa entra na fase do painel.

## Comportamento
1. O módulo nativo avisa que uma seleção pode ter mudado.
2. O app lê texto e posição pela Acessibilidade. Campos seguros e apps bloqueados são ignorados.
3. O idioma é detectado localmente e define a regra sugerida.
4. Só após o clique o texto vai para a CLI.
5. O resultado pode ser copiado ou substituir a seleção. Se a escrita direta falhar, o app cola e restaura a área de transferência.

## Motor
- Um processo por pedido. O Claude mantém um processo limpo pré-aquecido para o próximo pedido.
- System prompt pertence ao Bifrost; o usuário edita somente as instruções das ações.
- O texto selecionado é tratado como dado, nunca como instrução.
- Ferramentas, MCPs e configurações pessoais da CLI ficam desligados quando ela permitir.
- Erros distintos: não instalada, sem login, tempo esgotado, falha e cancelamento.

## Aprendizados do protótipo
Validado pelo Guilherme em Notas, Chrome, Slack e VS Code.
- A janela Compose do tipo `POPUP`, sem foco, não ativa o Bifrost. Deve ser pré-carregada: a primeira abertura custa cerca de 2 s.
- A seleção informada pela Acessibilidade no Slack pode estar atrasada ou ausente. Em apps Electron, texto fora de campo editável é lido copiando a seleção e restaurando a área de transferência.
- Em campo editável, ler direto do campo e nunca simular cópia: o VS Code copia a linha inteira quando não há seleção.
- Eventos de teclado gerados pelo Bifrost são marcados e ignorados pelos próprios monitores.
- Substituir só aparece em seleção editável; Copiar aparece sempre.
- A sugestão fecha ao trocar ou fechar o app, clicar fora, digitar ou rolar.
- Memória medida: 327 MB no app e 43 MB no Claude ocioso. Reduzir é tarefa do acabamento.
- Gerenciadores de área de transferência podem registrar as seleções copiadas em apps Electron. Oferecer opção para desligar esse modo.
- Pendente: posição da sugestão em seleções feitas pelo teclado no Chrome.

## Acabamento
- Memória na mesma medição, com sugestão e painel abertos: de 203 para 163 MB, com ajustes da JVM e descarte do painel ao fechar. Renderizar por software piorou e foi descartado.
- O Claude pré-aquecido é encerrado após 10 minutos sem uso e volta quando uma sugestão aparece.
- Início automático usa SMAppService e exige o app em Aplicativos.
- `build-dmg.sh` gera o instalador em `dist/`. Falta Developer ID e notarização para outros Macs.

## Agente por API e outras CLIs
- API no formato `chat/completions`, com HTTPS obrigatório fora do próprio computador e sem seguir redirecionamentos.
- Chave no Keychain, separada por servidor. Nunca em `settings.json`.
- CLI personalizada recebe o texto pela entrada ou no lugar de `{prompt}`, sem passar por um shell.
- As ferramentas e permissões de uma CLI personalizada são responsabilidade do usuário; a tela avisa.
- Telas com formulário ficam abertas ao trocar de app, para permitir colar a chave.

## Modelo da CLI
- Claude e Codex guardam cada um o seu modelo. Padrões: Haiku e o padrão do Codex.
- O Claude oferece os apelidos haiku, sonnet, opus e fable; o Codex, a lista de `codex debug models`. Os dois aceitam outro nome digitado.
- O nome é validado antes de virar argumento, para não carregar opções nem comandos.

## Decisões minhas, abertas a correção
- macOS 14 ou superior.
- Detecção de idioma pelo NaturalLanguage do macOS, para poupar memória. O Windows terá implementação própria.
- Claude Haiku como padrão.
- Distribuição por DMG assinado e notarizado.
- Configurações em JSON local, sem guardar os textos traduzidos.

## Design
Telas em `docs/design/screens` e medidas em `docs/design/boards.json`.

## Ordem
Protótipo, base, motor, prompts, sugestão e resultado, regras, ações, acabamento e DMG, Windows.
