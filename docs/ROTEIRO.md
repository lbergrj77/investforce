# Roteiro de implementação

Cada fase termina com um push que compila no GitHub Actions e gera um APK instalável. Marque os itens ao concluir.

Dica para usar com o Claude Code pelo celular: peça uma fase (ou parte dela) por vez. Exemplo: *"Implemente a fase 1 do docs/ROTEIRO.md"*.

## Fase 0: preparar o GitHub (feita pelo dono, uma vez)

- [ ] Gerar a chave de assinatura e cadastrar os 4 secrets (ver [CELULAR.md](CELULAR.md#chave-de-assinatura)).
- [ ] Em *Settings → Actions → General → Workflow permissions*, marcar **Read and write permissions**, para o workflow conseguir criar Releases.

## Fase 1: esqueleto que compila

- [ ] Projeto Gradle (Kotlin DSL) com catálogo de versões, módulo `app`, Compose e Material 3.
- [ ] Gradle Wrapper commitado (`gradlew`, `gradlew.bat`, `gradle/wrapper/*`), com permissão de execução no `gradlew` (`git update-index --chmod=+x gradlew`).
- [ ] Tema escuro com as cores do CLAUDE.md, fontes Inter e JetBrains Mono em `res/font`.
- [ ] Ícone adaptativo em vetor e nome "InvestForce".
- [ ] Tela inicial: logo em texto, frase "Ferramentas para planejar e comparar seus investimentos.", cartões do Simulador e do Comparador (ícone, título, resumo) e rodapé "Conteúdo educativo, não é recomendação de investimento. · bergforce.com · versão X".
- [ ] Navegação: Início → Simulador / Comparador, com o voltar do Android funcionando.
- [ ] As telas das ferramentas ficam como "Em construção" nesta fase.
- [ ] `util/Formatos.kt` (moeda, %, parse de números) com testes.
- [ ] Workflow `.github/workflows/android.yml` conforme o CLAUDE.md, publicando a Release com o APK.
- [ ] Conferir: o APK instala e abre no celular.

## Fase 2: Simulador de Investimentos

Especificação: [SIMULADOR.md](SIMULADOR.md).

- [ ] `SimuladorCalculo.kt` com testes que reproduzem o exemplo padrão do site (ver "Casos de teste" na spec).
- [ ] Formulário: etapas (carrossel com adicionar, clonar, remover e escolher a posição), aportes avulsos, idade, início, aporte no início ou no fim do mês, inflação real e reajuste, metas.
- [ ] Cartões KPI: Saldo final, Total investido, Juros ganhos, Rendimento mensal (com o "i" explicativo).
- [ ] Gráfico em Canvas: Saldo × Total investido, ou Rendimento mensal; divisões de etapas; linhas de metas com marcador e rótulo; toque mostra o detalhe do mês.
- [ ] Tabela anual e mensal, com rolagem horizontal e o mês da meta destacado.
- [ ] Cartão "Metas" com quando cada meta é atingida.
- [ ] Guardar a última simulação (DataStore) e botão "Limpar".

## Fase 3: Comparador de Investimentos

Especificação: [COMPARADOR.md](COMPARADOR.md).

- [ ] `ComparadorCalculo.kt` com testes (IR regressivo por lote, custos, poupança, TIR).
- [ ] `IndicadoresBcb.kt`: busca Selic, CDI, TR e IPCA (Focus), com timeout de 8 s e os valores de referência como reserva. Não sobrescreve um campo já editado.
- [ ] Formulário: valor inicial, aporte mensal, prazo (anos ou meses), indicadores, lista de até 6 investimentos (tipo, indexador, taxa, custos), "Restaurar exemplo".
- [ ] Ranking pelo valor líquido, gráfico do valor líquido no tempo, tabela detalhada e cartão de taxa equivalente isento × tributado.

## Fase 4: exportar e compartilhar

- [ ] Simulador: exportar CSV (padrão BR: `;` e vírgula decimal, com BOM), Excel (.xlsx) e PDF (parâmetros, gráfico, resumo anual, mês a mês), pela janela de compartilhar do Android (`FileProvider` + `Intent.ACTION_SEND`).
- [ ] Compartilhar link: gerar a URL da mesma ferramenta no site com os parâmetros (formato de query na spec), para abrir em qualquer navegador.
- [ ] Opcional: abrir esses links do site direto no app (App Links).

## Fase 5: ideias futuras

- [ ] Ações Descontadas: ranking de ações por EV/EBIT com dados públicos. Precisa de uma decisão de arquitetura antes (buscar direto no celular ou num servidor). Ver as restrições de nome no CLAUDE.md.
- [ ] Widget na tela inicial com a Selic e o CDI do dia.
