# Desenvolver pelo celular

O fluxo é: **pedir a mudança → push → GitHub Actions compila → instalar o APK da Release**. Não precisa de computador.

## 1. Fazer mudanças

**Com o Claude Code (recomendado):** abra o Claude Code no app do Claude ou em claude.ai/code no navegador do celular. Conecte sua conta do GitHub e escolha este repositório. Peça em português, por exemplo:

- "Implemente a fase 1 do docs/ROTEIRO.md."
- "No Simulador, adicione o campo de idade conforme o docs/SIMULADOR.md."
- "O último build falhou, veja o log e corrija."

O Claude lê o `CLAUDE.md` sozinho e segue as regras do projeto.

**Edição rápida sem IA:** no app do GitHub ou em github.com, abra o arquivo, toque no lápis, edite e faça o commit na `main`.

## 2. Acompanhar a compilação

No app do GitHub: repositório → **Actions**. Cada push gera um run. Verde: o APK está pronto. Vermelho: abra o run, copie o erro e peça ao Claude para corrigir.

## 3. Instalar o APK

1. Repositório → **Releases** → a release mais recente → toque em `InvestForce-<versão>-<build>.apk` (ex.: `InvestForce-0.10.0-27.apk`).
2. Na primeira vez, o Android pede para permitir "instalar apps desconhecidos" para o navegador ou o app do GitHub. Permita.
3. As próximas versões instalam por cima, mantendo os dados, **desde que a chave de assinatura seja a mesma**.

## Chave de assinatura

Feito **uma vez só**, num computador com Java (ou pedindo ao Claude Code num computador):

```bash
keytool -genkeypair -v -keystore investforce.jks -alias investforce \
  -keyalg RSA -keysize 4096 -validity 10000
# Converter para texto e colar no secret:
base64 -w0 investforce.jks > investforce.jks.b64
```

No GitHub: **Settings → Secrets and variables → Actions → New repository secret**:

| Secret | Valor |
|---|---|
| `KEYSTORE_BASE64` | conteúdo do `investforce.jks.b64` |
| `KEYSTORE_PASSWORD` | senha do keystore |
| `KEY_ALIAS` | `investforce` |
| `KEY_PASSWORD` | senha da chave |

Guarde o `investforce.jks` e as senhas fora do repositório, num gerenciador de senhas ou no Drive. **Se perder a chave, não dá mais para atualizar o app instalado**: vai ser preciso desinstalar e instalar de novo.
