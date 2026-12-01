# Simulador de Investimentos: especificação

Fonte de verdade: [`referencia/simulador-de-investimentos.html`](../referencia/simulador-de-investimentos.html). O cálculo está na função `simulate()` e a leitura dos campos em `readParams()`.

Resumo da tela: simula mês a mês a evolução do patrimônio com aporte inicial, aportes mensais, rentabilidade e inflação, e mostra quando até 4 metas são atingidas.

## Entradas

### Etapas (de 1 a 8)

Cada etapa tem rentabilidade e aportes próprios. O saldo passa de uma etapa para a seguinte.

| Campo | Regra | Padrão |
|---|---|---|
| Aporte inicial (etapa 1) / Aporte extra no início da etapa (etapas 2+) | ≥ 0, opcional | 10.000,00 |
| Aporte mensal | ≥ 0, opcional | 1.000,00 |
| Aporte anual + "No mês de" (jan a dez) | ≥ 0, opcional; mês padrão dezembro | vazio / dez |
| Rentabilidade anual (% a.a.) | obrigatório, de −90 a 500 | 10 |
| Inflação anual (% a.a.) | opcional, de −50 a 500 | vazio |
| Duração (anos) | obrigatório, de 1 a 80, inteiro | 20 |

- A soma das durações não pode passar de 80 anos.
- Ações: **Adicionar etapa** (herda taxa, inflação e mês do aporte anual; aporte mensal vazio; 5 anos), **Clonar esta etapa** (cópia exata) e **Remover esta etapa**. Ao adicionar ou clonar, pergunte a posição: "Antes da etapa N" ou "Depois da etapa N (no fim)". O padrão é logo depois da etapa atual.
- Abaixo do carrossel: "Do ano X ao ano Y da simulação · dos A aos B anos de idade" e "Período total: N anos em K etapas · você terá I anos no fim".

### Campos gerais

| Campo | Regra |
|---|---|
| Aportes avulsos | lista de {mês (AAAA-MM), valor}. Valores únicos (venda de um bem, bônus). Avulsos no mesmo mês são somados. Avise "Fora do período simulado (jan/2026 a dez/2045): não será considerado." quando o mês cair fora. Ao adicionar, sugira o mês de início + 1 ano. |
| Idade atual | opcional, de 0 a 120 (parte inteira) |
| Início | mês/ano, padrão o mês atual |
| Aporte feito no | **Fim do mês** (padrão) ou **Início do mês** |
| Descontar a inflação (valores de hoje) | só habilitado se alguma etapa tiver inflação ≠ 0 |
| Reajustar o aporte mensal pela inflação | só habilitado se alguma etapa tiver inflação ≠ 0 |
| Metas | 4 metas de **saldo** e 4 de **rendimento mensal**, em conjuntos separados. O formulário mostra o conjunto do modo atual do gráfico. |

## Cálculo (mês a mês)

```
i_etapa    = (1 + taxa/100)^(1/12) − 1          // taxa mensal equivalente
iInf_etapa = (1 + inflacao/100)^(1/12) − 1

mês 0 (data de início):
  saldo = investido = inicial + avulso(mês de início)
  defl = 1

para cada etapa k, para j = 1 .. anos*12:
  m += 1
  se reajuste e j > 1 e (j−1) % 12 == 0:  fator *= 1 + inflacao/100   // fator recomeça em 1 em cada etapa
  defl *= 1 + iInf_etapa
  data do mês m = início + m meses
  extra  = (k > 0 e j == 1) ? inicial_da_etapa : 0      ; saldo += extra
  mensal = mensal_etapa * fator
  anual  = (anual_etapa > 0 e mês_calendário == mesAnual) ? anual_etapa * fator : 0
  avulso = soma dos avulsos daquele AAAA-MM
  aporte = mensal + anual + avulso
  se "início do mês": saldo += aporte; juros = saldo * i; saldo += juros
  senão:              juros = saldo * i; saldo += juros + aporte
  investido += aporte + extra
  jurosAcumulados += juros
  guarda a linha {m, data, etapa, aporte(=aporte+extra), mensal, anual, avulso, extra, juros, investido, jurosAc, saldo, defl}
```

- **Valores de hoje:** quando "Descontar a inflação" está marcado, todo valor exibido é `valor / defl` daquela linha.
- **Idade no mês m:** `idade + floor(m/12)`.

## Saídas

1. **KPIs:**
   - Saldo final ("em dez/2045 · aos 55 anos · valores de hoje").
   - Total investido ("240 meses em 2 etapas").
   - Juros ganhos (saldo − investido; "X% do saldo final").
   - Rendimento mensal = `saldo_final × i_da_última_etapa` (÷ defl se for real). O "i" explica: *"É quanto o saldo final rende em um mês… quanto você poderia sacar por mês, só dos rendimentos, sem diminuir o valor acumulado, se parasse de aportar no fim do período."* Se a última etapa tiver inflação, acrescente "Ganho real: ((1+taxa)/(1+inf) − 1)% a.a.".
2. **Gráfico** com alternância **Saldo** | **Rendimento mensal**:
   - Modo Saldo: área laranja "Saldo" (`#E0682A`) e área azul "Total investido" (`#3B88D6`).
   - Modo Rendimento: área laranja com os juros de cada mês.
   - Eixo X em meses, com marcas a cada 12/24/60/120 meses conforme a duração (≤120, ≤360, ≤600 ou mais). O rótulo é a idade, se informada, ou "Na" anos.
   - Etapas: linha vertical cinza `#4a4a4a` no início de cada etapa, com o rótulo "Etapa N" (ou "EN" quando falta espaço).
   - Metas: linha tracejada pêssego horizontal no valor, rótulo "Meta N · R$ 250 mil" e, se atingida, uma bolinha pêssego no ponto com o rótulo "12a 3m · 47 anos". Metas acima de 1,6× o máximo da série não esticam o eixo: aparecem como "↑ acima do gráfico: Meta 3 · R$ 2 mi".
   - Toque/arraste mostra: data, mês, duração, idade, etapa, os valores das séries, o rendimento do mês, os juros acumulados e os aportes anual/avulso/extra quando houver.
3. **Metas:** a primeira linha com valor ≥ meta (no modo Rendimento, só a partir do mês 1). Exemplo: "Meta 1 · R$ 250.000,00 · Atingida em mar/2038, mês 146 · aos 47 anos · 12 anos e 2 meses". Se não for atingida: "Não atingida em 20 anos · Faltam R$ X no fim do período".
4. **Tabela** com visão **Anual** | **Mensal**. Colunas: Ano/Mês, Data, Idade (se houver), Etapa (se >1), Aporte (com inflação: "Aporte" e "Aporte (valores de hoje)"), Juros, Total investido, Juros acumulados, Saldo. Na visão anual, aportes e juros somam os 12 meses e o saldo é o do último mês do ano. A linha em que a meta foi atingida fica destacada.
5. Nota: "Simulação educativa, não é recomendação de investimento. A rentabilidade anual é convertida na taxa mensal equivalente, (1 + a)^(1/12) − 1, e considerada constante. Não considera Imposto de Renda, IOF, taxas de administração ou custódia. Rentabilidade passada não garante rentabilidade futura."

## Exportação

Três botões abaixo da tabela: **Excel**, **CSV** e **PDF**. Eles exportam **sempre mês a mês**, mesmo com a tabela na visão anual. Abrem a janela de compartilhar, com a opção "Salvar em…". O nome do arquivo é `simulacao-investimentos-AAAA-MM-DD.<ext>`. Referência: funções `exportRows()`, `paramLines()`, `exportCSV()`, `exportXLSX()` e `exportPDF()` do HTML.

- **Colunas** (`exportRows`): Mês, Data, [Idade], [Etapa], Aporte, [Aporte em valores de hoje], Juros do mês, Total investido, Juros acumulados, Saldo nominal, [Saldo em valores de hoje]. As colunas entre colchetes só aparecem quando há idade, mais de uma etapa ou inflação.
- **Parâmetros** (`paramLines`): uma linha por etapa ("Etapa 1" / "Etapa única": anos, idades, aportes, taxa a.a. e a.m., inflação), reajuste, cada aporte avulso, idade atual, período total, quando é feito o aporte, valores exibidos e cada meta (atingida em… / não atingida).
- **CSV:** separador `;`, números com vírgula decimal e sem separador de milhar, textos entre aspas, BOM UTF-8 e quebra de linha `\r\n`.
- **Excel (.xlsx):** aba "Parâmetros" (título "Simulador de Investimentos · InvestForce", linha em branco, cabeçalho "Parâmetro | Valor" e as linhas; larguras 30 e 70) e aba "Mês a mês" (formato `"R$" #,##0.00` nas colunas de dinheiro, 1ª linha congelada). Gere o arquivo com um escritor próprio de SpreadsheetML (`ZipOutputStream` + XML). Não use Apache POI, que é grande demais para o app.
- **PDF (A4, `android.graphics.pdf.PdfDocument`):** faixa escura no topo com "Simulador de Investimentos" em laranja e "InvestForce · gerado em dd/mm/aaaa" à direita; tabela de parâmetros; legenda e imagem do gráfico atual sobre fundo `#141414`; página "Resumo anual"; páginas "Mês a mês" com o cabeçalho repetido; rodapé em todas as páginas com "Simulação educativa, não é recomendação de investimento. Não considera IR, IOF ou taxas." e "n/total".

## Parâmetros

Exportar e importar os parâmetros: ver [PARAMETROS.md](PARAMETROS.md).

## Link compartilhável

URL: `https://bergforce.com/files/pt/falando-sobre-investimentos/simulador-de-investimentos.html?<query>`

Parâmetros: `inicio`, `idade`, por etapa `e<N>i` (inicial/extra), `e<N>m` (mensal), `e<N>y` (anual), `e<N>n` (mês do anual), `e<N>t` (taxa), `e<N>f` (inflação), `e<N>a` (anos); `aporte=fim|inicio`; `real=1`; `reajuste=1`; metas `meta1..4` e `renda1..4`; avulsos `av=2030-05_50000,00;2032-12_10000,00`; `grafico=renda`; `tabela=mensal`.

## Casos de teste

Valores gerados com as fórmulas do site (tolerância de R$ 0,01). Início em 2026-01.

| Caso | Entradas | Saldo final | Investido | Rend. mensal | Saldo no mês 12 |
|---|---|---|---|---|---|
| S1 padrão | 10.000 + 1.000/mês, 10% a.a., 20 anos, fim do mês | 785.534,23 | 250.000,00 | 6.263,96 | 23.540,54 |
| S2 início do mês | igual ao S1, aporte no início do mês | 791.261,73 | 250.000,00 | 6.309,63 | 23.640,54 |
| S3 inflação + reajuste | S1 com inflação 4% e reajuste | 1.015.418,32 (real: 463.423,67) | 367.336,94 | 8.097,09 | 23.540,54 |
| S4 etapas + anual + avulso | Etapa 1: 10.000 + 1.000/mês + 5.000 em dez, 10%, 10 anos. Etapa 2: extra 20.000 + 2.000/mês, 8%, 5 anos. Avulso de 50.000 em 2030-06 | 750.155,12 | 370.000,00 | 4.826,52 | 28.580,41 |
