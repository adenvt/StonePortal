package dev.adenvt.stoneportal.util;

import dev.adenvt.stoneportal.config.PluginConfig;
import net.kyori.adventure.text.Component;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.event.block.SignChangeEvent;

import java.util.Objects;

/**
 * Paints the first sign line blue as soon as the text is a valid portal sign. This is
 * purely cosmetic: it does not mean the portal is lit.
 */
public final class SignStyler {

    private PluginConfig config;

    public SignStyler(PluginConfig config) {
        this.config = config;
    }

    public void applyConfig(PluginConfig config) {
        this.config = config;
    }

    public void markValid(Block block) {
        if (!(block.getState() instanceof Sign sign)) {
            return;
        }
        SignSide front = sign.getSide(Side.FRONT);
        Component styled = styled();
        if (matches(front.line(0), styled)) {
            return;
        }
        front.line(0, styled);
        sign.update(true, false);
    }

    public void markValid(SignChangeEvent event) {
        event.line(0, styled());
    }

    private Component styled() {
        return Text.keyword(config.signKeyword(), config.signValidColor());
    }

    private static boolean matches(Component current, Component desired) {
        return Objects.equals(current.color(), desired.color())
                && Text.plain(current).equals(Text.plain(desired));
    }
}
