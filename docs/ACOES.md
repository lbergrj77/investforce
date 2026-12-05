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
  - `proventos.php?papel=X&tipo=2`: histórico de proventos, só para o radar.
- Resultado gravado no banco do aparelho (Room, `mercado.db`): funciona offline. Ficam as últimas 10 atualizações e o EBIT de cada trimestre dos últimos 2 anos.
- Notificação: "X entraram, Y saíram, Z alertas ⚠ · Radar: N ações". No Android 13 ou mais novo, a permissão é pedida no primeiro "Atualizar agora".

## Ferramenta 1: Ações baratas (30 ações, 3,33% cada)

1. Base: EV/EBIT > 0, ROIC > 0 e P/L > 0. Uma classe por empresa (4 primeiras letras do ticker), a de maior liquidez.
2. Fila: soma das posições no ranking de EV/EBIT (crescente) e de ROIC (decrescente). Empate: menor EV/EBIT.
3. Na ordem da fila, até 40 aprovadas:
   - exclusão de bancos, seguradoras, previdência e financeiras; varejo (inclui farmácias e atacarejo); construção civil e incorporadoras. Materiais de construção e fabricantes (ALPA, VULC, LEVE) ficam;
   - liquidez média diária ≥ R$ 1 milhão; cotação ≥ R$ 1,00; margem EBIT > 0 (estes três vêm da tabela, sem buscar detalhes);
   - lucro no trimestre > 0 e em 12 meses > 0; patrimônio líquido > 0;
   - dívida líquida/EBITDA ≤ 3 (caixa líquido passa). EBITDA = valor da firma ÷ (EV/EBITDA), porque o Fundamentus não mostra o EBITDA;
   - EBIT recorrente: reprova se EBIT do trimestre × 4 > 2 × EBIT de 12 meses (aproximação: o Fundamentus não traz 3 anos de EBIT).
4. Nota de 0 a 100 por percentil entre as aprovadas (fração das outras que ficaram estritamente piores; empates recebem a mesma nota):
   EV/EBIT 40% (menor é melhor), ROIC 20%, dívida 15% (caixa líquido = nota cheia), EBIT estável 15% (|tri × 4 ÷ 12m − 1|, menor é melhor), liquidez 10% (log do volume).
5. Carteira: as 30 maiores notas. Posições 31 a 40: reserva.
6. Alertas (a queda não elimina e não entra na nota):
   - "⚠ queda própria": variação em 12 meses ≤ −25%, 20 p.p. ou mais abaixo da mediana dos pares do setor (até 8 empresas mais líquidas do mesmo setor) e EBIT do trimestre menor que o do mesmo trimestre do ano anterior;
   - o EBIT do ano anterior vem do histórico guardado no aparelho. Enquanto não houver um ano de histórico, compara com a média trimestral dos últimos 12 meses (o motivo do alerta avisa que é aproximação);
   - setor sem pares suficientes: usa a mediana da amostra de ações analisadas na atualização;
   - caso contrário, quem caiu 25% ou mais recebe "queda de mercado/setor".
7. 🆕 marca quem entrou na carteira em relação à atualização anterior; quem saiu aparece no resumo.
8. Rebalanceamento: 1º dia útil (calendário da B3) de janeiro, abril, julho e outubro. A tela mostra "DIA DE REBALANCEAMENTO" e a data do próximo.

## Ferramenta 2: Radar de dividendos

- Universo: uma classe por empresa, liquidez ≥ R$ 10 milhões/dia e ROE ≥ 12% (tabela); fora varejo e construção civil; dívida líquida/EBITDA ≤ 2 (não se aplica a bancos e seguradoras, que não têm EBITDA).
- Anos: janelas de 12 meses contadas a partir de hoje, pela data-com. Proventos com data-com futura não entram no histórico.
- Extraordinários: o Fundamentus não os marca. Um pagamento é tratado como extraordinário quando passa sozinho de 2× a mediana da soma anual dos últimos 5 anos.
- DY recorrente = mediana do dividendo por ação (dividendos + JCP) dos últimos 5 anos ÷ cotação. Piso de 6%, ajustável na tela (fica guardado).
- Histórico: proventos em pelo menos 8 das últimas 10 janelas; nenhum corte acima de 30% de uma janela para a seguinte nos últimos 5 anos.
- Preço justo: Bazin = mediana ÷ 0,06; Graham = √(22,5 × LPA × VPA), só com LPA e VPA positivos e P/VP ≤ 3. Margem de segurança = preço justo ÷ cotação − 1.
- Categorias: "Dividendos" (DY ≥ piso), "Dividendos + Recuperação" (DY ≥ piso e queda de 20% ou mais em 12 meses), "Recuperação" (DY abaixo do piso, queda de 20% ou mais e todos os outros fundamentos ok).
- Próximas datas-com: proventos já anunciados com data-com ou pagamento depois de hoje.
- Filtros de qualidade: lucro positivo no trimestre e em 12 meses; crescimento da receita em 5 anos > 0 (quando o Fundamentus informa); liquidez corrente > 1 (não se aplica a bancos e seguradoras).
- Nota de 0 a 100, por percentil entre as ações com fundamentos ok: DY recorrente 30%; constância dos dividendos 20% (desvio-padrão ÷ média dos 5 anos, menor é melhor); crescimento do dividendo 15% (média dos 2 anos mais recentes contra a dos anos 4 e 5, ao ano); payout 15% (mediana do dividendo ÷ LPA, menor é melhor); ROE 10%; endividamento 10% (caixa líquido = 100; bancos e seguradoras = 50, neutro). A lista sai ordenada pela nota.
- Alertas (não eliminam): payout acima de 90%; possível armadilha de dividendos (queda de 20% ou mais em 12 meses e lucro do trimestre × 4 abaixo do lucro de 12 meses).
- Etiqueta e filtro opcional "Setor perene": energia elétrica, saneamento, bancos, seguros e telecomunicações.

## Rodapé

Todas as telas das duas ferramentas mostram: "Informativo; não é recomendação de investimento."
