<!-- tickproof:begin -->
## Validating features in game with Tickproof
The `tickproof` MCP server (see `.mcp.json`) controls a real Minecraft instance running this mod. Required workflow:
1. **Spec first.** Read `docs/features/<feature>.md` (rules R1, R2…; template in `docs/features/_TEMPLATE.md`).
   If there is no spec, propose one before testing.
2. **Instance:** `instance_start` (`server` for logic; `client` + `world_open` for visuals/GUI). Fix `BUILD_FAILED`
   using the file:line it reports. After changing Java code, use `instance_restart`.
3. **Determinism:** `time_control freeze` → build the arena with `batch_execute` → `wait_ticks N` or `wait_until` →
   measure (`check_conditions`, `inspect`, `world_get_blocks`, `world_get_entities`). Always wait in ticks.
4. **Report per rule:** ✅/❌/not verified, observed vs. expected values, evidence. Keep facts, hypotheses and
   suggestions apart.
5. **Regression:** record what you validated as a YAML scenario in `src/tickproof/scenarios/_drafts/`
   (`scenario_validate` → `scenario_run`). Approval (`./gradlew tickproofApprove`) is a human action: never run it and
   never edit `src/tickproof/manifest.json`.
6. **Limits:** never change the spec or approved tests to make them pass. Stop after 3 failed attempts on the same rule
   and deliver a diagnosis. On `GAME_CRASHED`, read the crash report it points to.
7. Finish with `instance_stop`.

Details: skill `.claude/skills/tickproof-validate-feature/SKILL.md`.
<!-- tickproof:end -->
