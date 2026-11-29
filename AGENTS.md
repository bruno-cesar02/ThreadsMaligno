# AGENTS.md — contexto do projeto ThreadsMaligno

Atividade 2 de **Programação Paralela e Distribuída** (PUC-Campinas, Análise de Sistemas / ESw, prof. André Carvalho, 2º sem. 2026). Mesmos grupos da atividade 1. Entrega: parte da aula no próprio dia; o restante até 23h59 do domingo; depois, demonstração do sistema distribuído (sorteio).

## Objetivo
Merge sort **distribuído** de vetores gigantes (ordem de 500 milhões de itens). Um **CLIENTE** (coordenador) gera o vetor, divide em pedaços grandes (ex.: 100 milhões de itens) e orquestra vários **SERVIDORES** (trabalhadores), cada um em uma máquina da mesma rede. Cada servidor ordena seu pedaço **em paralelo** (todos os processadores da máquina), como na atividade 1. O cliente depois orquestra o merge distribuído, confere se o resultado está ordenado e imprime o tempo. **Gerar logs no servidor e no cliente.**

## Divisão do trabalho
| Parte | Pasta | Nome | Responsável |
|---|---|---|---|
| Cliente / coordenador | `cliente/src` | **parteCoordenadora** | colega do usuário (NÃO implementar aqui) |
| Servidor / trabalhador | `servidor/src` | **parteTrabalhadora** (classe principal `ParteTrabalhadora`) | usuário |

Todas as classes (comuns e específicas) ficam na mesma pasta do respectivo programa, como no material do professor (`Material sobre sistemas com arquitetura Cliente-Servidor/`, **não editar**; é a referência de estilo: `AceitadoraDeConexao`, `SupervisoraDeConexao`, `Parceiro`, `Comunicado`). Os servidores devem ser feitos **do jeito do professor**.

`servidor/src/Main.java` e `MaiorVetorAproximado.java` são o programa da atividade 1 (legado/consulta); o servidor novo não os usa.

## Servidor (parteTrabalhadora) — implementado
Arquivos em `servidor/src`:
- `ParteTrabalhadora` — main: abre o log, inicia `AceitadoraDeConexao` e fica num loop esperando o comando `desativar` (case-insensitive); ao digitar, envia `ComunicadoDeDesligamento` aos clientes, e dá `System.exit(0)`. Uso: `java ParteTrabalhadora [PORTA]` (padrão 3000).
- `AceitadoraDeConexao` (thread) — `accept()`, cria `SupervisoraDeConexao`, `start()` e **`join()`**: atende só **um cliente por vez**; outro cliente só é atendido depois do `PedidoParaSair` do anterior.
- `SupervisoraDeConexao` (thread) — loop `envie()`:
  - `PedidoDeOrdenacao(byte[])` → ordena com `OrdenadorParalelo` e responde `OrdenacaoPronta(tempoNs)`;
  - `PedidoDeMergeamento(byte[] outro)` → `Misturadora.merge` do vetor que o servidor **já guarda** (último resultado) com o `outro` recebido, guarda o resultado e responde `MergeamentoPronto(tempoNs)`;
  - `PedidoDeResultado` → responde `Resultado(byte[])` com o último vetor produzido (ordenação ou merge);
  - `PedidoParaSair` → `adeus()` e encerra a thread.
- `OrdenadorParalelo` — divide o vetor em `max(1, processadores-1)` pedaços, uma `Ordenadora` por pedaço, intercala aos pares com `Misturadora` até sobrar um vetor (lógica da opção 2 do `Main` da atividade 1).
- `Ordenadora`, `Misturadora` — merge sort e intercalação (inalteradas).
- `Parceiro`, `Comunicado`, `ComunicadoDeDesligamento`, `Teclado` — do professor.
- `Log` — escreve no console e em `servidor-<porta>.log`.
- Mensagens (todas herdam de `Comunicado`, `Serializable`): `PedidoDeOrdenacao`, `PedidoDeMergeamento`, `PedidoDeResultado`, `OrdenacaoPronta`, `MergeamentoPronto`, `Resultado`, `PedidoParaSair`, `ComunicadoDeDesligamento`. **O cliente deve ter cópias idênticas dessas classes** (mesmo nome, campos e pacote default) para a desserialização funcionar.

Compilar e rodar (PowerShell, em `servidor/src`; `Main.java` legado usa outro `Teclado`, por isso exclua-o ao compilar à mão):
```powershell
javac -encoding UTF-8 -d ../out (Get-ChildItem *.java -Exclude Main.java,MaiorVetorAproximado.java)
java -Xmx4g -cp ../out ParteTrabalhadora 3001
```
Vetores são `byte[]`; um pedaço de 100 milhões de itens exige várias vezes esse valor em heap durante o merge sort — ajuste `-Xmx`.

## Cliente (parteCoordenadora) — requisitos para o colega
Duas threads: **main** (opera) e **TratadoraDeComunicadoDeDesligamento** (espia desligamento do servidor, como no cliente do professor).
- Main em loop `while` com menu: gerar vetor (perguntar tamanho; digitar valor a valor ou popular aleatoriamente), ordenar de forma distribuída, **calibrar máquinas**, mostrar parte do vetor, mostrar tempos, sair (enviar `PedidoParaSair` a cada servidor).
- Servidores informados pelo **vetor `args`**: `IP PORTA PERCENTUAL` (de 3 em 3; `args.length/3` servidores) quando o percentual é informado manualmente; `IP PORTA` (de 2 em 2; `args.length/2`) quando a calibração automática decide o tamanho.
- Tamanho dos pedaços **proporcional ao poder computacional** de cada máquina (mais rápida → pedaço maior).
- **Calibragem**: cliente gera um vetor pequeno, manda a todos, cada servidor devolve o tempo gasto (`OrdenacaoPronta.getTempoNs()`), e o cliente calcula quão mais rápida é cada máquina (levando em conta o tempo da própria calibragem) e deriva os percentuais.
- Merge distribuído orquestrado pelo cliente: cada servidor ordena 1 pedaço; depois metade dos servidores recebe um pedaço extra (retirado da outra metade) para mergear, depois n/4, n/8… até restar 2 pedaços numa máquina; resultado final vai ao cliente, que confere a ordenação e imprime o tempo. Para reduzir tráfego, não reenviar pedaços que a máquina já possui.
- Uma thread de conversa por servidor (como `Coordenador/ConversaComTrabalhador`) para falar com todos em paralelo.

## `Parceiro.espie()` x `envie()` (por que existe `espie`)
Cada lado tem threads que esperam coisas diferentes: a main espera `Resultado`/`...Pronta`; a tratadora de desligamento espera `ComunicadoDeDesligamento`. Ambas leem do mesmo socket; se uma consumisse a mensagem da outra, daria erro. `Parceiro` guarda um buffer `proximoComunicado`, que **começa `null`**:
- `espie()`: se o buffer está vazio, lê um objeto do receptor e põe no buffer; se já tem algo, **deixa lá**. Retorna o buffer **sem esvaziá-lo** (não consome). Só lê outro objeto quando o buffer estiver vazio. Protegido por semáforo `mutEx`.
- `envie()`: se o buffer está vazio, lê do receptor e coloca no buffer; depois copia o buffer para `ret`, **esvazia** o buffer e retorna `ret` (consumiu).
- Não dá para espiar sem ter recebido ao menos uma vez (o `espie` bloqueia na leitura do receptor).
- A tratadora de desligamento só espia: se `instanceof ComunicadoDeDesligamento` → mensagem + `System.exit(0)`; se for outra coisa, apenas espiou (não consome). Se a main pede resultado e chega pedido de desligamento (ou o contrário), quem não está preparado recebe o objeto errado e cai no `catch` com "Erro de recepção".

## Convenções
- Java (JDK 17 usado nos testes), sem dependências externas, só biblioteca padrão. Sem pacotes (pacote default), um programa por pasta.
- Estilo do professor: chaves em linha própria, `this.` explícito, mensagens de erro em português, `Exception("...")` na validação de parâmetros nos construtores.
- `out/`, `*.class` e `*.log` estão no `.gitignore`.
- Teste manual do servidor (sem cliente pronto): um cliente temporário que abre `Socket`, cria `ObjectOutputStream`/`ObjectInputStream`, monta um `Parceiro` e envia `PedidoDeOrdenacao` → `PedidoDeResultado` → `PedidoParaSair`.
