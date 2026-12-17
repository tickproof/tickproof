---
tipo: mcp
status: proposto
tags: [tickproof, tipo/mcp, componente/mcp]
criado: 2026-12-16
atualizado: 2026-12-17
relacionados: ["[[Catálogo de Ferramentas MCP]]", "[[Descoberta e Ferramentas Dinâmicas]]"]
---

# Resources MCP

Informação consultável e relativamente estável, exposta como **Resources** em vez de ferramentas.

| URI (proposta) | Conteúdo | Fase |
|---|---|---|
| `tickproof://instance/info` | Versões (MC, NeoForge, Java), topologia, estado | F0 |
| `tickproof://mods` | Mods carregados (id, versão) | F1 |
| `tickproof://registry/{tipo}` | Blocos, itens, entidades, menus, block entities (paginado, filtrável por namespace) | F1 |
| `tickproof://recipes/{tipo}` | Receitas por tipo (inclui receitas de mods) | F1 |
| `tickproof://capabilities` | Capabilities conhecidas e quais blocos as expõem | F1 |
| `tickproof://scenario-schema` | JSON Schema dos cenários | F2 |
| `tickproof://scenarios` | Cenários do projeto: rascunhos, aprovados, modificados | F2 |
| `tickproof://specs` | Specs de feature e cobertura por cenário | F2 |
| `tickproof://runs/{id}` | Resumo de execução e índice de evidências | F1 |
| `tickproof://guide` | Guia curto de uso para o agente (complementa as skills) | F1 |

## Estado (2026-12-16)
Implementados: `tickproof://guide`, `tickproof://specs`, `tickproof://scenarios` e (2026-12-17) `tickproof://scenario-schema`, com as
ferramentas equivalentes `guide`, `spec_coverage`, `scenario_list` e `scenario_schema`. Os demais seguem planejados.

## Observação
Nem todo cliente MCP usa Resources bem. Para cada Resource essencial existe uma ferramenta equivalente de leitura (RNF-14).
