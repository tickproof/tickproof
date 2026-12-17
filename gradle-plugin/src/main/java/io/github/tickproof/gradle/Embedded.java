package io.github.tickproof.gradle;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

/**
 * Metadados e artefatos embutidos no plugin de distribuição (plugin-dist): versão, compatibilidade declarada pela ponte
 * e os jars da ponte e do servidor MCP, extraídos para {@code ~/.tickproof/<versão>/} na primeira vez.
 */
final class Embedded {
    private static Properties props;

    private Embedded() {}

    static synchronized Properties props() {
        if (props == null) {
            props = new Properties();
            try (InputStream in = Embedded.class.getResourceAsStream("/tickproof-plugin.properties")) {
                if (in != null) props.load(in);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return props;
    }

    static String version() {
        return props().getProperty("version", "0.1.0-SNAPSHOT");
    }

    static boolean has(String name) {
        return Embedded.class.getResource("/tickproof-embed/" + name) != null;
    }

    /** Extrai o artefato embutido (se ainda não extraído, ou se for SNAPSHOT e mudou de tamanho); null se não embutido. */
    static File extract(String name) {
        if (!has(name)) return null;
        File dir = new File(System.getProperty("user.home"), ".tickproof/" + version());
        File target = new File(dir, name);
        try (InputStream in = Embedded.class.getResourceAsStream("/tickproof-embed/" + name)) {
            byte[] bytes = in.readAllBytes();
            if (target.isFile() && target.length() == bytes.length && !version().endsWith("SNAPSHOT")) return target;
            if (target.isFile() && java.util.Arrays.equals(Files.readAllBytes(target.toPath()), bytes)) return target;
            Files.createDirectories(dir.toPath());
            File tmp = new File(dir, name + ".tmp");
            Files.write(tmp.toPath(), bytes);
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            return target;
        } catch (IOException e) {
            throw new UncheckedIOException("Tickproof: não foi possível extrair " + name + " para " + dir, e);
        }
    }
}
