# Usando o Tickproof num mod seu (outro repositório)

[English](installation.md)

Requisitos: mod NeoForge **26.1.x** (o Tickproof é testado com MC 26.1.2 / NeoForge 26.1.2.130), ModDevGradle 2.x, JDK 25
para o Gradle do mod e `java` 21+ no PATH para o servidor MCP.

## 1. Disponibilizar o plugin
Enquanto o plugin não está no Gradle Plugin Portal, instale-o no Maven local a partir do repositório do Tickproof:
```
./gradlew tickproofInstallLocal
```
Isso publica o plugin `io.github.tickproof` com a **ponte e o servidor MCP embutidos** (um único artefato, sempre na mesma
versão). Quando o plugin estiver no Portal, este passo e o `mavenLocal` abaixo deixam de ser necessários.

## 2. Aplicar o plugin no projeto do mod
`settings.gradle`:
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
    id 'io.github.tickproof' version '0.1.0-SNAPSHOT'
}
```
O plugin cria as runs `tickproofServer`/`tickproofClient`/`tickproofGameTest` (diretório de jogo em `run/tickproof/`) e injeta a
ponte **só** nelas: ela nunca entra no jar publicado do mod.

O plugin confere a compatibilidade no Gradle: se o NeoForge do mod for mais antigo que o exigido pela ponte, ou se a
faixa de Minecraft do mod (`minecraft_version_range`) não aceitar a versão em uso (ex.: `[26.1]` com NeoForge 26.1.2),
ele avisa na configuração e explica o ajuste ao lançar uma run do Tickproof.

## 3. Preparar o projeto para o agente
```
./gradlew tickproofInit
```
Cria o que falta, sem sobrescrever o que existe (`--force` sobrescreve):
- `.mcp.json` com o servidor `tickproof` (mescla com outros servidores; em multi-módulo, já inclui `--module`);
- `.claude/skills/tickproof-validate-feature/SKILL.md` (Claude Code);
- a seção do Tickproof no `AGENTS.md` (outros agentes), entre `<!-- tickproof:begin -->` e `<!-- tickproof:end -->`;
- `docs/features/_TEMPLATE.md` (modelo de spec; arquivos `_*.md` são ignorados na cobertura) e
  `src/tickproof/scenarios/_drafts/`.

O `.mcp.json` usa caminhos absolutos desta máquina: o Java do toolchain do mod (não depende do `java` no PATH) e o
servidor MCP extraído do plugin para `~/.tickproof/<versão>/`. Cada desenvolvedor roda `tickproofInit` uma vez; considere não
versionar o `.mcp.json`. Outro servidor MCP: `-Ptickproof.mcpJar=<caminho>`. Depois de atualizar o plugin, rode
`./gradlew tickproofInit --force` para apontar para a versão nova.

## 4. Conferir
- Abra o agente na pasta do mod e aprove o servidor MCP `tickproof`.
- `instance_start {type: "server"}` deve responder com `mods` contendo `tickproof_bridge` e o seu mod.
- Regressão sem IA: `./gradlew tickproofTest` (relatório em `build/tickproof/gametest/report.html`).

## Opcional: inspetores
Para o agente ver o estado do mod por nome (`status`, `progress`...) em vez de NBT cru, registre um inspetor por IMC,
sem depender do Tickproof: [inspetores.md](inspetores.md).
