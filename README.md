# Tickproof

**English** · [Português](README.pt-BR.md)

**Open-source automated QA for NeoForge mods, driven by AI agents over MCP.**

Your agent (e.g. Claude Code) boots a real Minecraft instance with your mod, explores the world through typed tools
(place blocks, insert items, read capabilities, control time), checks the behavior against the feature's spec, and turns
what it validated into **deterministic regression tests**: YAML scenarios that become native GameTests and run without
AI, including in CI.

> Status: **early alpha.** Live exploration (server, and client with screenshots), YAML scenarios run live and as native
> GameTests, an approval manifest, CI regression, an HTML report, semantic GUI control and a mod inspector API all work.
> Expect breaking changes before 1.0. See the [roadmap](vault/09%20-%20Roadmap/Roadmap.md) (in Portuguese).

Platform: Minecraft / NeoForge **26.1.x**, Java 25.

## Quickstart for your mod
1. Apply the plugin next to ModDevGradle. In `build.gradle`:
   ```groovy
   plugins {
       id 'net.neoforged.moddev' version '2.0.150'
       id 'io.github.tickproof' version '<latest>'
   }
   ```
   The plugin ships with the bridge mod and the MCP server embedded, so this is the only dependency. Until it is
   approved on the Gradle Plugin Portal, install it locally from this repository with `./gradlew tickproofInstallLocal`
   and add `mavenLocal()` to `pluginManagement.repositories`.
2. Prepare the project for your agent:
   ```
   ./gradlew tickproofInit
   ```
   This writes `.mcp.json`, a Claude Code skill, an `AGENTS.md` section, a spec template and a drafts folder. It never
   overwrites existing files unless you pass `--force`.
3. Open your agent in the mod folder, approve the `tickproof` MCP server and ask, for example:
   > "Start a server, build my machine next to a power source, insert 3 iron ores and check rule R1 of its spec."

Step-by-step guide: [docs/installation.md](docs/installation.md).

## How it works
```
AI agent ──MCP (stdio)──▶ Tickproof MCP server ──Gradle──▶ runTickproofServer / runTickproofClient
                                ▲                                   │
                                └──── JSON-RPC over WebSocket ◀─────┘ bridge (dev-only mod, loopback + token)
```
- **`mcp-server/`**: MCP server (Java, official MCP SDK). Launches and controls instances and audits calls.
- **`bridge/`**: bridge mod, injected only into Tickproof runs. It executes operations on the server thread.
- **`gradle-plugin/`**: the `io.github.tickproof` plugin. It adds the bridge, the `tickproofServer`/`tickproofClient`/
  `tickproofGameTest` runs and the `tickproofTest`/`tickproofApprove`/`tickproofInit` tasks to your mod.
- **`plugin-dist/`**: the published plugin, with the bridge and MCP server embedded.
- **`protocol/`**: bridge↔MCP protocol (JSON-RPC 2.0).
- **`scenario-model/`**: scenario format v1 (YAML → validated JSON, errors with line numbers) and the approval manifest.
- **`example-mod/`**: pilot mod with a reference machine ([Crusher](docs/features/crusher.md)) and bugs you can plant.
- **`vault/`**: engineering docs (Obsidian, in Portuguese): vision, requirements, architecture, ADRs, backlog.

## From exploration to regression
1. **Spec:** `docs/features/<feature>.md` with numbered rules (R1, R2…).
2. **Scenarios:** `src/tickproof/scenarios/**/*.yaml`. The agent validates them (`scenario_validate`) and runs them live
   (`scenario_run`) until they pass. Drafts live in `_drafts/`. The full format is in `scenario_schema` and
   [docs/schema/scenario-v1.schema.json](docs/schema/scenario-v1.schema.json).
3. **Approval (by a human):** `./gradlew tickproofApprove --scenario <id>` records the scenario's hash in
   `src/tickproof/manifest.json`. `--list` shows the state. The agent has no approval tool, by design.
4. **Regression without AI:** `./gradlew tickproofTest` runs the approved scenarios on a headless GameTest server and
   writes `build/tickproof/gametest/junit.xml` and `report.html` (failed step, expected vs. actual, logs, arena state,
   what changed since the last action). It fails if any scenario fails **or** if an approved scenario was edited.
   - `-Ptickproof.includeUnapproved=true` includes unapproved scenarios.
   - `-Ptickproof.tests=mymod:crusher/*` filters by id; `-Ptickproof.tags=gui,!slow` filters by tag.
   - `-Ptickproof.repeat=20` repeats each scenario and reports flaky ones.
   - Each run is recorded in `build/tickproof/runs/<run-id>/`; `-Ptickproof.replay=<run-id>` re-runs it with the same
     scenarios and parameters.

## MCP tools
| Group | Tools |
|---|---|
| Instances | `instance_start` (client/server, `systemProperties`, `resetWorld`), `instance_status`, `instance_stop`, `instance_restart`, `instance_logs` |
| World | `world_get_blocks`, `world_set_blocks`, `world_get_entities` |
| Inspection | `inspect` (blockstate, item/energy/fluid capabilities, NBT, and fields from the mod's inspector), `inspector_action` (actions the mod registers; see [docs/inspetores.md](docs/inspetores.md), in Portuguese) |
| Capabilities | `inventory_insert`, `inventory_extract`, `energy_insert`, `energy_extract` |
| Player | `player_use`, `player_break` (FakePlayer, with an item or tool in hand) |
| Persistence | `block_reload` (recreates the block entity from its saved NBT; `reload` step in scenarios) |
| GUI | `gui_open`, `gui_state`, `gui_click`, `gui_button`, `gui_close` (slots, cursor, data slots; `as: player` opens the real screen on the client and checks sync) |
| Time | `time_control` (freeze/unfreeze/step/sprint/rate/query), `wait_ticks` (exact and fast), `wait_until` (typed conditions) |
| Verification | `check_conditions` (expected vs. actual), `events_poll` (logs/exceptions), `snapshot_region`, `snapshot_diff` |
| Client | `world_open`, `client_state`, `screenshot` (inline image) |
| Scenarios | `scenario_validate`, `scenario_run`, `scenario_list` (with approval state) |
| Recording | `recording_start`, `recording_stop`, `recording_to_draft` (recorded exploration → scenario draft), `arena_capture` (setup → steps or .nbt) |
| Specs | `spec_coverage` (rules without a scenario), `guide`, `scenario_schema`; resources `tickproof://specs`, `tickproof://scenarios`, `tickproof://scenario-schema`, `tickproof://guide` |
| Other | `command_run` (test worlds only), `batch_execute` |

## Security
The bridge only activates in development, accepts only loopback connections with a token, and the test server uses an
ephemeral flat world in `run/tickproof/`. Tickproof never edits your mod's source code and has no tool to run arbitrary
code. Details in `vault/08 - Segurança/` (in Portuguese).

## Working on Tickproof itself
```bash
./gradlew build                     # everything
./gradlew :mcp-server:fatJar        # mcp-server/build/libs/tickproof-mcp.jar
./gradlew :example-mod:tickproofTest -Ptickproof.includeUnapproved=true
```
The repository's [`.mcp.json`](.mcp.json) already points the `tickproof` server at the example mod. See
[CONTRIBUTING.md](CONTRIBUTING.md) and [AGENTS.md](AGENTS.md).

## License
[MIT](LICENSE)
