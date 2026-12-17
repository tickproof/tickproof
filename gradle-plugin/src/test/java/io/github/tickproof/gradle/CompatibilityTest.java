package io.github.tickproof.gradle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class CompatibilityTest {
    private static final String MIN = "26.1.2.130";
    private static final String RANGE = "[26.1,26.2)";

    @Test
    void sameVersionIsCompatible() {
        assertTrue(Compatibility.check("26.1.2.130", MIN, RANGE, "[26.1,26.2)").isEmpty());
        assertTrue(Compatibility.check("26.1.2.140", MIN, RANGE, null).isEmpty());
    }

    @Test
    void olderNeoForgeBetaIsRejected() {
        // O template do MDK do MysticRealm: NeoForge 26.1.0.19-beta e faixa [26.1].
        List<String> p = Compatibility.check("26.1.0.19-beta", MIN, RANGE, "[26.1]");
        assertEquals(1, p.size(), p.toString());
        assertTrue(p.get(0).contains("exige 26.1.2.130"), p.get(0));
    }

    @Test
    void exactMinecraftRangeOfTheModIsFlagged() {
        List<String> p = Compatibility.check("26.1.2.130", MIN, RANGE, "[26.1]");
        assertEquals(1, p.size(), p.toString());
        assertTrue(p.get(0).contains("[26.1,26.2)"), p.get(0));
    }

    @Test
    void otherMinecraftLineIsRejected() {
        List<String> p = Compatibility.check("26.3.0.5", MIN, RANGE, null);
        assertEquals(1, p.size(), p.toString());
        assertTrue(p.get(0).contains("Minecraft 26.3"), p.get(0));
    }

    @Test
    void versionHelpers() {
        assertEquals("26.1.2", Compatibility.minecraftOf("26.1.2.130"));
        assertEquals("26.1", Compatibility.minecraftOf("26.1.0.19-beta"));
        assertTrue(Compatibility.compare("26.1.0.19-beta", "26.1.0.19") < 0);
        assertEquals(0, Compatibility.compare("26.1", "26.1.0"));
        assertTrue(Compatibility.inRange("26.1.2", "[26.1,26.2)"));
        assertFalse(Compatibility.inRange("26.2", "[26.1,26.2)"));
        assertFalse(Compatibility.inRange("26.1.2", "[26.1]"));
        assertTrue(Compatibility.inRange("26.1.2", "26.1"));
    }
}
