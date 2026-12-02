# Comparador de Investimentos: especificação

Fonte de verdade: [`referencia/comparador-de-investimentos.html`](../referencia/comparador-de-investimentos.html). O cálculo está nas funções `taxaAnual()`, `simular()` e `aliquota()`.

Resumo da tela: compara até 6 investimentos de renda fixa lado a lado e mostra qual deixa mais dinheiro no bolso depois do IR e dos custos.

## Entradas

| Campo | Regra | Padrão |
|---|---|---|
| Valor inicial | ≥ 0 | 10.000,00 |
| Aporte mensal | ≥ 0, opcional | 1.000,00 |
| Prazo + unidade **Anos** \| **Meses** | anos de 1 a 50, meses de 1 a 600. Trocar a unidade converte o número. | 5 anos no site; **2 anos no app** (pedido do dono, 01/12/2026) |
| Selic, CDI (% a.a.) | obrigatórios, de 0 a 100 | 13,75 / 13,65 |
| IPCA, TR (% a.a.) | opcionais; IPCA de −20 a 100, TR de 0 a 20 | 4,96 / 2,05 |

- É obrigatório informar o valor inicial ou o aporte mensal.
- Nota sob os indicadores: "Você pode editar: o ideal é usar a taxa média que espera para o prazo todo, não só a de hoje."

### Indicadores do Banco Central (ao abrir a tela)

| Indicador | Endpoint | Conversão |
|---|---|---|
| Selic | `https://api.bcb.gov.br/dados/serie/bcdata.sgs.432/dados/ultimos/1?formato=json` | `valor` já em % a.a. |
| CDI | `https://api.bcb.gov.br/dados/serie/bcdata.sgs.4389/dados/ultimos/1?formato=json` | `valor` já em % a.a. |
| TR | `https://api.bcb.gov.br/dados/serie/bcdata.sgs.226/dados/ultimos/1?formato=json` | mensal → anual: `((1+v/100)^12 − 1)*100` |
| IPCA | `https://olinda.bcb.gov.br/olinda/servico/Expectativas/versao/v1/odata/ExpectativasMercadoInflacao12Meses?$top=1&$filter=Indicador%20eq%20'IPCA'%20and%20Suavizada%20eq%20'S'%20and%20baseCalculo%20eq%200&$orderby=Data%20desc&$format=json&$select=Data,Mediana` | `value[0].Mediana` |

- SGS responde `[{"data":"dd/mm/aaaa","valor":"13.65"}]`. O valor vem como texto, com ponto decimal.
- Timeout total de 8 s. As 4 buscas são independentes: o que falhar mantém o valor de referência.
- Um campo que a pessoa já editou não é sobrescrito.
- Texto de fonte, por exemplo: "Selic, CDI e TR: Banco Central, dado de 28/11/2026 · IPCA: expectativa do Boletim Focus para 12 meses, de 27/11/2026." (a data do Focus vem como `aaaa-mm-dd` e é exibida como `dd/mm/aaaa`) Nas falhas: "IPCA: não foi possível buscar agora, usando valor de referência de 08/11/2026."

### Investimentos (de 1 a 6)

Cada um tem **nome** (até 40 caracteres), **tipo**, **indexador**, **taxa**, **custos anuais** (% a.a., de 0 a 20) e uma **cor fixa** (a primeira livre da paleta).

| Tipo | IR | Garantia | Indexadores (o 1º é o padrão) | Custo padrão |
|---|---|---|---|---|
| CDB / RDB / LC | sim | FGC | % do CDI, CDI + taxa, Prefixado, IPCA + taxa | — |
| LCI / LCA | isento | FGC | % do CDI, CDI + taxa, Prefixado, IPCA + taxa | — |
| CRI / CRA | isento | Sem FGC | IPCA + taxa, % do CDI, CDI + taxa, Prefixado | — |
| Debênture incentivada | isento | Sem FGC | IPCA + taxa, CDI + taxa, % do CDI, Prefixado | — |
| Debênture comum | sim | Sem FGC | CDI + taxa, % do CDI, IPCA + taxa, Prefixado | — |
| Tesouro Selic | sim | Tesouro Nacional | Selic + taxa | 0,20 |
| Tesouro Prefixado | sim | Tesouro Nacional | Prefixado | 0,20 |
| Tesouro IPCA+ | sim | Tesouro Nacional | IPCA + taxa | 0,20 |
| Poupança | isento | FGC | Regra da poupança (sem campo de taxa nem de custo) | — |

Taxa padrão ao trocar de indexador: % do CDI = 100; CDI + taxa = 1,00; Prefixado = 13,00; IPCA + taxa = 7,00; Selic + taxa = 0,00. Ao trocar de tipo: se o indexador atual não servir, use o primeiro do tipo; o custo volta ao padrão do tipo; se o nome era o padrão, ele vira o nome curto do novo tipo. Tags no cartão: "IR regressivo" ou "Isento de IR", a garantia e, no Tesouro Selic, "Custódia isenta até R$ 10 mil".

**Exemplo inicial** ("Restaurar exemplo"): CDB 100% do CDI · LCI 90% do CDI · Tesouro Selic +0,05 (custo 0,20) · Tesouro IPCA+ 7,50% (custo 0,20) · Poupança.

> **Exemplo inicial do app (pedido do dono em 01/12/2026, diferente do site):** sem Poupança e sem Tesouro Direto. Os 6 investimentos são: CDB 100% do CDI · LCI 90% do CDI · LCA (% do CDI) · CDB prefixado · CDB IPCA+ · LCA IPCA+. As taxas de LCA, CDB prefixado, CDB IPCA+ e LCA IPCA+ serão definidas na fase 3 (valores próximos do mercado, ajustáveis).

## Cálculo

```
taxaAnual (decimais; t = taxa/100):
  % do CDI : d = ((1+cdi)^(1/252) − 1) * t ;  (1+d)^252 − 1
  CDI +    : (1+cdi)*(1+t) − 1
  Prefixado: t
  IPCA +   : (1+ipca)*(1+t) − 1
  Selic +  : (1+selic)*(1+t) − 1
  Poupança : trm = (1+tr)^(1/12) − 1
             m = selic > 8,5% ? 0,005 + trm : (1+0,7*selic)^(1/12) − 1 + trm
             (1+m)^12 − 1

rm = (1+taxaAnual)^(1/12) − 1
g  = (1+rm) * (1+custo)^(−1/12)               // custo anual descontado mês a mês
F[0]=1, F[t]=F[t−1]*g ;  F0[t] = mesmo sem custo
aportes: ap[0] = inicial, ap[1..N] = mensal    // aporte no fim de cada mês

para cada mês t (0..N), cada aporte é um "lote" com IR próprio:
  v_s   = ap[s] * F[t]/F[s]
  saldo = Σ v_s
  IR    = Σ max(0, v_s − ap[s]) * aliquota(t − s)    (só nos tipos com IR)
  líquido[t] = saldo − IR

aliquota(meses): dias = meses * 30,4375
  ≤180 → 22,5% ; ≤360 → 20% ; ≤720 → 17,5% ; acima → 15%

custos (no fim) = Σ ap[s]*F0[N]/F0[s] − saldo
rendimento líquido = líquido − investido
TIR: r mensal tal que −Σ ap[s]/(1+r)^s + líquido/(1+r)^N = 0
     (bissecção em [−0,99; 1], 200 iterações) ; tirA = (1+r)^12 − 1
ganho real a.a. = (1+tirA)/(1+ipca) − 1
% do CDI líquido = tirA / cdi * 100
```

## Saídas

1. **Ranking** pelo valor líquido no resgate (o 1º em laranja): posição, cor, nome, valor líquido, "Rendimento líquido R$ X · Y% a.a. líquido (Z% do CDI)", "R$ X a mais que o 2º" / "R$ X a menos" e uma barra proporcional ao rendimento. Cabeçalho: "5 anos · R$ 70.000,00 investidos".
2. **Gráfico** "Valor líquido ao longo do tempo": uma linha por investimento, mais "Total investido" tracejado em cinza `#5E5E5E`. Toque mostra os valores ordenados do maior para o menor.
3. **Tabela detalhada** (ordenada pelo líquido): Investimento, Tipo, Taxa contratada, Rentab. bruta a.a., Saldo bruto, Custos, Imposto de Renda ("Isento" quando for o caso), Valor líquido, Rendimento líquido, Rentab. líquida a.a., % do CDI líquido e Ganho real a.a. (só se o IPCA ≠ 0).
4. **Taxa equivalente isento × tributado:** campo "% do CDI" (padrão 90) e 4 cartões com `taxa / (1 − alíquota)` para as faixas Até 180 dias / 181 a 360 / 361 a 720 / Acima de 720. A faixa do prazo escolhido fica em destaque.
5. **Nota de premissas:** copie o parágrafo final do HTML de referência.

## Parâmetros

Exportar e importar os parâmetros: ver [PARAMETROS.md](PARAMETROS.md). O site não exporta resultados do Comparador para Excel/PDF, então o app também não precisa. Se for fazer, siga o padrão do Simulador.

## Link compartilhável

`https://bergforce.com/files/pt/falando-sobre-investimentos/comparador-de-investimentos.html#s=<JSON url-encoded>`, com o JSON `{"u":"anos|meses","f":[inicial,mensal,prazo,selic,cdi,ipca,tr],"v":[[nome,tipo,idx,taxa,custo,slot],...]}`. Os códigos de tipo são `cdb, lci, cri, debi, deb, tsel, tpre, tipca, poup` e os de indexador `cdi, cdimais, pre, ipca, selic, poup`. Os textos ficam como digitados (ex.: `"10.000,00"`).

## Casos de teste

10.000 iniciais + 1.000/mês, 60 meses, Selic 13,75, CDI 13,65, IPCA 4,96, TR 2,05 (tolerância de R$ 0,01 e 0,0001 p.p.):

| Investimento | Bruta a.a. | Saldo bruto | Custos | IR | Líquido | Líquida a.a. | % CDI |
|---|---|---|---|---|---|---|---|
| CDB 100% do CDI | 13,6500% | 102.547,41 | 0,00 | 4.984,65 | 97.562,76 | 11,8519% | 86,83 |
| LCI 90% do CDI | 12,2054% | 98.524,59 | 0,00 | isento | 98.524,59 | 12,2054% | 89,42 |
| Tesouro Selic +0,05, custo 0,20 | 13,8069% | 102.348,20 | 645,14 | 4.954,23 | 97.393,97 | 11,7895% | 86,37 |
| Tesouro IPCA+ 7,50, custo 0,20 | 12,8320% | 99.627,33 | 623,77 | 4.538,73 | 95.088,61 | 10,9273% | 80,05 |
| Poupança | 8,3333% | 88.457,64 | 0,00 | isento | 88.457,64 | 8,3333% | 61,05 |

Extra: CDB 110% do CDI, 10.000 em aporte único, 6 meses (IR de 22,5%): saldo 10.729,08, IR 145,82, líquido 10.583,26.
