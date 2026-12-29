# Ações baratas e Radar de dividendos

Duas ferramentas que só existem no app (não estão no site). Rodam sozinhas no celular: buscam os dados no Fundamentus, calculam e avisam, sem servidor.

Código: `mercado/` (busca, calendário, banco e tarefa em segundo plano), `acoesbaratas/` e `radar/`. Os cálculos ficam em Kotlin puro, com testes em `app/src/test`.

## Atualização automática

- `AtualizacaoWorker` (WorkManager): tarefa periódica de 24 h, com a primeira execução nas próximas 19h de um dia útil. Exige rede e tem nova tentativa com espera exponencial (até 4 tentativas).
- Fim de semana e feriado: a tarefa roda, vê que a última atualização já cobre o fechamento mais recente (`CalendarioB3.ultimoFechamento`) e não busca nada.
- "Atualizar agora": tarefa única, sempre busca.
- Fonte: Fundamentus, com User-Agent de navegador, leitura em ISO-8859-1, vírgula decimal e 0,8 s entre as requisições.
  - `resultado.php`: a bolsa toda (e `resultado.php?setor=N` para os pares de um setor);
  - `detalhes.php?papel=X`: só para as candidatas;
  - `proventos.php?papel=X&tipo=2`: histórico de proventos: para o radar e para o DY recorrente das aprovadas nas Ações baratas (cada papel é buscado uma vez só).
- Resultado gravado no banco do aparelho (Room, `mercado.db`): funciona offline. Ficam as últimas 10 atualizações e o EBIT de cada trimestre dos últimos 2 anos.
- Notificação: "X entraram, Y saíram, Z alertas ⚠ · Radar: N ações". No Android 13 ou mais novo, a permissão é pedida no primeiro "Atualizar agora".

## Ferramenta 1: Ações baratas (30 ações, 3,33% cada)

1. Exclusões antes de qualquer filtro: prejuízo em 12 meses (P/L ≤ 0) ou no último trimestre; recuperação judicial quando o nome da empresa indica; bancos, seguradoras, previdência e financeiras; varejo (inclui farmácias e atacarejo; ex.: Magazine Luiza, Americanas); construção civil e incorporadoras. Materiais de construção e fabricantes (ALPA, VULC, LEVE) ficam.
2. Base: EV/EBIT > 0 e ROIC > 0. Uma classe por empresa (4 primeiras letras do ticker), a de maior liquidez.
3. Fila: do menor para o maior EV/EBIT (como o Acquirer's Multiple de Tobias Carlisle). Empate: maior ROIC.
4. Na ordem da fila, até 45 aprovadas:
   - liquidez média diária ≥ R$ 1 milhão; cotação ≥ R$ 1,00; margem EBIT > 0 (da tabela, sem buscar detalhes);
   - patrimônio líquido > 0;
   - dívida líquida/EBITDA ≤ 3 (caixa líquido passa). EBITDA = valor da firma ÷ (EV/EBITDA);
   - EBIT recorrente: reprova se EBIT do trimestre × 4 > 2 × EBIT de 12 meses.
5. DY recorrente das aprovadas: mesmo dividendo recorrente do Radar (ver abaixo: ajustado por desdobramentos, sem extraordinários e com o JCP líquido de IR) ÷ cotação. Sem histórico, conta como zero.
6. Nota de 0 a 100 por percentil entre as aprovadas: EV/EBIT 35%; DY recorrente 15% (EV/EBIT e DY juntos medem o quanto a ação está barata); qualidade financeira 20% (média dos percentis de dívida líquida/EBITDA, com caixa líquido = nota cheia, e de liquidez corrente); ROIC 10%; EBIT estável 10%; liquidez 10% (log do volume).
7. Carteira de 30: primeiro ficam as ações da carteira anterior que estão até a 45ª posição (faixa de tolerância); as vagas restantes vão para as maiores notas. No máximo 5 ações por setor. As 10 seguintes formam a reserva, com o motivo quando ficaram de fora pelo setor ou pela tolerância.
8. F-Score adaptado de Piotroski (0 a 8), só informativo: lucro e EBIT/ativo positivos e, contra o balanço de um ano antes (guardado no aparelho), EBIT/ativo maior, endividamento menor, liquidez corrente maior, sem emissão de ações, margem bruta maior e giro do ativo maior. O critério de fluxo de caixa do original fica de fora.
9. Alertas (a queda não elimina e não entra na nota):
   - "⚠ queda própria": variação em 12 meses ≤ −25%, 20 p.p. ou mais abaixo da mediana dos pares do setor (até 8 empresas mais líquidas do mesmo setor) e EBIT do trimestre menor que o do mesmo trimestre do ano anterior;
   - o EBIT do ano anterior vem do histórico guardado no aparelho. Enquanto não houver um ano de histórico, compara com a média trimestral dos últimos 12 meses (o motivo do alerta avisa que é aproximação);
   - setor sem pares suficientes: usa a mediana da amostra de ações analisadas na atualização;
   - caso contrário, quem caiu 25% ou mais recebe "queda de mercado/setor".
10. 🆕 marca quem entrou na carteira em relação à atualização anterior; quem saiu aparece no resumo.
11. Rebalanceamento: 1º dia útil (calendário da B3) de janeiro, abril, julho e outubro. A tela mostra "DIA DE REBALANCEAMENTO" e a data do próximo.

## Aba "Considerações" (pente fino)

Segunda aba da tela de Ações baratas. Pega as 15 primeiras da carteira, sem a reserva e sem as que têm "⚠ queda própria", e separa cada uma em três grupos. Calculado na hora a partir do banco (`acoesbaratas/PenteFino.kt`), então os limites podem mudar sem nova busca.

- Pontos fortes: DY recorrente ≥ 8%; caixa líquido ou dívida líquida/EBITDA ≤ 1; ROIC ≥ 15%; lucro do trimestre × 4 ≥ lucro de 12 meses; EBIT do trimestre maior que o do mesmo trimestre do ano anterior.
- Pontos de atenção: DY recorrente < 3% (ou sem histórico); dívida líquida/EBITDA > 2; lucro do trimestre × 4 acima de 1,4× (possível não recorrente) ou abaixo de 0,6× o lucro de 12 meses; EBIT abaixo do mesmo trimestre do ano anterior (sem histórico: trimestre × 4 abaixo de 0,85× o EBIT de 12 meses); alta de 60% ou mais em 12 meses; "queda de mercado/setor"; liquidez corrente < 1.
- Grupos: "Destaques" (2 ou mais pontos fortes e nenhum de atenção), "Mais pontos de atenção" (dívida > 2 ou 2 ou mais pontos de atenção) e "Com ressalvas" (o resto). Ordem: grupo e depois posição na carteira.
- Etiqueta 💰 (cartões da carteira, da reserva e das considerações): DY recorrente ≥ 8%, com o preço efetivo = cotação × (1 − DY recorrente), a cotação menos um ano de dividendos recorrentes. O detalhe mostra esse preço para qualquer DY, além do DY dos últimos 12 meses.
- Opiniões de bancos e corretoras não entram (o app não tem essa fonte); o rodapé lembra de conferir as notícias.

## Ferramenta 2: Radar de dividendos

- Universo: uma classe por empresa, liquidez ≥ R$ 10 milhões/dia e ROE ≥ 12% (tabela; quando ela traz 0,00%, como em alguns bancos, usa P/VP ÷ P/L); fora varejo e construção civil; dívida líquida/EBITDA ≤ 2, ou ≤ 3,5 em energia elétrica, saneamento e telecomunicações (não se aplica a bancos e seguradoras, que não têm EBITDA).
- Desdobramentos, bonificações e grupamentos: o Fundamentus mostra o provento pelo valor da época, sem ajuste (ex.: BBAS3 antes de 16/04/2024). O app busca os eventos na B3 (`ClienteB3`, `GetListedSupplementCompany`) e divide os proventos com data-com até a última data-com do evento. Eventos que faltam na lista da B3 ficam em `EventosAcionarios.COMPLEMENTARES` (ex.: Cemig, 30% em 29/04/2022). Se a B3 não responder, a atualização segue e a ação ganha o alerta "Desdobramentos não conferidos".
- Anos: janelas de 12 meses até hoje, pela data-com. As fronteiras entre os anos podem andar até 30 dias quando isso reduz claramente a variação (0,10 ou mais no desvio ÷ média): evita dois pagamentos anuais na mesma janela e nenhum na seguinte. Proventos com data-com futura não entram no histórico.
- Extraordinários: o Fundamentus não os marca. Um pagamento é tratado como extraordinário quando passa sozinho de 2× a mediana da soma anual dos últimos 5 anos.
- JCP: entra líquido de 17,5% de IR na fonte (LC 224/2025, desde 01/01/2026) no DY, no Bazin e no valor do próximo provento. A alíquota atual vale para o histórico todo, porque a conta estima o que se receberia hoje. Payout, cortes, constância e crescimento usam o valor bruto, que é o que a empresa paga. A retenção sobre dividendos altos (mais de R$ 50 mil por mês da mesma empresa) não é considerada.
- Dividendo recorrente = o menor entre a mediana de 5 anos e a média dos 2 anos mais recentes. DY recorrente = dividendo recorrente líquido ÷ cotação. Piso de 6%, ajustável na tela (fica guardado).
- Histórico: proventos em pelo menos 8 das últimas 10 janelas, ou nas 5 últimas seguidas (etiqueta "Histórico curto"); nenhum dos 2 últimos anos mais de 30% abaixo da mediana dos 3 anos anteriores a ele. Um ano generoso isolado não vira corte, e uma queda lenta aparece.
- Preço justo: Bazin = dividendo recorrente líquido ÷ 0,06; Graham = √(22,5 × LPA × VPA), só com LPA e VPA positivos e P/VP ≤ 3. Margem de segurança = preço justo ÷ cotação − 1.
- Categorias: "Dividendos" (DY ≥ piso), "Dividendos + Recuperação" (DY ≥ piso e queda de 20% ou mais em 12 meses), "Recuperação" (DY abaixo do piso, queda de 20% ou mais e todos os outros fundamentos ok), "Dividendo em alta" (DY recorrente abaixo do piso, mas o menor entre a mediana de 3 anos e a média dos 2 últimos chega ao piso; não entra na nota).
- Próximas datas-com: proventos já anunciados com data-com ou pagamento depois de hoje.
- Filtros de qualidade: lucro positivo no trimestre e em 12 meses; liquidez corrente > 1, ou > 0,7 em energia, saneamento e telecomunicações (não se aplica a bancos e seguradoras).
- Nota de 0 a 100, por faixas fixas em linha reta (não depende das outras ações):

  | Critério | Peso | Nota 0 | Nota 100 |
  |---|---|---|---|
  | DY recorrente líquido | 30% | 3% | 10% |
  | Constância (desvio-padrão ÷ média de 5 anos) | 20% | 0,50 | 0,05 |
  | Crescimento do dividendo ao ano (anos 1–2 contra 4–5) | 15% | −5% | 10% |
  | Payout (recorrente bruto ÷ LPA) | 15% | 0% ou 110% | de 30% a 70% |
  | ROE | 10% | 10% | 25% |
  | Dívida líquida/EBITDA | 10% | teto do setor | zero ou caixa líquido |

  Bancos e seguradoras têm 50 (neutro) no endividamento. A lista sai ordenada pela nota.
- Alertas (não eliminam, mas descontam pontos): payout acima de 90% (−5); possível armadilha de dividendos (−15), com queda de 20% ou mais em 12 meses e lucro do trimestre × 4 abaixo do lucro de 12 meses; receita em queda em 5 anos (−5, ou −10 se cair 10% ou mais ao ano). Crescimento de "0,00%" na tabela é dado ausente.
- Dados inconsistentes: receita de 12 meses menor que a do trimestre é erro do Fundamentus (ex.: TIMS3 em dez/2026). A empresa fica de fora com esse motivo.
- "Por que ficou de fora": o primeiro filtro em que caiu cada empresa com liquidez, guardado em `radar_fora`.
- Teste com o passado (dez/2026): 16 empresas, fins de 2021 a 2025, 71 casos; dividendo previsto contra a média paga nos 2 anos seguintes (1 ano nos casos mais recentes). "Frustrou" = pagou mais de 30% abaixo do previsto.
  - Entre os aprovados no corte de 2 anos (45): mediana de 5 anos (atual) frustrou 2; mediana de 3 anos, 6; repetir os últimos 12 meses, 9. Por isso a nota usa a de 5 anos.
  - Olhar cortes de 4 anos aprovava só 28 casos, com as mesmas 2 frustrações. Os 17 liberados não frustraram nenhuma vez.
  - Limites: amostra pequena, com empresas conhecidas de hoje; não testa ROE, dívida, preço nem retorno.
- Etiqueta e filtro opcional "Setor perene": energia elétrica, saneamento, bancos, seguros e telecomunicações.

## Rodapé

Todas as telas das duas ferramentas mostram: "Informativo; não é recomendação de investimento."
