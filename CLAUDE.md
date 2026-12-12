# InvestForce: instruções do projeto

App Android **nativo** com as ferramentas de investimento do site bergforce.com. O dono do projeto desenvolve **pelo celular**, com o Claude Code ligado a este repositório, e não tem Android Studio. Tudo precisa compilar e ser testado no **GitHub Actions**.

## Regras de ouro

1. **Nativo de verdade:** Kotlin + Jetpack Compose. Nada de WebView, HTML, Capacitor, React Native ou Flutter.
2. **Idioma:** textos da interface, nomes de telas, mensagens de commit e comentários em **português do Brasil**. Identificadores de código (classes, funções, variáveis) podem ficar em português ou inglês, mas seja consistente dentro de cada arquivo.
3. **As fórmulas são as do site.** Os arquivos em `referencia/` são a fonte de verdade. As especificações em `docs/SIMULADOR.md` e `docs/COMPARADOR.md` resumem essas fórmulas. Se a doc e o HTML divergirem, vale o HTML. Os números do app precisam bater com os do site para as mesmas entradas.
4. **Todo push tem que compilar.** Antes de dar push, confira se o workflow vai passar: imports, versões e testes. Depois do push, acompanhe o run com `gh run watch` (se o `gh` estiver disponível) e corrija o que falhar.
5. **Lógica separada da tela.** Os cálculos ficam em Kotlin puro (sem `android.*`) e têm testes unitários JVM. É o que dá segurança para mexer pelo celular.
6. **Atualize o checklist** em `docs/ROTEIRO.md` ao concluir cada item.
7. Tom: educativo, sem linguagem de vendas nem promessas de retorno. Toda tela de resultado mostra: "Simulação educativa, não é recomendação de investimento."

## Stack

- Kotlin, Jetpack Compose, Material 3, Navigation Compose.
- Use as **versões estáveis mais recentes** de AGP, Gradle, Kotlin e Compose BOM no momento da implementação. Gerencie as versões pelo catálogo `gradle/libs.versions.toml`.
- JDK 21 no CI.
- `minSdk 26`, `targetSdk` e `compileSdk` = a API estável mais recente.
- `applicationId`: `com.bergforce.investforce`. Nome do app: **InvestForce**.
- Gráficos: desenhe com `Canvas` do Compose (linhas, área, linhas tracejadas de metas, marcadores). Evite bibliotecas de gráfico de terceiros.
- Rede: o Comparador busca os indicadores do Banco Central; as Ações baratas e o Radar de dividendos buscam as páginas do Fundamentus ([docs/ACOES.md](docs/ACOES.md)). Use `HttpURLConnection` + `kotlinx.serialization`, ou Ktor client. Não use Retrofit.
- Banco de dados: só as Ações baratas e o Radar usam Room (`mercado/dados`), com a atualização diária em WorkManager. Para guardar a última simulação e comparação, continue com DataStore.
- **Paridade com a web:** tudo o que as ferramentas fazem no site, o app também faz, incluindo exportar resultados (Excel, CSV, PDF) e links compartilháveis. Além disso, o app **exporta e importa os parâmetros** em arquivo `.investforce.json` ([docs/PARAMETROS.md](docs/PARAMETROS.md)).
- Arquivos: `FileProvider` + `Intent.ACTION_SEND` para compartilhar, `ACTION_CREATE_DOCUMENT` para "Salvar em…", `ACTION_OPEN_DOCUMENT` para importar. Sem permissão de armazenamento.
- PDF com `android.graphics.pdf.PdfDocument`; XLSX com um escritor próprio (`ZipOutputStream` + XML). Sem Apache POI. JSON com `kotlinx.serialization`.
- Sem analytics, anúncios ou rastreamento.

## Estrutura sugerida

```
app/src/main/java/com/bergforce/investforce/
├── MainActivity.kt
├── ui/theme/                Cores, tipografia e tema escuro (ver Identidade visual)
├── ui/home/                 Tela inicial com a lista de ferramentas
├── ui/componentes/          Campo de dinheiro, campo de %, cartão KPI, gráfico de linhas
├── simulador/
│   ├── SimuladorCalculo.kt  Lógica pura + data classes de entrada e saída
│   ├── SimuladorViewModel.kt
│   └── SimuladorTela.kt
├── comparador/
│   ├── ComparadorCalculo.kt
│   ├── IndicadoresBcb.kt    Busca Selic, CDI, TR e IPCA (Focus)
│   ├── ComparadorViewModel.kt
│   └── ComparadorTela.kt
└── util/Formatos.kt         Moeda pt-BR, %, parse de números "1.234,56"
app/src/test/...             Testes JVM dos cálculos
```

## Identidade visual (igual ao site)

| Uso | Cor |
|---|---|
| Fundo | `#0B0B0B` |
| Superfícies | `#141414` / `#1A1A1A` |
| Linhas e bordas | `#232323` / `#303030` |
| Laranja de destaque (botões, valores principais) | `#EE7430` |
| Laranja secundário (o "Force" do logo) | `#D9824B` |
| Pêssego (tags, metas) | `#EBC3A3` |
| Texto / texto apagado / texto mais apagado | `#EDEDED` / `#8C8C8C` / `#5E5E5E` |
| Série "Saldo" no gráfico | `#E0682A` |
| Série "Total investido" no gráfico | `#3B88D6` |
| Séries do Comparador (na ordem) | `#E0682A`, `#3B88D6`, `#199e70`, `#c98500`, `#d55181`, `#9085e9` |

- O app é **só tema escuro**.
- Fontes: Inter (texto) e JetBrains Mono (rótulos em caixa alta e eixos do gráfico). Use os arquivos de fonte em `res/font`, sem depender de internet.
- Logo em texto: "Invest" em `#EDEDED` + "Force" em `#D9824B`, negrito.
- Ícone do app: fundo `#0B0B0B` com um gráfico de linha subindo em laranja `#EE7430`. Faça como adaptive icon em vetor (`res/drawable`).

## Formatos numéricos

- Moeda: `R$ 1.234,56` (`Locale("pt","BR")`). Valores grandes nos eixos ficam compactos: `R$ 1,2 mil`, `R$ 3,4 mi`, `R$ 1,1 bi`.
- Os campos de dinheiro usam máscara de caixa eletrônico: só dígitos, sempre 2 casas, e cada dígito novo entra pela direita (`100,00` + `0` → `1.000,00`). Teclado numérico.
- Os campos de % aceitam vírgula ou ponto (`10,5` ou `10.5`).
- O parse segue o `parseNum` do site: `"1.234,56"` → 1234.56; `"5.5"` → 5.5; `"1.000"` → 1000.

## Compilação e CI

O workflow `.github/workflows/android.yml` (a criar na fase 1) deve:

1. Rodar em push na `main`, em pull request e em `workflow_dispatch`.
2. Usar `actions/setup-java` (temurin 21) e `gradle/actions/setup-gradle`.
3. Rodar `./gradlew testDebugUnitTest assembleRelease`.
4. Assinar o APK com a chave dos secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD` e `KEY_ALIAS` (a chave é PKCS12, então a senha da chave é a mesma do keystore; o secret `KEY_PASSWORD` não é usado). Se os secrets não existirem, gere um APK debug e avise no resumo do run.
5. Usar `versionCode = GITHUB_RUN_NUMBER` e `versionName` do `build.gradle.kts`.
6. No push para a `main`, publicar uma **Release** `v<versionName>-<run_number>` com o APK anexado, nomeado `InvestForce-<versionName>-<run_number>.apk` (o número do build no nome deixa claro qual versão é cada arquivo).

**A chave de assinatura tem que ser sempre a mesma.** Com uma chave diferente, o Android recusa a atualização e obriga a desinstalar o app. Nunca faça commit de `.jks`, `.keystore` ou senhas.

## Fora do escopo (não fazer sem pedido explícito)

- Publicar na Play Store.
- Login, contas ou servidor próprio.
- Nas Ações baratas, **nunca** use o nome "Clube do Valor" nem a expressão "ações mais baratas da bolsa" no app.
- As telas das Ações baratas e do Radar usam o rodapé "Informativo; não é recomendação de investimento." no lugar do aviso de simulação.
