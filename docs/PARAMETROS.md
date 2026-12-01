# Exportar e importar parâmetros

As duas ferramentas permitem **salvar os parâmetros** de uma simulação ou comparação e **carregá-los de volta**, no mesmo celular, em outro celular ou no site. É o equivalente do botão "Copiar link" da web, com mais opções.

## Botões em cada ferramenta

Menu **⋮** na barra do topo:

| Ação | O que faz |
|---|---|
| **Exportar parâmetros** | Gera o arquivo `.investforce.json` e abre a janela de compartilhar do Android (WhatsApp, Drive, e-mail…). Também oferece "Salvar em…", que usa `ACTION_CREATE_DOCUMENT` e salva onde a pessoa escolher. |
| **Importar parâmetros** | Abre o seletor de arquivos (`ACTION_OPEN_DOCUMENT`, tipos `application/json` e `*/*`) e carrega o arquivo. |
| **Copiar link** / **Compartilhar link** | Gera o link da mesma ferramenta no site, com os parâmetros (formato nas specs), para abrir em qualquer navegador. |
| **Colar link** | Lê da área de transferência um link do site (`simulador-de-investimentos.html?…` ou `comparador-de-investimentos.html#s=…`) e carrega os parâmetros. |
| **Limpar** / **Restaurar exemplo** | Igual ao site. |

O app também deve **abrir arquivos `.investforce.json`** recebidos de outro app (intent-filter `ACTION_VIEW`/`ACTION_SEND` com `application/json`) e, opcionalmente, links de `bergforce.com` dessas duas páginas (App Links). Ao abrir, ele vai direto para a ferramenta certa e pergunta: "Substituir os parâmetros atuais?".

## Formato do arquivo

Nome sugerido: `simulacao-2026-12-01.investforce.json` ou `comparacao-2026-12-01.investforce.json`.

```json
{
  "app": "InvestForce",
  "formato": 1,
  "ferramenta": "simulador",
  "criadoEm": "2026-12-01T14:30:00-03:00",
  "nome": "Aposentadoria aos 60",
  "parametros": { }
}
```

- `ferramenta`: `"simulador"` ou `"comparador"`.
- `nome`: opcional, digitado pela pessoa ao exportar.
- Os valores dos campos são **textos como digitados** (`"10.000,00"`, `"10,5"`), iguais aos do link do site. Assim, arquivo e link carregam exatamente a mesma coisa.

### `parametros` do Simulador

```json
{
  "inicio": "2026-01",
  "idade": "35",
  "aporte": "fim",
  "real": false,
  "reajuste": false,
  "etapas": [
    { "inicial": "10.000,00", "mensal": "1.000,00", "anual": "", "mesAnual": "12",
      "taxa": "10", "inflacao": "", "anos": "20" }
  ],
  "avulsos": [ { "mes": "2030-05", "valor": "50.000,00" } ],
  "metas": { "saldo": ["250.000,00", "", "", ""], "renda": ["3.000,00", "", "", ""] },
  "grafico": "saldo",
  "tabela": "anual"
}
```

### `parametros` do Comparador

```json
{
  "unidade": "anos",
  "inicial": "10.000,00", "mensal": "1.000,00", "prazo": "5",
  "selic": "13,75", "cdi": "13,65", "ipca": "4,96", "tr": "2,05",
  "investimentos": [
    { "nome": "CDB 100% do CDI", "tipo": "cdb", "idx": "cdi", "taxa": "100", "custo": "", "cor": 0 }
  ],
  "taxaEquivalente": "90"
}
```

Os códigos de `tipo` e `idx` estão em [COMPARADOR.md](COMPARADOR.md#link-compartilhável).

## Regras de importação

1. Valide `app == "InvestForce"` e `ferramenta`. Se a ferramenta for a outra, ofereça abrir a ferramenta certa.
2. `formato` maior que o suportado: avise "Arquivo de uma versão mais nova do app" e tente carregar o que der.
3. Campo ausente ou inválido: use o padrão e liste os avisos num snackbar ("2 campos ignorados"). Nunca trave o app.
4. Respeite os limites das specs: até 8 etapas, até 6 investimentos, tipos e indexadores válidos (indexador inválido vira o primeiro do tipo) e cores sem repetição.
5. Um link do site carregado pelo Comparador **mantém os indicadores do link** e não busca os do Banco Central. Avise: "Indicadores do link compartilhado. Edite se quiser usar os valores atuais." (igual ao site).
6. Testes unitários: exportar → importar devolve os mesmos parâmetros (ida e volta), tanto pelo arquivo quanto pelo link, nas duas ferramentas.
