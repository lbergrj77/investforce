# InvestForce

App Android nativo (Kotlin + Jetpack Compose) com as ferramentas de investimento do [bergforce.com](https://bergforce.com/#/pt/falando-sobre-investimentos), por Lindemberg Venancio.

> Conteúdo educativo, não é recomendação de investimento.

## Estado atual

**Fase 1 (esqueleto) pronta:** tela inicial, navegação, tema, formatos numéricos com testes e o workflow que gera o APK. As ferramentas aparecem como "Em construção" até as fases 2 e 3 do [roteiro](docs/ROTEIRO.md).

As fontes Inter e JetBrains Mono vêm embutidas no app, sob a licença SIL Open Font License ([licencas/](licencas/)).

| Documento | Para que serve |
|---|---|
| [CLAUDE.md](CLAUDE.md) | Regras do projeto: stack, arquitetura, identidade visual, como compilar. O Claude Code lê este arquivo sozinho. |
| [docs/ROTEIRO.md](docs/ROTEIRO.md) | Fases da implementação, com checklist. |
| [docs/SIMULADOR.md](docs/SIMULADOR.md) | Especificação do Simulador de Investimentos: campos, fórmulas e saídas. |
| [docs/COMPARADOR.md](docs/COMPARADOR.md) | Especificação do Comparador de Investimentos: campos, fórmulas e saídas. |
| [docs/PARAMETROS.md](docs/PARAMETROS.md) | Exportar e importar parâmetros (arquivo `.investforce.json` e links do site). |
| [docs/CELULAR.md](docs/CELULAR.md) | Como desenvolver, compilar e instalar o app usando só o celular. |
| [referencia/](referencia/) | As duas ferramentas originais do site, em HTML. São a fonte de verdade das fórmulas. |

## Funções

| Ferramenta | Situação |
|---|---|
| Simulador de Investimentos, com exportação Excel/CSV/PDF | A fazer (fase 2) |
| Comparador de Investimentos | A fazer (fase 3) |
| Exportar e importar parâmetros, links do site | A fazer (fases 2 e 3) |
| Abrir arquivos e links no app | A fazer (fase 4) |
| Ações Descontadas | Ideia futura (fase 5) |

## Como o APK é gerado

Não precisa de Android Studio. A cada push na branch `main`, o GitHub Actions roda os testes, compila o APK assinado e publica em **Releases**. No celular, basta abrir a página de Releases do repositório e instalar o APK mais recente. O passo a passo está em [docs/CELULAR.md](docs/CELULAR.md).
