package fr.insee.rmes.modules.codeslists.legacy.services;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CodeListKindTest {

    @Test
    void partialIsPartial() {
        assertTrue(CodeListKind.PARTIAL.isPartial());
    }

    @Test
    void fullIsNotPartial() {
        assertFalse(CodeListKind.FULL.isPartial());
    }
}
