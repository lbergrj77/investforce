# Roteiro de implementação

Objetivo: o InvestForce tem **as mesmas funções das ferramentas da web**, incluindo exportação de resultados (Excel, CSV, PDF), links compartilháveis e **exportação/importação dos parâmetros**.

Cada fase termina com um push que compila no GitHub Actions e gera um APK instalável. Marque os itens ao concluir.

Dica para usar com o Claude Code pelo celular: peça uma fase (ou parte dela) por vez. Exemplo: *"Implemente a fase 1 do docs/ROTEIRO.md"*.

## Fase 0: preparar o GitHub (feita pelo dono, uma vez)

- [x] Gerar a chave de assinatura e cadastrar os 4 secrets (ver [CELULAR.md](CELULAR.md#chave-de-assinatura)).
- [ ] Em *Settings → Actions → General → Workflow permissions*, marcar **Read and write permissions**, para o workflow conseguir criar Releases.

## Fase 1: esqueleto que compila

- [x] Projeto Gradle (Kotlin DSL) com catálogo de versões, módulo `app`, Compose e Material 3.
- [x] Gradle Wrapper commitado (`gradlew`, `gradlew.bat`, `gradle/wrapper/*`), com permissão de execução no `gradlew` (`git update-index --chmod=+x gradlew`).
- [x] Tema escuro com as cores do CLAUDE.md, fontes Inter e JetBrains Mono em `res/font`.
- [x] Ícone adaptativo em vetor e nome "InvestForce".
- [x] Tela inicial: logo em texto, frase "Ferramentas para planejar e comparar seus investimentos.", cartões do Simulador e do Comparador (ícone, título, resumo) e rodapé "Conteúdo educativo, não é recomendação de investimento. · bergforce.com · versão X".
- [x] Navegação: Início → Simulador / Comparador, com o voltar do Android funcionando.
- [x] As telas das ferramentas ficam como "Em construção" nesta fase.
- [x] `util/Formatos.kt` (moeda, %, parse de números) com testes.
- [x] Infraestrutura de arquivos: `FileProvider` (cache), helper "compartilhar arquivo" (`ACTION_SEND`), "salvar em…" (`ACTION_CREATE_DOCUMENT`) e "abrir arquivo" (`ACTION_OPEN_DOCUMENT`).
- [x] Workflow `.github/workflows/android.yml` conforme o CLAUDE.md, publicando a Release com o APK.
- [x] Conferir: o APK instala e abre no celular.

## Fase 2: Simulador de Investimentos

Especificação: [SIMULADOR.md](SIMULADOR.md).

- [x] `SimuladorCalculo.kt` com testes que reproduzem os casos da spec.
- [x] Formulário básico: uma etapa, idade, início, aporte no início ou no fim do mês, inflação real e reajuste, metas de saldo e de rendimento.
- [x] Formulário completo: etapas (carrossel com adicionar, clonar, remover e escolher a posição) e aportes avulsos.
- [x] Cartões KPI: Saldo final, Total investido, Juros ganhos, Rendimento mensal (com o "i" explicativo).
- [x] Gráfico em Canvas: Saldo × Total investido, ou Rendimento mensal; divisões de etapas; linhas de metas com marcador e rótulo; toque mostra o detalhe do mês.
- [x] Tabela anual e mensal, com rolagem horizontal e o mês da meta destacado.
- [x] Cartão "Metas" com quando cada meta é atingida.
- [x] **Exportar resultados** (mesmo conteúdo do site, ver "Exportação" na spec):
  - [x] CSV (padrão BR: `;`, vírgula decimal, BOM UTF-8).
  - [x] Excel `.xlsx` com 2 abas ("Parâmetros" e "Mês a mês", moeda formatada, 1ª linha congelada).
  - [x] PDF A4: cabeçalho, parâmetros, gráfico, resumo anual, mês a mês, rodapé com aviso e numeração.
- [x] **Parâmetros:** exportar/importar `.investforce.json`, copiar/compartilhar/colar link do site ([PARAMETROS.md](PARAMETROS.md)).
- [x] Guardar a última simulação (DataStore) e botão "Limpar".

## Fase 3: Comparador de Investimentos

Especificação: [COMPARADOR.md](COMPARADOR.md).

- [x] `ComparadorCalculo.kt` com testes (IR regressivo por lote, custos, poupança, TIR).
- [x] `IndicadoresBcb.kt`: busca Selic, CDI, TR e IPCA (Focus), com timeout de 8 s e os valores de referência como reserva. Não sobrescreve um campo já editado.
- [x] Formulário: valor inicial, aporte mensal, prazo (anos ou meses), indicadores, lista de até 6 investimentos (tipo, indexador, taxa, custos), "Restaurar exemplo".
- [x] Ranking pelo valor líquido, gráfico do valor líquido no tempo, tabela detalhada e cartão de taxa equivalente isento × tributado.
- [x] **Parâmetros:** exportar/importar `.investforce.json`, copiar/compartilhar/colar link do site ([PARAMETROS.md](PARAMETROS.md)).
- [x] Guardar a última comparação (DataStore).

## Fase 4: integração e acabamento

- [ ] Abrir no app os arquivos `.investforce.json` recebidos de outros apps (intent-filter).
- [ ] Opcional: App Links para `bergforce.com/files/pt/falando-sobre-investimentos/*.html`. Exige publicar `/.well-known/assetlinks.json` no site, com a impressão digital SHA-256 da chave de assinatura.
- [ ] Revisão de acessibilidade (TalkBack nos gráficos com resumo em texto, tamanhos de toque ≥ 48 dp) e telas pequenas (largura de 360 dp).

## Fase 5: ideias futuras

- [x] Ações baratas: ranking por EV/EBIT e ROIC com dados do Fundamentus, buscados direto no celular (sem servidor). Ver [ACOES.md](ACOES.md).
- [x] Radar de dividendos: DY recorrente, histórico de proventos, Bazin e Graham. Ver [ACOES.md](ACOES.md).
- [x] Atualização diária em segundo plano (WorkManager, dias úteis por volta das 19h), banco local (Room) e notificação com o resumo.
- [x] Radar de dividendos: nota de 0 a 100, payout, crescimento e constância dos dividendos, alertas e setores perenes.
- [x] Ações baratas: fila só por EV/EBIT, exclusões antes dos filtros, qualidade financeira na nota, faixa de tolerância, limite por setor e F-Score informativo.
- [x] Ações baratas: aba "Considerações" com o pente fino das 15 primeiras sem queda própria (pontos fortes, pontos de atenção e três grupos).
- [x] Ações baratas: DY de 12 meses nos cartões, etiqueta 💰 para DY ≥ 8% e preço menos 12 meses de dividendos no detalhe.
- [x] Ações baratas: DY recorrente (5 anos, sem extraordinários) na nota com peso de 15%; EV/EBIT passa a 35%.
- [x] Radar e Ações baratas: proventos ajustados por desdobramentos e bonificações (B3), JCP líquido de IR e dividendo recorrente prudente.
- [x] Radar de dividendos: nota por faixas fixas, payout ideal de 30% a 70%, desconto pelos alertas, corte contra a mediana de 3 anos e limites de dívida por setor.
- [x] Radar de dividendos: ROE dos bancos, dados ausentes e inconsistentes, histórico curto, "Dividendo em alta", tela "Por que ficou de fora" e teste com o passado.
- [ ] Ativar o F-Score na nota quando houver 1 ano de histórico (dez/2027).
- [ ] Conferir no celular a primeira atualização completa (tempo de busca e números contra o Fundamentus).
- [ ] Widget na tela inicial com a Selic e o CDI do dia.
