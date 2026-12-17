---
tipo: adr
id: ADR-027
status: aceito
decisoes_origem: [D35]
tags: [tickproof, tipo/adr, status/aceito]
criado: 2026-12-17
atualizado: 2026-12-17
relacionados: ["[[ADR-017 Distribuição via Plugin Gradle e Skills]]", "[[Status do Planejamento]]"]
---

# ADR-027 — Nome Tickproof e namespace io.github.tickproof

## Status
Aceito (2026-12-17), decidido pelo usuário.

## Contexto
O projeto nasceu com o codinome provisório "CraftAI" (D35). Antes da primeira publicação (o id de um plugin no Gradle
Plugin Portal não pode ser renomeado), o nome foi revisto:
- "CraftAI" colidia com um mod "CraftAI Minecraft" no Modrinth, com mods de IA parecidos (CraftyAI, CraftAgent) e com a
  empresa francesa Craft AI (plataforma de agentes de IA, mesmo ramo);
- "AI" no nome sugere um mod de IA no jogo, quando o diferencial é QA com regressão determinística, sem IA no veredito
  (ADR-013).

Alternativas avaliadas (2026-12-17): **Assay** (ensaio de minério; ótimo conceito, mas `assay.dev`, `assay.com` e a
org `assay` no GitHub já tinham dono) e **Tickproof** (livre no GitHub, Modrinth, CurseForge e Plugin Portal).

## Decisão
- Nome do produto: **Tickproof** ("à prova de tick": testes determinísticos, medidos em ticks).
- Sem domínio próprio: namespace **`io.github.tickproof`**, da organização [github.com/tickproof](https://github.com/tickproof),
  aceito pelo Plugin Portal. Plugin `io.github.tickproof`; group e pacotes Java `io.github.tickproof.*`.
- Demais nomes derivados: mods `tickproof_bridge` e `tickproof_example`; tasks `tickproofTest`, `tickproofInit`,
  `tickproofApprove`...; propriedades `tickproof.*`; diretórios `run/tickproof/`, `src/tickproof/`, `build/tickproof/`;
  servidor MCP `tickproof` (`tickproof-mcp.jar`, `tickproof://guide`); chave de formato `tickproof: 1` nos cenários.

## Consequências
- Renome mecânico de todo o repositório (código, ids, documentação e Vault) num único commit, antes da 1ª publicação.
- Mods que já usavam o CraftAI (MysticRealm) trocam o id do plugin, o `.mcp.json` e as pastas `src/craftai` →
  `src/tickproof`.
- Sem marca registrada verificada; checar INPI/USPTO antes de uma divulgação ampla. Em mods de performance do CurseForge
  há muitos nomes com "Tick": o subtítulo "QA automatizado para mods NeoForge" evita confusão.
- Ponto em aberto: confirmar na 1ª publicação que o Portal aceita o namespace de organização (se não aceitar, usar
  `io.github.<usuário>.tickproof`).
