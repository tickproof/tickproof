---
tipo: testes
status: proposto
tags: [tickproof, tipo/testes]
criado: 2026-12-16
atualizado: 2026-12-17
relacionados: ["[[EP-14 Regressão em CI e JUnit]]", "[[CI e Execução Headless]]", "[[Proteção de Testes Aprovados]]"]
---

# Regressão e CI

## Execução local
`./gradlew tickproofTest` → servidor de GameTest headless (`runTickproofGameTest`, diretório `run/tickproof/gametest/`) → todos os
cenários **aprovados** → resumo no console + JUnit XML em `build/tickproof/gametest/junit.xml`. Código de saída ≠ 0 se algum falhar.

**Implementado (2026-12-16):** `tickproofTest`, `tickproofCompileRegression` (aplica o manifesto e falha em "teste modificado"),
`-Ptickproof.includeUnapproved=true` (inclui os não aprovados; os aprovados continuam conferidos),
`-Ptickproof.tests=<seletor>` (ex.: `meumod:crusher/*`, repassado como `--tests` ao servidor de GameTest) e
`-Ptickproof.repeat=N` (`--repeatCount`; cada repetição aparece no JUnit). Medição de referência: suíte do triturador
×20 = 180 execuções, 0 falhas.
Feitos em 2026-12-17: taxa de instabilidade agregada, `run.json` + `-Ptickproof.replay=<run-id>`, pacote de evidências
por falha no relatório, contador de falhas consecutivas e `-Ptickproof.tags=gui,!lento` (filtra pelo campo `tags` dos
cenários: com nomes positivos, só os que têm ao menos um; `!tag` exclui).

## Execução em CI (exemplo conceitual, GitHub Actions)
```yaml
jobs:
  tickproof:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with: { distribution: temurin, java-version: 25 }
      - run: ./gradlew tickproofTest
      - uses: actions/upload-artifact@v4
        if: always()
        with: { name: tickproof-report, path: build/tickproof/gametest/ }
```
- Cenários só de servidor rodam sem display.
- Cenários com passos de cliente (F3+) usam cliente headless: HeadlessMC com Xvfb ([[CI e Execução Headless]]).

## Política de resultado
| Situação | Resultado do job |
|---|---|
| Todos os aprovados passaram | ✅ |
| Algum aprovado falhou | ❌ |
| Cenário aprovado modificado sem atualização do manifesto | ❌ com mensagem "teste modificado" ([[Proteção de Testes Aprovados]]) |
| Rascunhos falhando | ⚠️ não bloqueia (informativo) |
| Cenário flaky detectado (`--repeat`) | ❌ no job de estabilidade |

**Job de estabilidade (implementado em 2026-12-17):** `.github/workflows/stability.yml` (semanal + manual) roda
`tickproofTest -Ptickproof.repeat=100`. O `tickproofReport` agrega as execuções por cenário: `report.html` ganha a tabela
"Estabilidade" (execuções, falhas, taxa, diagnóstico estável / falha sempre / INSTÁVEL) e o log avisa cada cenário instável.
