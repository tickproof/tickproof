---
name: tickproof-validate-feature
description: Validates a NeoForge mod feature in game against its spec (docs/features/*.md) through the Tickproof MCP server, and reports back with evidence. Use when asked to test, validate, verify or check in game a block, machine, item or mechanic of the mod, or after implementing or fixing a feature.
---

# Validate a feature in game

You drive the validation; Tickproof executes, observes and measures. You don't need to ask the user to open the game.

## 1. Understand the expected behavior
- Read the spec in `docs/features/<feature>.md`. Rules R1, R2... are what you will verify.
- No spec? Write a draft with verifiable rules (given / when / then, within N ticks), show it to the user, and only then
  test. Never invent expected behavior silently.
- Read the "Intentional behavior" section: what it lists is **not** a bug.

## 2. Prepare the instance
- Logic (machines, inventories, energy): `instance_start` with `type: "server"`. It is fast, headless and starts from a
  clean flat world (grass floor at y = -60 over stone; place blocks at y = -59).
- Visuals, GUI or rendering: `instance_start` with `type: "client"`, then `world_open`.
- On `BUILD_FAILED`: fix the code (file:line in the response) and try again.
- Changed Java code? Use `instance_restart`. New signatures and registrations need a restart.

## 3. Build the arena and act (deterministically)
1. Start with `time_control {action: "freeze"}`: nothing moves unless you say so.
2. Build everything in a single `batch_execute` (`world_set_blocks`, `inventory_insert`, `energy_insert`...).
3. Advance time with `wait_ticks {ticks: N}` (exact and fast) or, better, with
   `wait_until {conditions: [...], maxTicks: N}`: it stops on the exact tick the condition passed and returns expected
   vs. actual.
4. Measure with `check_conditions` (typed conditions: `block`, `inventory`, `energy`, `fluid`, `entities`, `nbt`, `logs`,
   `gui`, `inspector`), `inspect` (capabilities + NBT), `world_get_blocks` and `world_get_entities` (drops).
   `snapshot_region` before and `snapshot_diff` after show everything that changed. `events_poll {errorsOnly: true}`
   reports exceptions from the mod.
5. Manual interactions: `player_use` (right click, `item`, `sneak`) and `player_break` (with `item` = tool).
   GUI (menu logic, no pixels): `gui_open {pos, inventory: [{item, count}]}` → `gui_click {slot, mode}`
   (`quick_move` = shift-click) → `gui_state` (block/player slots, cursor, data slots such as progress/energy) →
   `gui_close`. The `gui_open` response lists each slot's index (the hotbar is usually at the end). In conditions,
   `{gui: {slot | carried | data, ...}}`; in scenarios, the steps `gui_open`/`gui_click`/`gui_button`/`gui_close`.
   To see the real screen (`client` instance): `gui_open {as: player}` → `screenshot {gui: true}`; then `gui_state`
   includes `sync.inSync` (the client shows what the server computes).
6. Persistence (what is saved to NBT): `block_reload {pos}` recreates the block entity from its saved NBT; inspect
   before and after (in scenarios, the `reload` step).
   If `inspect` returns `inspector`, prefer those named fields (`status`, `progress`...) over raw NBT: in conditions,
   `{inspector: {pos, field, equals | min | max}}`; the mod's test actions run with `inspector_action {pos, action, args}`
   (scenario step of the same name). No inspector? Suggest the user register one (see `docs/inspetores.md` in the
   Tickproof repository).
7. Use `command_run` only when there is no typed tool for the job.

Tips:
- Measure from a known state (inspect before and after). Tick order between neighboring blocks can cost 1 tick at the
  start.
- For edge cases (nearly full output, partial energy), set the state directly through NBT:
  `world_set_blocks {block: "mod:machine{energy:{energy:100},items:{...}}"}`.
- Planted bugs or mod flags: `instance_start {systemProperties: {...}}`.

## 4. Visual evidence (when the rule is visual)
`screenshot {from: [x,y,z], lookAt: [x,y,z]}` on the client instance. The image comes back in the response and the PNG
is saved in `run/tickproof/evidence/screenshots/`.

## 5. Turn what you validated into a regression test
Once a rule is verified, record it as a scenario that runs without AI. The full format comes from the `scenario_schema`
tool (or the `tickproof://scenario-schema` resource); `guide` explains the workflow.
1. Shortcut: before exploring the rule, `recording_start {name}`; when done, `recording_stop` and
   `recording_to_draft {id, spec, covers}`. The draft lands in `_drafts/` with relative positions and candidate
   assertions (observed values). Remove the candidates that don't belong to the rule.
   Large setup or complex NBT? `arena_capture {from, to, name}` (include the grass at y = -60 as the floor) returns
   `set_block` steps or saves a `.nbt` plus the `arena: { structure: ... }` snippet.
   Or write `src/tickproof/scenarios/_drafts/<feature>/<rule>.yaml` by hand with `spec`, `covers: [R1]`, `setup` and
   `steps` (positions relative to the arena, y = 0 is the floor). Prefer `assert_eventually`/`assert_never` with tick
   limits.
2. `scenario_validate {path}` until it is valid (errors include line and path).
3. `scenario_run {path}` until it passes. On failure, the report has the step, expected vs. actual, a `diagnosis`
   (hints: `exception`, `setup`, `partial`, `inert`, `timing`) and, in `report.json`,
   `evidence.changesSinceLastAction`: what the mod changed on its own in the arena since the scenario's last action
   (nothing changed = the mod did not react).
4. Confirm the scenario **catches the bug**: if the mod has bug flags, run it with `instance_restart {systemProperties}`
   and watch the scenario fail.
5. Move the file out of `_drafts/` and tell the user they need to review and approve it with
   `./gradlew tickproofApprove --scenario <id>`. **You never approve**: don't run that task and don't edit
   `manifest.json`.

## 6. Report
For each rule in the spec, give:
- **✅ / ❌ / ⚠️ not verified**;
- **observed** (measured numbers, tick) vs. **expected** (value from the spec);
- **evidence** (inspect output, screenshot path).

Keep **observed fact**, **hypothesis** and **suggestion** apart. On failure, point to the likely spot in the code.

## Non-negotiable rules
- Don't change the spec to make a test pass. If the spec is wrong, say so and ask.
- Don't edit scenarios with `approval: approved` (see `scenario_list`). If an approved scenario fails, the defect is in
  the mod until proven otherwise; if the test is wrong, explain why and ask for human review. `approval: modified` means
  someone changed an approved scenario: tell the user.
- After 3 failed fix attempts on the same rule, stop and deliver a diagnosis with evidence.
- `GAME_CRASHED` errors include the crash report: read that file before fixing anything.
- Finish with `instance_stop` when you are done.
