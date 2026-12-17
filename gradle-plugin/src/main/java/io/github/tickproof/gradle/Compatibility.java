package io.github.tickproof.gradle;

import java.util.ArrayList;
import java.util.List;

/**
 * Checagem de compatibilidade feita no Gradle (antes de lançar o jogo): a versão do NeoForge do mod precisa atender ao
 * mínimo da ponte, e a faixa de Minecraft declarada pelo mod precisa aceitar a versão em que a ponte roda.
 */
final class Compatibility {
    private Compatibility() {}

    /** Problemas encontrados (vazio = compatível). Entradas nulas/vazias são ignoradas. */
    static List<String> check(String neoVersion, String neoMin, String mcRangeBridge, String modMcRange) {
        List<String> out = new ArrayList<>();
        if (neoVersion == null || neoVersion.isBlank() || neoMin == null || neoMin.isBlank()) return out;
        String mc = minecraftOf(neoVersion);
        if (mcRangeBridge != null && !mcRangeBridge.isBlank() && !inRange(mc, mcRangeBridge)) {
            out.add("o mod usa NeoForge " + neoVersion + " (Minecraft " + mc + "), mas esta versão do Tickproof suporta Minecraft "
                    + mcRangeBridge + ". Use um NeoForge " + neoMin + " ou mais novo da mesma linha.");
        } else if (compare(neoVersion, neoMin) < 0) {
            out.add("o mod usa NeoForge " + neoVersion + ", mas a ponte do Tickproof exige " + neoMin + " ou mais novo. Atualize "
                    + "neo_version (e minecraft_version) no gradle.properties do mod.");
        }
        if (modMcRange != null && !modMcRange.isBlank() && !inRange(mc, modMcRange)) {
            out.add("o neoforge.mods.toml do mod aceita Minecraft " + modMcRange + ", que não inclui " + mc + " (a versão do NeoForge "
                    + neoVersion + "); o jogo recusaria o mod. Use uma faixa como [" + mcMajorMinor(mc) + "," + nextMinor(mc) + ").");
        }
        return out;
    }

    /** NeoForge 26.1.2.130 → Minecraft 26.1.2; 26.1.0.19-beta → 26.1 (patch 0 é omitido, como nas versões do Minecraft). */
    static String minecraftOf(String neo) {
        String[] p = neo.split("[.-]");
        if (p.length < 3) return neo;
        return p[2].equals("0") ? p[0] + "." + p[1] : p[0] + "." + p[1] + "." + p[2];
    }

    private static String mcMajorMinor(String mc) {
        String[] p = mc.split("\\.");
        return p.length >= 2 ? p[0] + "." + p[1] : mc;
    }

    private static String nextMinor(String mc) {
        String[] p = mc.split("\\.");
        return p.length >= 2 ? p[0] + "." + (Integer.parseInt(p[1]) + 1) : mc;
    }

    /** Faixa no formato Maven: [a,b) (a,b] [a,) [a] ou versão solta (= mínimo). */
    static boolean inRange(String v, String range) {
        String r = range.trim();
        if (!(r.startsWith("[") || r.startsWith("("))) return compare(v, r) >= 0;
        boolean incLo = r.startsWith("[");
        boolean incHi = r.endsWith("]");
        String body = r.substring(1, r.length() - 1);
        if (!body.contains(",")) return compare(v, body.trim()) == 0;
        String lo = body.substring(0, body.indexOf(',')).trim();
        String hi = body.substring(body.indexOf(',') + 1).trim();
        if (!lo.isEmpty()) {
            int c = compare(v, lo);
            if (c < 0 || (c == 0 && !incLo)) return false;
        }
        if (!hi.isEmpty()) {
            int c = compare(v, hi);
            if (c > 0 || (c == 0 && !incHi)) return false;
        }
        return true;
    }

    /** Compara versões numéricas por partes; sufixo (-beta) ordena antes da versão final. 26.1 == 26.1.0. */
    static int compare(String a, String b) {
        String[] sa = a.split("-", 2);
        String[] sb = b.split("-", 2);
        String[] pa = sa[0].split("\\.");
        String[] pb = sb[0].split("\\.");
        for (int i = 0; i < Math.max(pa.length, pb.length); i++) {
            long x = i < pa.length ? num(pa[i]) : 0;
            long y = i < pb.length ? num(pb[i]) : 0;
            if (x != y) return Long.compare(x, y);
        }
        boolean qa = sa.length > 1;
        boolean qb = sb.length > 1;
        return qa == qb ? 0 : qa ? -1 : 1;
    }

    private static long num(String s) {
        try {
            return Long.parseLong(s.replaceAll("\\D.*", ""));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
