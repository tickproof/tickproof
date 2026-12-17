---
tipo: adr
id: ADR-017
status: aceito
decisoes_origem: [D28, D29]
tags: [tickproof, tipo/adr, status/aceito]
criado: 2026-12-16
atualizado: 2026-12-17
relacionados: ["[[Plugin Gradle]]", "[[Pacote de Skills para Agentes]]"]
---

# ADR-017 — Distribuição via plugin Gradle; núcleo MCP agnóstico + skills

## Status
Aceito (2026-12-16)

## Contexto
O modder já usa Gradle (ModDevGradle) e JDK. O mod-ponte **nunca** pode ir parar no jar publicado do mod. O valor do fluxo depende do agente saber usar o Tickproof corretamente.

## Decisão
1. **Instalação via plugin Gradle**: injeta o mod-ponte apenas nas run configurations de desenvolvimento, cria tasks (por exemplo `tickproofTest`, `tickproofServe`) e provê o servidor MCP.
2. **Integração com agentes**: núcleo MCP agnóstico + **pacote de skills e instruções** (Claude Code primeiro; `AGENTS.md` genérico para outros agentes).

## Alternativas consideradas
| Alternativa | Vantagens | Desvantagens | Motivo da rejeição |
|---|---|---|---|
| Dependência manual + jar | Menos "mágica" | Mais passos; risco de empacotar a ponte | Atrito e risco |
| Template de projeto (MDK) | Ótimo para projetos novos | Ruim para mods existentes | Cobertura parcial |
| Só MCP, sem skills | Menos manutenção | Agente usa mal o fluxo | Valor menor |
| Foco exclusivo em Claude Code | Integração profunda | Fecha o público | Contraria ADR-001 |

## Resultado da implementação (2026-12-17)
- Um único artefato: o plugin `io.github.tickproof` (projeto `plugin-dist`) leva a ponte e o servidor MCP embutidos, sempre na
  mesma versão. A ponte entra só nas runs do Tickproof; `tickproofInit` extrai o servidor MCP para `~/.tickproof/<versão>/` e
  gera `.mcp.json` com o Java do toolchain do mod, a skill, a seção do `AGENTS.md` e o modelo de spec.
- O plugin checa a compatibilidade (NeoForge mínimo da ponte e a faixa de Minecraft do mod) no Gradle, antes de lançar.
- Release por tag no GitHub Actions (`release.yml`): GitHub Release com os jars e publicação no Gradle Plugin Portal.
  Id do plugin: `io.github.tickproof` ([[ADR-027 Nome Tickproof e Namespace io.github.tickproof]]).
- Instalação para um terceiro: 2 passos (aplicar o plugin e `./gradlew tickproofInit`), dentro da meta de RNF-11.

## Consequências
- Meta de usabilidade: instalação em até 3 passos (RNF-11).
- O plugin precisa acompanhar as versões do ModDevGradle.
