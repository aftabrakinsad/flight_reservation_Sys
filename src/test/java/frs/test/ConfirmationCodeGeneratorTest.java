package frs.test;

import frs.util.ConfirmationCodeGenerator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link ConfirmationCodeGenerator}.
 *
 * The alphabet deliberately leaves out I, O, 0 and 1 so a code read off a
 * screen cannot be mistyped. That is a product decision worth pinning down.
 */
@DisplayName("ConfirmationCodeGenerator - booking reference codes")
class ConfirmationCodeGeneratorTest {

    @Test
    @DisplayName("A code is six characters long")
    void codeIsSixCharacters() {
        for (int i = 0; i < 100; i++) {
            assertEquals(6, ConfirmationCodeGenerator.generate().length(), "every code is 6 characters");
        }
    }

    @Test
    @DisplayName("Codes never contain the confusable characters I, O, 0 or 1")
    void confusableCharactersAreExcluded() {
        for (int i = 0; i < 2000; i++) {
            String code = ConfirmationCodeGenerator.generate();
            assertTrue(code.matches("[ABCDEFGHJKLMNPQRSTUVWXYZ23456789]{6}"),
                    "code outside the safe alphabet: " + code);
        }
    }

    @Test
    @DisplayName("Codes are effectively unique across a large batch")
    void codesDoNotCollideInPractice() {
        Set<String> seen = new HashSet<>();
        int batch = 2000;
        for (int i = 0; i < batch; i++) {
            seen.add(ConfirmationCodeGenerator.generate());
        }
        // 32^6 is just over a billion combinations, so a collision inside 2000
        // draws would mean the generator is not actually random. One is
        // tolerated so this can never fail by bad luck.
        assertTrue(seen.size() >= batch - 1,
                "expected near perfect uniqueness, got " + seen.size() + " distinct out of " + batch);
    }

    @Test
    @DisplayName("The generator uses more than a handful of distinct characters")
    void theWholeAlphabetGetsUsed() {
        Set<Character> used = new HashSet<>();
        for (int i = 0; i < 2000; i++) {
            for (char c : ConfirmationCodeGenerator.generate().toCharArray()) {
                used.add(c);
            }
        }

        // All 32 characters across 12,000 draws is overwhelmingly likely; 30
        // leaves room so this cannot flake.
        assertTrue(used.size() >= 30,
                "expected most of the 32-character alphabet to appear, saw " + used.size());
    }
}