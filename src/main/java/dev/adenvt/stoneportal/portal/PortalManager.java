package dev.adenvt.stoneportal.portal;

import dev.adenvt.stoneportal.config.PluginConfig;
import dev.adenvt.stoneportal.util.Messages;
import dev.adenvt.stoneportal.util.SignStyler;
import dev.adenvt.stoneportal.util.Text;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.Plugin;

/**
 * Owns the portal lifecycle: sign validation, registration, activation, invalidation and
 * the periodic revalidation pass.
 */
public final class PortalManager {

    private static final int PENDING_SCAN_RADIUS = 16;
    private static final int PENDING_SWEEP_EVERY = 5;

    private final Plugin plugin;
    private final PortalRegistry registry;
    private final PortalActivator activator;
    private final Messages messages;
    private final SignStyler styler;

    private PluginConfig config;
    private PortalShapeFinder finder;
    private final Set<WorldBlockKey> markedSigns = new HashSet<>();
    private int pendingSweep;

    public PortalManager(
            Plugin plugin,
            PortalRegistry registry,
            PortalActivator activator,
            Messages messages,
            SignStyler styler,
            PluginConfig config) {
        this.plugin = plugin;
        this.registry = registry;
        this.activator = activator;
        this.messages = messages;
        this.styler = styler;
        applyConfig(config);
    }

    public void applyConfig(PluginConfig config) {
        this.config = config;
        this.finder = new PortalShapeFinder(
                config.frameMaterials(), config.minWidth(), config.maxWidth(), config.minHeight(), config.maxHeight());
        this.styler.applyConfig(config);
        this.markedSigns.clear();
    }

    /**
     * Handles text that a player just wrote or a sign that was placed with text on it.
     */
    public void tryRegister(CommandSender feedback, Block sign, String line0, String line1) {
        Optional<PortalSignParser.Parsed> parsedResult =
                PortalSignParser.parse(line0, line1, config.signKeyword(), config.nameMaxLength());
        if (parsedResult.isEmpty()) {
            return;
        }
        PortalSignParser.Parsed parsed = parsedResult.get();
        WorldBlockKey signKey = WorldBlockKey.of(sign);

        Portal existing = registry.bySign(sign);
        if (existing != null) {
            if (existing.key().equals(parsed.key())) {
                return;
            }
            // the player renamed the sign: drop the old portal and register the new name
            deactivate(existing, null);
        }

        Optional<PortalShapeFinder.Located> located = findFrame(sign);
        if (located.isEmpty()) {
            registry.addPending(signKey);
            messages.send(feedback, "frame-not-found");
            return;
        }
        PortalShapeFinder.Located found = located.get();
        UUID worldId = sign.getWorld().getUID();

        Portal owner = frameOwner(worldId, found.shape());
        if (owner != null) {
            registry.removePending(signKey);
            messages.send(feedback, "already-named", "name", owner.displayName());
            return;
        }
        if (registry.isFull(parsed.key())) {
            registry.removePending(signKey);
            messages.send(feedback, "name-full", "name", parsed.displayName());
            return;
        }

        Portal portal = new Portal(
                UUID.randomUUID(),
                worldId,
                sign.getWorld().getName(),
                parsed.key(),
                parsed.displayName(),
                found.shape(),
                BlockPos.of(sign),
                found.anchor(),
                System.currentTimeMillis());
        if (!registry.add(portal)) {
            return;
        }
        registry.removePending(signKey);
        markSign(sign);
        plugin.getLogger()
                .info("Registered stone portal '" + portal.key() + "' at "
                        + portal.shape().min() + " in " + portal.worldName());

        Optional<Portal> partner = registry.partnerOf(portal);
        if (partner.isPresent()) {
            activator.light(partner.get(), true);
            activator.light(portal, true);
            messages.send(feedback, "activated", "name", portal.displayName());
        } else {
            messages.send(feedback, "waiting-for-partner", "name", portal.displayName());
        }
    }

    /**
     * Reads the sign state itself, for retries after the frame was completed.
     */
    public void tryRegister(CommandSender feedback, Block sign) {
        Optional<String[]> lines = frontLines(sign);
        if (lines.isEmpty()) {
            return;
        }
        tryRegister(feedback, sign, lines.get()[0], lines.get()[1]);
    }

    public void retryPendingNear(Block placed) {
        if (registry.pendingSigns().isEmpty()) {
            return;
        }
        World world = placed.getWorld();
        WorldBlockKey placedKey = WorldBlockKey.of(placed);
        for (WorldBlockKey key : List.copyOf(registry.pendingSigns())) {
            if (!key.worldId().equals(world.getUID())) {
                continue;
            }
            if (Math.abs(key.x() - placedKey.x()) > PENDING_SCAN_RADIUS
                    || Math.abs(key.y() - placedKey.y()) > PENDING_SCAN_RADIUS
                    || Math.abs(key.z() - placedKey.z()) > PENDING_SCAN_RADIUS) {
                continue;
            }
            retryPending(key, world);
        }
    }

    public void handleSignBroken(CommandSender feedback, Block sign) {
        Portal portal = registry.bySign(sign);
        if (portal != null) {
            deactivate(portal, feedback);
        }
    }

    public void handleRingBroken(Block ring) {
        Portal portal = registry.ringAt(ring);
        if (portal != null) {
            deactivate(portal, null);
        }
    }

    public void revalidateAll() {
        for (Portal portal : List.copyOf(registry.all())) {
            World world = portal.world();
            if (world == null) {
                continue;
            }
            PortalShape shape = portal.shape();
            if (!world.isChunkLoaded(shape.min().x() >> 4, shape.min().z() >> 4)) {
                continue;
            }
            if (!signMatches(portal, world) || !finder.stillValid(new BukkitBlockView(world), shape)) {
                plugin.getLogger().info("Portal '" + portal.key() + "' is no longer valid, deactivating.");
                deactivate(portal, null);
                continue;
            }
            markSign(signBlock(portal, world));
        }

        for (Portal portal : List.copyOf(registry.all())) {
            if (registry.partnerOf(portal).isPresent()) {
                activator.light(portal, false);
            } else {
                activator.extinguish(portal);
            }
        }

        if (++pendingSweep >= PENDING_SWEEP_EVERY) {
            pendingSweep = 0;
            for (WorldBlockKey key : List.copyOf(registry.pendingSigns())) {
                World world = plugin.getServer().getWorld(key.worldId());
                if (world != null && world.isChunkLoaded(key.x() >> 4, key.z() >> 4)) {
                    retryPending(key, world);
                }
            }
        }
    }

    private void retryPending(WorldBlockKey key, World world) {
        Block sign = world.getBlockAt(key.x(), key.y(), key.z());
        if (!Tag.WALL_SIGNS.isTagged(sign.getType())) {
            registry.removePending(key);
            return;
        }
        tryRegister(null, sign);
    }

    private void deactivate(Portal portal, CommandSender feedback) {
        Optional<Portal> partner = registry.partnerOf(portal);
        activator.extinguish(portal);
        registry.remove(portal);
        partner.ifPresent(other -> activator.extinguish(other));
        messages.send(feedback, "deactivated", "name", portal.displayName());
    }

    /**
     * Detects a frame whose ring includes {@code pos} or one of its six neighbours. Used by the
     * wand to clear frames that are not registered yet, i.e. a sign that carries no valid name.
     */
    public Optional<PortalShape> detectFrame(World world, BlockPos pos) {
        BukkitBlockView view = new BukkitBlockView(world);
        BlockPos[] candidates = {
            pos,
            pos.add(1, 0, 0),
            pos.add(-1, 0, 0),
            pos.add(0, 1, 0),
            pos.add(0, -1, 0),
            pos.add(0, 0, 1),
            pos.add(0, 0, -1)
        };
        for (BlockPos anchor : candidates) {
            Optional<PortalShapeFinder.Located> located = finder.find(view, anchor);
            if (located.isPresent()) {
                return Optional.of(located.get().shape());
            }
        }
        return Optional.empty();
    }

    private Optional<PortalShapeFinder.Located> findFrame(Block sign) {
        World world = sign.getWorld();
        BlockPos signPos = BlockPos.of(sign);
        BukkitBlockView view = new BukkitBlockView(world);
        for (int[] offset : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            BlockPos anchor = signPos.add(offset[0], 0, offset[1]);
            Optional<PortalShapeFinder.Located> located = finder.find(view, anchor);
            if (located.isPresent()) {
                return located;
            }
        }
        return Optional.empty();
    }

    private Portal frameOwner(UUID worldId, PortalShape shape) {
        for (BlockPos pos : shape.ring()) {
            Portal portal = registry.ringAt(worldId, pos);
            if (portal != null) {
                return portal;
            }
        }
        for (BlockPos pos : shape.interior()) {
            Portal portal = registry.interiorAt(worldId, pos);
            if (portal != null) {
                return portal;
            }
        }
        return null;
    }

    private boolean signMatches(Portal portal, World world) {
        Block block = signBlock(portal, world);
        if (!Tag.WALL_SIGNS.isTagged(block.getType())) {
            return false;
        }
        Optional<String[]> lines = frontLines(block);
        if (lines.isEmpty()) {
            return false;
        }
        Optional<PortalSignParser.Parsed> parsed =
                PortalSignParser.parse(lines.get()[0], lines.get()[1], config.signKeyword(), config.nameMaxLength());
        return parsed.isPresent() && parsed.get().key().equals(portal.key());
    }

    private void markSign(Block sign) {
        if (markedSigns.add(WorldBlockKey.of(sign))) {
            styler.markValid(sign);
        }
    }

    private static Block signBlock(Portal portal, World world) {
        BlockPos pos = portal.signPos();
        return world.getBlockAt(pos.x(), pos.y(), pos.z());
    }

    private static Optional<String[]> frontLines(Block block) {
        if (!(block.getState() instanceof Sign sign)) {
            return Optional.empty();
        }
        SignSide side = sign.getSide(Side.FRONT);
        return Optional.of(new String[] {Text.plain(side.line(0)), Text.plain(side.line(1))});
    }
}
