package io.github.tickproof.gradle;

import net.neoforged.moddevgradle.dsl.ModDevExtension;
import net.neoforged.moddevgradle.dsl.RunModel;
import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.provider.Provider;
import org.gradle.api.tasks.SourceSet;
import org.gradle.api.tasks.SourceSetContainer;

/**
 * Plugin {@code io.github.tickproof}.
 *
 * <p>Cria as runs {@code tickproofClient}, {@code tickproofServer} e {@code tickproofGameTest} (tasks {@code runTickproof*}) e a task
 * {@code tickproofCompileScenarios} (cenários YAML → JSON, ADR-024). Todas as runs têm
 * diretório de jogo isolado em {@code run/tickproof/} (ADR-019) e as propriedades de conexão com o servidor MCP
 * recebidas como propriedades Gradle ({@code -Ptickproof.url=... -Ptickproof.token=...}).
 *
 * <p>A ponte só é adicionada a essas runs: ela nunca entra na configuração de publicação do mod (ameaça T2).
 */
public class TickproofPlugin implements Plugin<Project> {

    static final String EXTRA_PROPERTIES = "tickproof.jvmProps";
    static final String COMPILE_TASK = "tickproofCompileScenarios";
    static final String SCENARIO_SOURCE = "src/tickproof/scenarios";
    static final String STRUCTURE_SOURCE = "src/tickproof/structures";
    static final String SCENARIO_OUTPUT = "tickproof/scenarios";
    static final String COMPILE_REGRESSION_TASK = "tickproofCompileRegression";
    static final String REGRESSION_OUTPUT = "tickproof/regression";
    static final String GAMETEST_REPORT = "tickproof/gametest/junit.xml";
    static final String[] FORWARDED_PROPERTIES = {"tickproof.url", "tickproof.token", "tickproof.instance"};

    @Override
    public void apply(Project project) {
        project.getPluginManager().withPlugin("net.neoforged.moddev", plugin -> configure(project));
    }

    private void configure(Project project) {
        ModDevExtension neoForge = (ModDevExtension) project.getExtensions().getByName("neoForge");

        // No monorepo do Tickproof a ponte é um projeto irmão; fora dele vem do Maven local (ver o fim de configure).
        Project bridge = project.getRootProject().findProject(":bridge");
        if (bridge != null && bridge != project) {
            project.evaluationDependsOn(bridge.getPath());
            SourceSet bridgeMain = bridge.getExtensions().getByType(SourceSetContainer.class).getByName("main");
            neoForge.getMods().maybeCreate("tickproof_bridge").sourceSet(bridgeMain);
        }

        // Cenários YAML → JSON validado. As runs ao vivo carregam todos (exceto _drafts/); a regressão só os aprovados.
        var compileScenarios = registerCompile(project, COMPILE_TASK, SCENARIO_OUTPUT, false,
                "Valida e compila os cenários de src/tickproof/scenarios para as runs ao vivo.");
        var compileRegression = registerCompile(project, COMPILE_REGRESSION_TASK, REGRESSION_OUTPUT, true,
                "Compila só os cenários aprovados (manifesto, ADR-015); falha em 'teste modificado'.");

        project.getTasks().register("tickproofInit", InitTask.class, t -> {
            t.setGroup("tickproof");
            t.setDescription("Prepara o projeto para agentes: .mcp.json, skill do Claude Code, AGENTS.md, modelo de spec e _drafts/.");
            t.getRootDirectory().set(project.getRootDir());
            t.getModuleDirectory().set(project.getProjectDir());
            t.getModulePath().set(project.getPath());
            t.getModId().set(project.provider(() -> modId(project, neoForge)));
            t.getMcpJar().set(project.getProviders().gradleProperty("tickproof.mcpJar").orElse(project.provider(() -> {
                java.io.File embedded = Embedded.extract("tickproof-mcp.jar");
                // Sem jar embutido (plugin incluído no monorepo do Tickproof): o fatJar do mcp-server.
                return (embedded != null ? embedded : new java.io.File(project.getRootDir(), "mcp-server/build/libs/tickproof-mcp.jar"))
                        .getAbsolutePath();
            })));
            t.getJavaCommand().set(project.provider(() -> javaCommand(project)));
            t.getForce().convention(false);
        });

        project.getTasks().register("tickproofApprove", ApproveScenariosTask.class, t -> {
            t.setGroup("tickproof");
            t.setDescription("Ação humana: aprova cenários no manifesto (--scenario <id>, --revoke, --list). ADR-015.");
            t.getProjectDirectory().set(project.getLayout().getProjectDirectory());
            t.getSources().from(scenarioTree(project));
            t.getRevoke().convention(false);
            t.getListOnly().convention(false);
        });

        // Replay (HS-14.5): -Ptickproof.replay=<runId> reexecuta com os cenários e parâmetros registrados naquela execução.
        java.io.File runsDir = project.getLayout().getBuildDirectory().dir(RunRecord.RUNS_DIR).get().getAsFile();
        String replayId = project.getProviders().gradleProperty("tickproof.replay").map(String::trim).getOrNull();
        com.google.gson.JsonObject replay = null;
        if (replayId != null && !replayId.isEmpty()) {
            try {
                replay = RunRecord.load(runsDir, replayId);
            } catch (IllegalArgumentException e) {
                throw new org.gradle.api.GradleException("Tickproof: " + e.getMessage());
            }
        }
        com.google.gson.JsonObject replayParams = replay == null ? new com.google.gson.JsonObject() : replay.getAsJsonObject("parameters");
        java.io.File scenarioDir = replay != null ? RunRecord.scenariosOf(runsDir, replayId)
                : project.getLayout().getBuildDirectory().dir(REGRESSION_OUTPUT).get().getAsFile();
        String tests = project.getProviders().gradleProperty("tickproof.tests").getOrElse(
                replayParams.has("tests") ? replayParams.get("tests").getAsString() : "");
        String repeat = project.getProviders().gradleProperty("tickproof.repeat").getOrElse(
                replayParams.has("repeat") ? replayParams.get("repeat").getAsString() : "");
        java.util.Map<String, String> jvmProps = new java.util.TreeMap<>();
        if (replayParams.has("jvmProps")) replayParams.getAsJsonObject("jvmProps").entrySet().forEach(en -> jvmProps.put(en.getKey(), en.getValue().getAsString()));
        jvmProps.putAll(extraProperties(project));
        boolean replaying = replay != null;

        neoForge.getRuns().create("tickproofGameTest", run -> {
            // Regressão sem IA (ADR-012/013): servidor GameTest que roda os cenários aprovados e sai.
            run.getType().set("gameTestServer");
            configureRun(project, run, "gametest");
            jvmProps.forEach((k, v) -> run.getSystemProperties().put(k, v)); // inclui as registradas, no replay
            run.getSystemProperties().put("tickproof.scenarios", scenarioDir.getAbsolutePath());
            run.getSystemProperties().put("tickproof.reportDir",
                    project.getLayout().getBuildDirectory().dir("tickproof/gametest/scenarios").get().getAsFile().getAbsolutePath());
            run.programArgument("--report");
            run.programArgument(project.getLayout().getBuildDirectory().file(GAMETEST_REPORT).get().getAsFile().getAbsolutePath());
            // Opções nativas do servidor de GameTest: seleção (ex.: tickproof_example:crusher/*) e repetição (flaky, HS-14.4).
            // O servidor de GameTest ignora --repeatCount sem seleção explícita.
            String selector = tests.isBlank() && !repeat.isBlank() ? "*:*" : tests.trim();
            if (!selector.isEmpty()) {
                run.programArgument("--tests");
                run.programArgument(selector);
            }
            if (!repeat.isBlank()) {
                run.programArgument("--repeatCount");
                run.programArgument(String.valueOf(Integer.parseInt(repeat.trim())));
            }
            // No replay os cenários vêm do registro: não recompila (nem barra por "teste modificado" de hoje).
            if (!replaying) run.taskBefore(compileRegression);
        });
        java.io.File reportDir = project.getLayout().getBuildDirectory().file(GAMETEST_REPORT).get().getAsFile().getParentFile();
        java.io.File scenarioReports = new java.io.File(reportDir, "scenarios");
        var htmlReport = project.getTasks().register("tickproofReport", ReportTask.class, t -> {
            t.setGroup("tickproof");
            t.setDescription("Gera o relatório HTML da última regressão (build/tickproof/gametest/report.html).");
            t.getScenarioReports().set(scenarioReports);
            t.getHtml().set(new java.io.File(reportDir, "report.html"));
            t.getRunsDirectory().set(runsDir);
            t.getScenarioDirectory().set(scenarioDir);
            java.util.Map<String, String> params = new java.util.LinkedHashMap<>();
            params.put("tests", tests);
            params.put("repeat", repeat);
            params.put("includeUnapproved", replaying ? "" : project.getProviders().gradleProperty("tickproof.includeUnapproved").getOrElse(""));
            params.put("tags", replaying ? "" : project.getProviders().gradleProperty("tickproof.tags").getOrElse(""));
            params.put("replayOf", replaying ? replayId : "");
            t.getParameters().set(params);
            t.getJvmProps().set(jvmProps);
            java.util.Map<String, String> env = new java.util.LinkedHashMap<>();
            env.put("project", project.getPath());
            for (String key : new String[] {"minecraft_version", "neo_version"}) {
                Object v = project.findProperty(key);
                if (v != null) env.put(key, v.toString());
            }
            String commit = RunRecord.gitCommit(project.getRootDir());
            if (commit != null) env.put("gitCommit", commit);
            t.getEnvironment().set(env);
        });
        project.getTasks().matching(t -> t.getName().equals("runTickproofGameTest")).configureEach(t -> {
            t.doFirst(task -> {
                reportDir.mkdirs(); // o GameTest não cria o diretório do --report
                java.io.File[] old = scenarioReports.listFiles();
                if (old != null) for (java.io.File f : old) f.delete();
            });
            t.finalizedBy(htmlReport);
        });
        project.getTasks().register("tickproofTest", t -> {
            t.setGroup("verification");
            t.setDescription("Regressão: roda os cenários aprovados num servidor GameTest headless (JUnit em build/"
                    + GAMETEST_REPORT + "). -Ptickproof.includeUnapproved=true inclui os não aprovados; -Ptickproof.tests=<seletor> "
                    + "filtra (ex.: meumod:crusher/*); -Ptickproof.tags=gui,!lento filtra por tags; -Ptickproof.repeat=N repete cada teste (instabilidade); -Ptickproof.replay=<run-id> "
                    + "reexecuta uma execução registrada em build/" + RunRecord.RUNS_DIR + ".");
            t.dependsOn("runTickproofGameTest");
        });

        neoForge.getRuns().create("tickproofClient", run -> {
            run.client();
            configureRun(project, run, "client");
            run.taskBefore(compileScenarios);
        });
        neoForge.getRuns().create("tickproofServer", run -> {
            run.server();
            run.programArgument("--nogui");
            configureRun(project, run, "server");
            run.taskBefore(compileScenarios);
        });

        if (bridge != project) {
            // Classes da ponte disponíveis só no classpath das runs (localRuntime não é publicado).
            project.getConfigurations().maybeCreate("localRuntime");
            project.getConfigurations().getByName("runtimeClasspath")
                    .extendsFrom(project.getConfigurations().getByName("localRuntime"));
            if (bridge != null) {
                project.getDependencies().add("localRuntime", bridge);
            } else if (Embedded.has("tickproof-bridge.jar")) {
                // Plugin de distribuição: a ponte vem embutida (mesma versão do plugin e do servidor MCP).
                project.getDependencies().add("localRuntime", project.files(Embedded.extract("tickproof-bridge.jar")));
            } else {
                // Plugin publicado sem a ponte embutida: procura no Maven local.
                project.getRepositories().mavenLocal(repo -> repo.content(c -> c.includeGroup("io.github.tickproof")));
                project.getDependencies().add("localRuntime", "io.github.tickproof:tickproof-bridge:" + Embedded.version());
            }
        }

        // Compatibilidade (NeoForge/Minecraft) checada no Gradle: aviso na configuração, erro ao lançar uma run do Tickproof.
        project.afterEvaluate(p -> {
            var props = Embedded.props();
            Object modRange = p.findProperty("minecraft_version_range");
            String neoVersion;
            try {
                neoVersion = neoForge.getVersion();
            } catch (RuntimeException e) {
                neoVersion = null; // projeto só com NeoForm/vanilla: sem checagem
            }
            java.util.List<String> problems = Compatibility.check(neoVersion, props.getProperty("neoMin"),
                    props.getProperty("mcRange"), modRange == null ? null : modRange.toString());
            if (problems.isEmpty()) return;
            String msg = "Tickproof incompatível com este projeto:\n  - " + String.join("\n  - ", problems);
            p.getLogger().warn(msg);
            p.getTasks().matching(t -> t.getName().startsWith("runTickproof")).configureEach(t ->
                    t.doFirst(task -> { throw new org.gradle.api.GradleException(msg); }));
        });
    }

    private static org.gradle.api.file.ConfigurableFileTree scenarioTree(Project project) {
        return project.fileTree(SCENARIO_SOURCE, tree -> {
            tree.include("**/*.yaml", "**/*.yml");
            tree.exclude("_drafts/**");
        });
    }

    private static org.gradle.api.tasks.TaskProvider<CompileScenariosTask> registerCompile(Project project, String name,
                                                                                           String output, boolean regression,
                                                                                           String description) {
        return project.getTasks().register(name, CompileScenariosTask.class, t -> {
            t.setGroup("tickproof");
            t.setDescription(description);
            t.getSourceDirectory().set(project.getLayout().getProjectDirectory().dir(SCENARIO_SOURCE));
            t.getOutputDirectory().set(project.getLayout().getBuildDirectory().dir(output));
            t.getProjectDirectory().set(project.getLayout().getProjectDirectory());
            t.getSources().from(scenarioTree(project));
            t.getApprovalInputs().from(project.file(io.github.tickproof.scenario.ApprovalManifest.FILE));
            t.getApprovalInputs().from(project.fileTree("src/main/resources/data", tree -> tree.include("*/structure/**/*.nbt")));
            t.getApprovalInputs().from(project.fileTree(STRUCTURE_SOURCE, tree -> tree.include("**/*.nbt")));
            t.getRegression().set(regression);
            t.getIncludeUnapproved().set(project.getProviders().gradleProperty("tickproof.includeUnapproved")
                    .map(Boolean::parseBoolean).orElse(false));
            t.getTags().set(project.getProviders().gradleProperty("tickproof.tags").map(TickproofPlugin::splitTags).orElse(java.util.List.of()));
        });
    }

    /**
     * Java para o servidor MCP (21+): o executável do toolchain do mod (geralmente 25), senão o JDK que roda o Gradle se
     * for 21+, senão "java" do PATH. Caminho absoluto evita depender do PATH (comum quando a IDE gerencia o JDK).
     */
    static String javaCommand(Project project) {
        try {
            var java = project.getExtensions().findByType(org.gradle.api.plugins.JavaPluginExtension.class);
            var toolchains = project.getExtensions().findByType(org.gradle.jvm.toolchain.JavaToolchainService.class);
            if (java != null && toolchains != null && java.getToolchain().getLanguageVersion().isPresent()
                    && java.getToolchain().getLanguageVersion().get().asInt() >= 21) {
                return toolchains.launcherFor(java.getToolchain()).get().getExecutablePath().getAsFile().getAbsolutePath();
            }
        } catch (RuntimeException e) {
            project.getLogger().info("Tickproof: toolchain Java indisponível ({}); tentando o JDK do Gradle.", e.getMessage());
        }
        if (Runtime.version().feature() >= 21) {
            java.io.File exe = new java.io.File(System.getProperty("java.home"), "bin/" + (System.getProperty("os.name").toLowerCase(java.util.Locale.ROOT).contains("win") ? "java.exe" : "java"));
            if (exe.isFile()) return exe.getAbsolutePath();
        }
        return "java";
    }

    /** Id do mod: propriedade mod_id do template do NeoForge, senão o primeiro mod declarado (fora a ponte). */
    static String modId(Project project, ModDevExtension neoForge) {
        Object prop = project.findProperty("mod_id");
        if (prop != null) return prop.toString();
        return neoForge.getMods().getNames().stream().filter(n -> !n.equals("tickproof_bridge")).findFirst().orElse(project.getName());
    }

    static java.util.List<String> splitTags(String raw) {
        return java.util.Arrays.stream(raw.split(",")).map(String::trim).filter(x -> !x.isEmpty()).toList();
    }

    static java.util.Map<String, String> extraProperties(Project project) {
        java.util.Map<String, String> out = new java.util.TreeMap<>();
        String extra = project.getProviders().gradleProperty(EXTRA_PROPERTIES).getOrNull();
        if (extra != null && !extra.isBlank()) {
            String decoded = new String(java.util.Base64.getUrlDecoder().decode(extra.trim()), java.nio.charset.StandardCharsets.UTF_8);
            for (String line : decoded.split("\n")) {
                int eq = line.indexOf('=');
                if (eq > 0) out.put(line.substring(0, eq), line.substring(eq + 1));
            }
        }
        return out;
    }

    private void configureRun(Project project, RunModel run, String side) {
        run.getGameDirectory().set(project.getLayout().getProjectDirectory().dir("run/tickproof/" + side));
        run.disableIdeRun();
        for (String key : FORWARDED_PROPERTIES) {
            Provider<String> value = project.getProviders().gradleProperty(key).orElse("");
            run.getSystemProperties().put(key, value);
        }
        run.getSystemProperties().put("tickproof.side", side);
        run.getSystemProperties().put("tickproof.scenarios",
                project.getLayout().getBuildDirectory().dir(SCENARIO_OUTPUT).get().getAsFile().getAbsolutePath());
        run.getSystemProperties().put("tickproof.structures",
                project.getLayout().getProjectDirectory().dir(STRUCTURE_SOURCE).getAsFile().getAbsolutePath());
        // Registro das test instances (RegisterGameTestsEvent) também nas runs ao vivo: /test funciona no mundo.
        run.getSystemProperties().put("neoforge.enableGameTest", "true");
        // Propriedades extras pedidas pelo agente (ex.: flags de config/bugs do mod), em Base64 URL-safe de linhas k=v.
        extraProperties(project).forEach((k, v) -> run.getSystemProperties().put(k, v));
        // A saída do jogo é lida pelo servidor MCP como UTF-8 (no Windows o padrão seria o code page local).
        run.jvmArgument("-Dstdout.encoding=UTF-8");
        run.jvmArgument("-Dstderr.encoding=UTF-8");
    }
}
