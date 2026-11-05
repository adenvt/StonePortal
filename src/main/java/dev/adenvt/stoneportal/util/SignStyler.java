package dev.adenvt.stoneportal.util;

import dev.adenvt.stoneportal.config.PluginConfig;
import org.bukkit.ChatColor;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.event.block.SignChangeEvent;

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
        String colored = colored();
        if (colored.equals(sign.getSide(Side.FRONT).getLine(0))) {
            return;
        }
        sign.getSide(Side.FRONT).setLine(0, colored);
        sign.update(true, false);
    }

    public void markValid(SignChangeEvent event) {
        String colored = colored();
        if (colored.equals(event.getLine(0))) {
            return;
        }
        event.setLine(0, colored);
    }

    private String colored() {
        return ChatColor.translateAlternateColorCodes('&', config.signValidColor() + config.signKeyword());
    }
}
