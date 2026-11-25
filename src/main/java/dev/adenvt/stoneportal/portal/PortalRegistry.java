package dev.adenvt.stoneportal.portal;

import dev.adenvt.stoneportal.StonePortalPlugin;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Axis;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginManager;

public final class PortalRegistry {

    /**
     * A name always belongs to exactly one pair of portals.
     */
    public static final int MAX_PER_NAME = 2;

    private static final String FILE_NAME = "portals.yml";

    private final StonePortalPlugin plugin;
    private final Map<UUID, Portal> byId = new LinkedHashMap<>();
    private final Map<String, List<Portal>> byKey = new HashMap<>();
    private final Map<WorldBlockKey, Portal> bySign = new HashMap<>();
    private final Map<WorldBlockKey, Portal> byInterior = new HashMap<>();
    private final Map<WorldBlockKey, Portal> byRing = new HashMap<>();
    private final Set<WorldBlockKey> pendingSigns = new LinkedHashSet<>();

    public PortalRegistry(StonePortalPlugin plugin) {
        this.plugin = plugin;
    }

    public Collection<Portal> all() {
        return byId.values();
    }

    public Portal byId(UUID id) {
        return byId.get(id);
    }

    public Portal bySign(Block block) {
        return bySign.get(WorldBlockKey.of(block));
    }

    public Portal interiorAt(Block block) {
        return interiorAt(block.getWorld().getUID(), BlockPos.of(block));
    }

    public Portal interiorAt(UUID worldId, BlockPos pos) {
        return byInterior.get(WorldBlockKey.of(worldId, pos));
    }

    public Portal ringAt(Block block) {
        return ringAt(block.getWorld().getUID(), BlockPos.of(block));
    }

    public Portal ringAt(UUID worldId, BlockPos pos) {
        return byRing.get(WorldBlockKey.of(worldId, pos));
    }

    public List<Portal> group(String key) {
        return byKey.getOrDefault(key, List.of());
    }

    public Optional<Portal> partnerOf(Portal portal) {
        List<Portal> group = group(portal.key());
        if (group.size() != MAX_PER_NAME) {
            return Optional.empty();
        }
        Portal partner = group.get(0).equals(portal) ? group.get(1) : group.get(0);
        return Optional.of(partner);
    }

    public boolean isFull(String key) {
        return group(key).size() >= MAX_PER_NAME;
    }

    public boolean add(Portal portal) {
        if (byId.containsKey(portal.id()) || isFull(portal.key())) {
            return false;
        }
        if (bySign.containsKey(WorldBlockKey.of(portal.worldId(), portal.signPos()))) {
            return false;
        }
        byId.put(portal.id(), portal);
        byKey.computeIfAbsent(portal.key(), key -> new ArrayList<>(MAX_PER_NAME))
                .add(portal);
        index(portal);
        ensureGatePermission(portal.key());
        save();
        return true;
    }

    public void remove(Portal portal) {
        if (byId.remove(portal.id()) == null) {
            return;
        }
        List<Portal> group = byKey.get(portal.key());
        if (group != null) {
            group.remove(portal);
            if (group.isEmpty()) {
                byKey.remove(portal.key());
            }
        }
        unindex(portal);
        save();
    }

    public void updateShape(Portal portal, PortalShape shape) {
        unindex(portal);
        portal.shape(shape);
        index(portal);
        save();
    }

    public Set<WorldBlockKey> pendingSigns() {
        return pendingSigns;
    }

    public void addPending(WorldBlockKey key) {
        if (pendingSigns.add(key)) {
            save();
        }
    }

    public void removePending(WorldBlockKey key) {
        if (pendingSigns.remove(key)) {
            save();
        }
    }

    private void index(Portal portal) {
        bySign.put(WorldBlockKey.of(portal.worldId(), portal.signPos()), portal);
        for (BlockPos pos : portal.shape().interior()) {
            byInterior.put(WorldBlockKey.of(portal.worldId(), pos), portal);
        }
        for (BlockPos pos : portal.shape().ring()) {
            byRing.put(WorldBlockKey.of(portal.worldId(), pos), portal);
        }
    }

    private void unindex(Portal portal) {
        bySign.remove(WorldBlockKey.of(portal.worldId(), portal.signPos()), portal);
        for (BlockPos pos : portal.shape().interior()) {
            byInterior.remove(WorldBlockKey.of(portal.worldId(), pos), portal);
        }
        for (BlockPos pos : portal.shape().ring()) {
            byRing.remove(WorldBlockKey.of(portal.worldId(), pos), portal);
        }
    }

    private void ensureGatePermission(String key) {
        String node = "stoneportal.portal." + key;
        PluginManager manager = Bukkit.getPluginManager();
        if (manager.getPermission(node) != null) {
            return;
        }
        try {
            manager.addPermission(new Permission(node, "Use the '" + key + "' stone portal", PermissionDefault.TRUE));
        } catch (IllegalArgumentException ignored) {
            // registered concurrently, nothing to do
        }
    }

    public void load() {
        byId.clear();
        byKey.clear();
        bySign.clear();
        byInterior.clear();
        byRing.clear();
        pendingSigns.clear();

        File file = new File(plugin.getDataFolder(), FILE_NAME);
        if (!file.exists()) {
            return;
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);

        for (Map<?, ?> entry : config.getMapList("portals")) {
            Portal portal = readPortal(entry);
            if (portal == null) {
                continue;
            }
            if (isFull(portal.key())) {
                plugin.getLogger()
                        .warning("Ignoring portal " + portal + ": name '" + portal.key() + "' already has "
                                + MAX_PER_NAME + " portals.");
                continue;
            }
            byId.put(portal.id(), portal);
            byKey.computeIfAbsent(portal.key(), key -> new ArrayList<>(MAX_PER_NAME))
                    .add(portal);
            index(portal);
            ensureGatePermission(portal.key());
        }

        for (Map<?, ?> entry : config.getMapList("pending-signs")) {
            UUID worldId = worldId(entry);
            if (worldId != null) {
                pendingSigns.add(new WorldBlockKey(
                        worldId, intValue(entry, "x", 0), intValue(entry, "y", 0), intValue(entry, "z", 0)));
            }
        }
    }

    public void save() {
        File file = new File(plugin.getDataFolder(), FILE_NAME);
        File directory = file.getParentFile();
        if (directory != null && !directory.exists() && !directory.mkdirs()) {
            plugin.getLogger().warning("Could not create the StonePortal data folder.");
            return;
        }

        YamlConfiguration config = new YamlConfiguration();
        List<Map<String, Object>> portals = new ArrayList<>();
        for (Portal portal : byId.values()) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("id", portal.id().toString());
            entry.put("key", portal.key());
            entry.put("display-name", portal.displayName());
            entry.put("world", portal.worldName());
            entry.put("world-uuid", portal.worldId().toString());
            entry.put("normal", portal.shape().normal().name());
            entry.put("min", position(portal.shape().min()));
            entry.put("max", position(portal.shape().max()));
            entry.put("sign", position(portal.signPos()));
            entry.put("anchor", position(portal.anchorPos()));
            entry.put("created-at", portal.createdAt());
            portals.add(entry);
        }
        config.set("portals", portals);

        List<Map<String, Object>> pending = new ArrayList<>();
        for (WorldBlockKey key : pendingSigns) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("world-uuid", key.worldId().toString());
            entry.put("x", key.x());
            entry.put("y", key.y());
            entry.put("z", key.z());
            pending.add(entry);
        }
        config.set("pending-signs", pending);

        try {
            File temp = new File(file.getParentFile(), FILE_NAME + ".tmp");
            config.save(temp);
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save portals.yml: " + exception.getMessage());
        }
    }

    private Portal readPortal(Map<?, ?> entry) {
        try {
            UUID id = UUID.fromString(String.valueOf(entry.get("id")));
            UUID worldId = worldId(entry);
            if (worldId == null) {
                return null;
            }
            String key = String.valueOf(entry.get("key"));
            String displayName = stringValue(entry, "display-name", key);
            String worldName = stringValue(entry, "world", "world");
            Axis normal = Axis.valueOf(stringValue(entry, "normal", "Z"));
            BlockPos min = position(entry.get("min"));
            BlockPos max = position(entry.get("max"));
            BlockPos sign = position(entry.get("sign"));
            BlockPos anchor = position(entry.get("anchor"));
            int width = normal == Axis.X ? max.z() - min.z() + 1 : max.x() - min.x() + 1;
            int height = max.y() - min.y() + 1;
            PortalShape shape = new PortalShape(min, max, normal, width, height);
            return new Portal(
                    id, worldId, worldName, key, displayName, shape, sign, anchor, longValue(entry, "created-at", 0L));
        } catch (RuntimeException exception) {
            plugin.getLogger().warning("Skipping unreadable portal entry: " + exception.getMessage());
            return null;
        }
    }

    private static UUID worldId(Map<?, ?> entry) {
        Object value = entry.get("world-uuid");
        if (value != null) {
            try {
                return UUID.fromString(String.valueOf(value));
            } catch (IllegalArgumentException ignored) {
                // fall through to the world name
            }
        }
        Object name = entry.get("world");
        if (name != null) {
            World world = Bukkit.getWorld(String.valueOf(name));
            if (world != null) {
                return world.getUID();
            }
        }
        return null;
    }

    private static Map<String, Object> position(BlockPos pos) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("x", pos.x());
        map.put("y", pos.y());
        map.put("z", pos.z());
        return map;
    }

    private static BlockPos position(Object value) {
        if (value instanceof ConfigurationSection section) {
            return new BlockPos(section.getInt("x"), section.getInt("y"), section.getInt("z"));
        }
        if (value instanceof Map<?, ?> map) {
            return new BlockPos(intValue(map, "x", 0), intValue(map, "y", 0), intValue(map, "z", 0));
        }
        throw new IllegalArgumentException("missing position");
    }

    private static int intValue(Map<?, ?> map, String key, int fallback) {
        Object value = map.get(key);
        return value instanceof Number number ? number.intValue() : fallback;
    }

    private static String stringValue(Map<?, ?> map, String key, String fallback) {
        Object value = map.get(key);
        return value != null ? String.valueOf(value) : fallback;
    }

    private static long longValue(Map<?, ?> map, String key, long fallback) {
        Object value = map.get(key);
        return value instanceof Number number ? number.longValue() : fallback;
    }
}
