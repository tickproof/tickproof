# Using Tickproof in your mod

[Português](instalacao.md)

Requirements: a NeoForge **26.1.x** mod (Tickproof is tested with MC 26.1.2 / NeoForge 26.1.2.130), ModDevGradle 2.x,
and JDK 25 for the mod's Gradle build.

## 1. Make the plugin available
Once the plugin is on the Gradle Plugin Portal, skip this step. Until then, install it into your local Maven repository
from a clone of the Tickproof repository:
```
./gradlew tickproofInstallLocal
```
This publishes the `io.github.tickproof` plugin with the **bridge and the MCP server embedded**: one artifact, always at
matching versions.

## 2. Apply the plugin to your mod
`settings.gradle` (only needed while you use the local install):
```groovy
pluginManagement {
    repositories {
        mavenLocal { content { includeGroup 'io.github.tickproof' } }
        gradlePluginPortal()
    }
}
```
`build.gradle`:
```groovy
plugins {
    id 'net.neoforged.moddev' version '2.0.150'
    id 'io.github.tickproof' version '<version>'
}
```
The plugin creates the `tickproofServer`, `tickproofClient` and `tickproofGameTest` runs (game directory
`run/tickproof/`) and injects the bridge **only** into them. The bridge never ends up in your mod's published jar.

The plugin also checks compatibility. If your NeoForge version is older than the bridge needs, or your mod's
`minecraft_version_range` does not accept the Minecraft version in use (e.g. `[26.1]` with NeoForge 26.1.2), it warns
during configuration and explains the fix when you launch a Tickproof run.

## 3. Prepare the project for your agent
```
./gradlew tickproofInit
```
It creates what is missing and never overwrites existing files (`--force` does):
- `.mcp.json` with the `tickproof` server, merged with any other servers. In multi-project builds it adds `--module`.
- `.claude/skills/tickproof-validate-feature/SKILL.md` for Claude Code.
- A Tickproof section in `AGENTS.md` for other agents, between `<!-- tickproof:begin -->` and `<!-- tickproof:end -->`.
- `docs/features/_TEMPLATE.md`, a spec template. Files named `_*.md` are skipped by spec coverage.
- `src/tickproof/scenarios/_drafts/`.

`.mcp.json` uses absolute paths on your machine: the Java from your mod's toolchain (so `java` on PATH does not matter)
and the MCP server extracted from the plugin into `~/.tickproof/<version>/`. Each developer runs `tickproofInit` once, so
you may want to keep `.mcp.json` out of version control. To use another MCP server jar, pass
`-Ptickproof.mcpJar=<path>`. After upgrading the plugin, run `./gradlew tickproofInit --force` to point at the new
version.

> The generated skill and `AGENTS.md` section are currently written in Portuguese. Agents follow them fine, and you can
> edit them freely.

## 4. Check that it works
- Open your agent in the mod folder and approve the `tickproof` MCP server.
- `instance_start {type: "server"}` should answer with `mods` listing `tickproof_bridge` and your mod.
- Regression without AI: `./gradlew tickproofTest` (report in `build/tickproof/gametest/report.html`).

## Optional: inspectors
To let the agent read your mod's state by name (`status`, `progress`, …) instead of raw NBT, register an inspector
through IMC. Your mod needs no dependency on Tickproof. See [inspetores.md](inspetores.md) (in Portuguese).
