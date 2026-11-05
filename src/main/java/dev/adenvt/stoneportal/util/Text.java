package dev.adenvt.stoneportal.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

/**
 * Bridges between the component-based sign API and the plain strings the parser works on.
 */
public final class Text {

    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private Text() {
    }

    public static String plain(Component component) {
        return component == null ? "" : PLAIN.serialize(component);
    }

    public static Component keyword(String keyword, String legacyColor) {
        TextColor color = LEGACY.deserialize(legacyColor).color();
        return Component.text(keyword, color == null ? NamedTextColor.BLUE : color);
    }
}
