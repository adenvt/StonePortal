package dev.adenvt.stoneportal.portal;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Parses the two significant sign lines:
 *
 * <pre>
 * [Portal]
 * NamePortal
 * </pre>
 */
public final class PortalSignParser {

    private static final Pattern COLOR_CODE = Pattern.compile("\u00a7[0-9a-fk-orx]", Pattern.CASE_INSENSITIVE);

    public record Parsed(String key, String displayName) {
    }

    private PortalSignParser() {
    }

    public static Optional<Parsed> parse(String line0, String line1, String keyword, int maxNameLength) {
        if (line0 == null || line1 == null) {
            return Optional.empty();
        }
        if (!strip(line0).trim().equalsIgnoreCase(keyword.trim())) {
            return Optional.empty();
        }
        String name = strip(line1).trim();
        if (name.isEmpty() || name.length() > maxNameLength) {
            return Optional.empty();
        }
        return Optional.of(new Parsed(name.toLowerCase(Locale.ROOT), name));
    }

    public static String strip(String text) {
        return COLOR_CODE.matcher(text).replaceAll("");
    }
}
