package io.github.tickproof.gradle;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.options.Option;
import org.gradle.work.DisableCachingByDefault;

/**
 * {@code ./gradlew tickproofInit}: prepara o projeto do mod para agentes usarem o Tickproof. Cria o que falta e não
 * sobrescreve o que existe (exceto com {@code --force}):
 * <ul>
 *   <li>{@code .mcp.json} na raiz do build, com o servidor {@code tickproof} (mescla com servidores já configurados). Usa
 *   caminhos absolutos desta máquina (Java do toolchain e o servidor MCP extraído do plugin): cada desenvolvedor roda
 *   tickproofInit; considere não versionar o arquivo;</li>
 *   <li>a skill {@code .claude/skills/tickproof-validate-feature/SKILL.md} (Claude Code);</li>
 *   <li>a seção do Tickproof no {@code AGENTS.md} (outros agentes), entre marcadores;</li>
 *   <li>{@code docs/features/_TEMPLATE.md} e {@code src/tickproof/scenarios/_drafts/}.</li>
 * </ul>
 */
@DisableCachingByDefault(because = "Gera arquivos no projeto do usuário")
public abstract class InitTask extends DefaultTask {
    static final String BEGIN = "<!-- tickproof:begin -->";
    static final String END = "<!-- tickproof:end -->";

    /** Raiz do build Gradle (onde ficam gradlew, .mcp.json, .claude e AGENTS.md). */
    @Internal
    public abstract Property<File> getRootDirectory();

    /** Diretório do projeto do mod (docs/features e src/tickproof ficam aqui). */
    @Internal
    public abstract Property<File> getModuleDirectory();

    /** Caminho Gradle do projeto do mod (":" na raiz). */
    @Input
    public abstract Property<String> getModulePath();

    @Input
    public abstract Property<String> getModId();

    /** Jar do servidor MCP (padrão: o embutido no plugin, extraído para ~/.tickproof/<versão>/). */
    @Input
    public abstract Property<String> getMcpJar();

    /** Executável Java (21+) para o servidor MCP; absoluto sempre que possível. */
    @Input
    public abstract Property<String> getJavaCommand();

    @Input
    @Option(option = "force", description = "Sobrescreve a skill, a seção do AGENTS.md e a entrada tickproof do .mcp.json.")
    public abstract Property<Boolean> getForce();

    @TaskAction
    public void init() throws IOException {
        Path root = getRootDirectory().get().toPath();
        Path module = getModuleDirectory().get().toPath();
        boolean force = getForce().getOrElse(false);
        List<String> done = new ArrayList<>();
        List<String> kept = new ArrayList<>();

        // .mcp.json
        Path mcp = root.resolve(".mcp.json");
        JsonObject cfg = Files.isRegularFile(mcp) ? JsonParser.parseString(Files.readString(mcp, StandardCharsets.UTF_8)).getAsJsonObject()
                : new JsonObject();
        if (!cfg.has("mcpServers") || !cfg.get("mcpServers").isJsonObject()) cfg.add("mcpServers", new JsonObject());
        JsonObject servers = cfg.getAsJsonObject("mcpServers");
        if (servers.has("tickproof") && !force) {
            kept.add(".mcp.json (servidor tickproof já configurado)");
        } else {
            JsonArray args = new JsonArray();
            args.add("-jar");
            args.add(getMcpJar().get().replace('\\', '/'));
            args.add("--project-dir");
            args.add(".");
            String modulePath = getModulePath().get();
            if (!modulePath.equals(":")) {
                args.add("--module");
                args.add(modulePath);
            }
            JsonObject server = new JsonObject();
            server.addProperty("command", getJavaCommand().get().replace('\\', '/'));
            server.add("args", args);
            servers.add("tickproof", server);
            Files.writeString(mcp, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(cfg) + "\n", StandardCharsets.UTF_8);
            done.add(".mcp.json");
        }

        // Skill do Claude Code
        writeResource("SKILL.md", root.resolve(".claude/skills/tickproof-validate-feature/SKILL.md"), force, done, kept, null);

        // AGENTS.md (seção entre marcadores)
        Path agents = root.resolve("AGENTS.md");
        String section = resource("AGENTS-section.md");
        if (!Files.isRegularFile(agents)) {
            Files.writeString(agents, "# AGENTS.md\n\n" + section, StandardCharsets.UTF_8);
            done.add("AGENTS.md");
        } else {
            String text = Files.readString(agents, StandardCharsets.UTF_8);
            int b = text.indexOf(BEGIN);
            int e = text.indexOf(END);
            if (b >= 0 && e > b) {
                if (force) {
                    Files.writeString(agents, text.substring(0, b) + section.strip() + text.substring(e + END.length()), StandardCharsets.UTF_8);
                    done.add("AGENTS.md (seção do Tickproof atualizada)");
                } else {
                    kept.add("AGENTS.md (seção do Tickproof já existe)");
                }
            } else if (text.contains("Tickproof")) {
                kept.add("AGENTS.md (já menciona o Tickproof; sem marcadores, não alterado)");
            } else {
                Files.writeString(agents, text.stripTrailing() + "\n\n" + section, StandardCharsets.UTF_8);
                done.add("AGENTS.md (seção do Tickproof adicionada)");
            }
        }

        // Spec e rascunhos
        writeResource("_TEMPLATE.md", module.resolve("docs/features/_TEMPLATE.md"), false, done, kept, getModId().get());
        Path drafts = module.resolve(TickproofPlugin.SCENARIO_SOURCE).resolve("_drafts");
        if (!Files.isDirectory(drafts)) {
            Files.createDirectories(drafts);
            Files.writeString(drafts.resolve(".gitkeep"), "", StandardCharsets.UTF_8);
            done.add(root.relativize(drafts).toString().replace('\\', '/') + "/");
        }

        getLogger().lifecycle("Tickproof: criado/atualizado: {}", done.isEmpty() ? "nada" : String.join(", ", done));
        if (!kept.isEmpty()) getLogger().lifecycle("Tickproof: mantido: {}{}", String.join(", ", kept), force ? "" : " (use --force para sobrescrever)");
        if (!new File(getMcpJar().get()).isFile()) {
            getLogger().warn("Tickproof: o servidor MCP não está em {}. No monorepo do Tickproof rode ./gradlew :mcp-server:fatJar "
                    + "(ou passe -Ptickproof.mcpJar=<caminho do tickproof-mcp.jar>).", getMcpJar().get());
        }
        getLogger().lifecycle("Tickproof: abra o agente na pasta {} e aprove o servidor MCP 'tickproof'. Comece escrevendo uma spec em "
                + "docs/features/<feature>.md.", root);
    }

    private void writeResource(String name, Path target, boolean force, List<String> done, List<String> kept, String modId) throws IOException {
        String rel = getRootDirectory().get().toPath().relativize(target).toString().replace('\\', '/');
        String content = resource(name);
        if (modId != null) content = content.replace("${modid}", modId);
        if (Files.isRegularFile(target)) {
            if (Files.readString(target, StandardCharsets.UTF_8).equals(content)) return; // já atualizado
            if (!force) {
                kept.add(rel + " (difere da versão do plugin)");
                return;
            }
        }
        Files.createDirectories(target.getParent());
        Files.writeString(target, content, StandardCharsets.UTF_8);
        done.add(rel);
    }

    private static String resource(String name) throws IOException {
        try (InputStream in = InitTask.class.getResourceAsStream("/tickproof-init/" + name)) {
            if (in == null) throw new GradleException("Recurso do plugin ausente: tickproof-init/" + name);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
