package me.matistan05.minecraftmanhunt.config;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RuleTypeTest {
    @Test
    void detectsType() {
        assertEquals(RuleEditor.Type.BOOLEAN, RuleEditor.Type.of(true));
        assertEquals(RuleEditor.Type.INTEGER, RuleEditor.Type.of(3));
        assertEquals(RuleEditor.Type.UNSUPPORTED, RuleEditor.Type.of(List.of()));
        assertEquals(RuleEditor.Type.UNSUPPORTED, RuleEditor.Type.of(null));
    }

    @Test
    void parsesOnlyMatchingValues() {
        assertEquals(true, RuleEditor.Type.BOOLEAN.parse("TRUE"));
        assertEquals(-5, RuleEditor.Type.INTEGER.parse("-5"));
        assertThrows(IllegalArgumentException.class, () -> RuleEditor.Type.BOOLEAN.parse("yes"));
        assertThrows(IllegalArgumentException.class, () -> RuleEditor.Type.INTEGER.parse("1.5"));
    }
}
