---
tipo: componente
componente: gradle-plugin
linguagem: Java
fase_introducao: F0
status: aceito
tags: [tickproof, tipo/componente, componente/gradle]
criado: 2026-12-16
atualizado: 2026-12-17
relacionados: ["[[ADR-017 Distribuição via Plugin Gradle e Skills]]", "[[ADR-006 Lançamento via Gradle do Projeto]]"]
---

# Plugin Gradle

## Responsabilidades
- Adicionar o mod `bridge` **somente** às run configurations de desenvolvimento e de teste (nunca à configuração de publicação).
- Criar runs dedicadas (`tickproofClient`, `tickproofServer`) com diretório `run/tickproof/` e propriedades de sistema (token, callback).
- Tasks:
  - `tickproofTest`: executa a suíte de regressão headless (local e CI).
  - `tickproofServe`: inicia o servidor MCP (útil para depuração).
  - `tickproofMcpConfig`: gera a configuração do cliente MCP (por exemplo `.mcp.json`) apontando para o jar do servidor MCP.
  - `tickproofApprove`: atualiza o manifesto de aprovados (ação humana, [[Proteção de Testes Aprovados]]).
  - `tickproofInit`: prepara o projeto do mod para agentes (`.mcp.json`, skill, seção do `AGENTS.md`, modelo de spec, `_drafts/`), sem sobrescrever o que existe (`--force` sobrescreve). Implementado em 2026-12-17; ver `docs/instalacao.md`. O `.mcp.json` usa o Java do toolchain do mod e o servidor MCP extraído do próprio plugin (ADR-017).
  - Checagem de compatibilidade (NeoForge mínimo da ponte, faixa de Minecraft do mod): aviso na configuração e erro ao lançar uma run `runTickproof*`.
- Configurar o source set de teste com cenários e estruturas.

## Instalação desejada (RNF-11)
```kotlin
plugins {
    id("net.neoforged.moddev") version "..."
    id("io.github.tickproof") version "0.1.0"   // ADR-027
}
tickproof {
    modId = "examplemod"
}
```
Depois: `./gradlew tickproofMcpConfig` e instalar as skills ([[Pacote de Skills para Agentes]]).

## Riscos
- Acoplamento às APIs do ModDevGradle (mudanças de versão).
