package dev.adenvt.stoneportal.config;

import dev.adenvt.stoneportal.portal.PortalFrameBuilder;
import java.util.EnumSet;
import java.util.Set;
import java.util.logging.Logger;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;

public record PluginConfig(
        Set<Material> frameMaterials,
        int minWidth,
        int maxWidth,
        int minHeight,
        int maxHeight,
        Material blockMaterial,
        boolean allowCrossWorld,
        boolean allowEntities,
        boolean allowCarryLeashed,
        String signKeyword,
        String signValidColor,
        int nameMaxLength,
        int cooldownTicks,
        int enterDelayTicks,
        int revalidateIntervalTicks,
        boolean denyInteriorPlace,
        boolean protectExplosion,
        boolean protectFire,
        boolean protectPistons,
        String accessProvider,
        boolean perGateNode,
        String economyProvider,
        double costPerTravel,
        String currencyLabel,
        boolean wandClearBlocks) {

    private static final int SUPPORTED_MAX_PORTALS_PER_NAME = 2;

    public static PluginConfig load(FileConfiguration config, Logger logger) {
        Set<Material> frameMaterials = EnumSet.noneOf(Material.class);
        for (String name : config.getStringList("portal.frame-materials")) {
            Material material = Material.matchMaterial(name);
            if (material == null || !material.isBlock()) {
                logger.warning("Unknown frame material in config.yml: " + name);
                continue;
            }
            frameMaterials.add(material);
        }
        if (frameMaterials.isEmpty()) {
            logger.warning("No valid frame materials configured, falling back to STONE_BRICKS.");
            frameMaterials.add(Material.STONE_BRICKS);
        }

        Material blockMaterial = Material.matchMaterial(config.getString("portal.block-material", "NETHER_PORTAL"));
        if (blockMaterial == null || !blockMaterial.isBlock()) {
            logger.warning("Invalid portal.block-material, falling back to NETHER_PORTAL.");
            blockMaterial = Material.NETHER_PORTAL;
        }

        if (config.getInt("portal.max-portals-per-name", SUPPORTED_MAX_PORTALS_PER_NAME)
                != SUPPORTED_MAX_PORTALS_PER_NAME) {
            logger.warning(
                    "A name always belongs to exactly two portals, portal.max-portals-per-name is clamped to 2.");
        }

        int minWidth = Math.max(1, config.getInt("portal.min-width", 2));
        int maxWidth = Math.max(minWidth, config.getInt("portal.max-width", 21));
        int minHeight = Math.max(1, config.getInt("portal.min-height", 3));
        int maxHeight = Math.max(minHeight, config.getInt("portal.max-height", 21));

        if (minWidth > PortalFrameBuilder.WIDTH - 2 || minHeight > PortalFrameBuilder.HEIGHT - 2) {
            logger.warning("The wand builds a " + PortalFrameBuilder.WIDTH + "x" + PortalFrameBuilder.HEIGHT
                    + " frame, but portal.min-width/min-height are " + minWidth + "/" + minHeight
                    + ": wand frames will not register until those limits are lowered.");
        }

        return new PluginConfig(
                Set.copyOf(frameMaterials),
                minWidth,
                maxWidth,
                minHeight,
                maxHeight,
                blockMaterial,
                config.getBoolean("portal.allow-cross-world", true),
                config.getBoolean("portal.allow-entities", true),
                config.getBoolean("portal.allow-carry-leashed", true),
                config.getString("sign.keyword", "[Portal]"),
                config.getString("sign.valid-color", "&9"),
                Math.max(1, config.getInt("sign.name-max-length", 32)),
                Math.max(0, config.getInt("travel.cooldown-ticks", 60)),
                Math.max(0, config.getInt("travel.enter-delay-ticks", 80)),
                Math.max(1, config.getInt("revalidate-interval-ticks", 20)),
                config.getBoolean("protection.deny-interior-place", true),
                config.getBoolean("protection.protect-from-explosion", true),
                config.getBoolean("protection.protect-from-fire", true),
                config.getBoolean("protection.protect-from-pistons", true),
                config.getString("access.provider", "permissions"),
                config.getBoolean("access.per-gate-node", true),
                config.getString("economy.provider", "none"),
                Math.max(0.0D, config.getDouble("economy.cost-per-travel", 0.0D)),
                config.getString("economy.currency-label", "coins"),
                config.getBoolean("wand.clear-blocks", true));
    }
}
