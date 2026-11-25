package dev.adenvt.stoneportal.portal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class PortalSignParserTest {

    private static final String KEYWORD = "[Portal]";
    private static final int MAX_NAME = 32;

    @Test
    void parsesPlainSign() {
        Optional<PortalSignParser.Parsed> parsed = PortalSignParser.parse("[Portal]", "Home", KEYWORD, MAX_NAME);

        assertTrue(parsed.isPresent());
        assertEquals("home", parsed.get().key());
        assertEquals("Home", parsed.get().displayName());
    }

    @Test
    void keywordIsCaseInsensitive() {
        assertTrue(PortalSignParser.parse("[portal]", "Home", KEYWORD, MAX_NAME).isPresent());
    }

    @Test
    void trimsSurroundingSpaces() {
        Optional<PortalSignParser.Parsed> parsed =
                PortalSignParser.parse("  [Portal]  ", "  Home  ", KEYWORD, MAX_NAME);

        assertTrue(parsed.isPresent());
        assertEquals("home", parsed.get().key());
        assertEquals("Home", parsed.get().displayName());
    }

    @Test
    void acceptsAlreadyColoredKeyword() {
        Optional<PortalSignParser.Parsed> parsed = PortalSignParser.parse("\u00a79[Portal]", "Home", KEYWORD, MAX_NAME);

        assertTrue(parsed.isPresent());
        assertEquals("home", parsed.get().key());
    }

    @Test
    void rejectsOtherKeyword() {
        assertTrue(PortalSignParser.parse("[Gate]", "Home", KEYWORD, MAX_NAME).isEmpty());
    }

    @Test
    void rejectsMissingName() {
        assertTrue(PortalSignParser.parse("[Portal]", "   ", KEYWORD, MAX_NAME).isEmpty());
    }

    @Test
    void rejectsOverLongName() {
        String name = "x".repeat(MAX_NAME + 1);

        assertTrue(PortalSignParser.parse("[Portal]", name, KEYWORD, MAX_NAME).isEmpty());
    }

    @Test
    void rejectsNullLines() {
        assertTrue(PortalSignParser.parse(null, "Home", KEYWORD, MAX_NAME).isEmpty());
        assertTrue(PortalSignParser.parse("[Portal]", null, KEYWORD, MAX_NAME).isEmpty());
    }
}
