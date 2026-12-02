# InvestForce

App Android nativo (Kotlin + Jetpack Compose) com as ferramentas de investimento do [bergforce.com](https://bergforce.com/#/pt/falando-sobre-investimentos), por Lindemberg Venancio.

> Conteúdo educativo, não é recomendação de investimento.

## Estado atual

**Simulador e Comparador prontos** (fases 1 a 3 do [roteiro](docs/ROTEIRO.md)), com os mesmos cálculos do site, exportação e parâmetros.

As fontes Inter e JetBrains Mono vêm embutidas no app, sob a licença SIL Open Font License ([licencas/](licencas/)).

| Documento | Para que serve |
|---|---|
| [CLAUDE.md](CLAUDE.md) | Regras do projeto: stack, arquitetura, identidade visual, como compilar. O Claude Code lê este arquivo sozinho. |
| [docs/ROTEIRO.md](docs/ROTEIRO.md) | Fases da implementação, com checklist. |
| [docs/SIMULADOR.md](docs/SIMULADOR.md) | Especificação do Simulador de Investimentos: campos, fórmulas e saídas. |
| [docs/COMPARADOR.md](docs/COMPARADOR.md) | Especificação do Comparador de Investimentos: campos, fórmulas e saídas. |
| [docs/ACOES.md](docs/ACOES.md) | Ações baratas e Radar de dividendos: fonte de dados, filtros, nota e alertas. |
| [docs/PARAMETROS.md](docs/PARAMETROS.md) | Exportar e importar parâmetros (arquivo `.investforce.json` e links do site). |
| [docs/CELULAR.md](docs/CELULAR.md) | Como desenvolver, compilar e instalar o app usando só o celular. |
| [referencia/](referencia/) | As duas ferramentas originais do site, em HTML. São a fonte de verdade das fórmulas. |

## Funções

| Ferramenta | Situação |
|---|---|
| Simulador de Investimentos, com exportação Excel/CSV/PDF | Pronto |
| Comparador de Investimentos | Pronto |
| Exportar e importar parâmetros, links do site | Pronto |
| Abrir arquivos e links no app | A fazer (fase 4) |
| Ações baratas (30 ações, nota de 0 a 100, alertas de queda) | Pronto ([docs/ACOES.md](docs/ACOES.md)) |
| Radar de dividendos (DY recorrente, Bazin, Graham) | Pronto ([docs/ACOES.md](docs/ACOES.md)) |

## Como o APK é gerado

Não precisa de Android Studio. A cada push na branch `main`, o GitHub Actions roda os testes, compila o APK assinado e publica em **Releases**. No celular, basta abrir a página de Releases do repositório e instalar o APK mais recente. O passo a passo está em [docs/CELULAR.md](docs/CELULAR.md).
