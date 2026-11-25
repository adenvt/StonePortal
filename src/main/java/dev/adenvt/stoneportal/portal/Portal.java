package dev.adenvt.stoneportal.portal;

import java.util.Objects;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.World;

public final class Portal {

    private final UUID id;
    private final UUID worldId;
    private final String worldName;
    private final String key;
    private final String displayName;
    private final BlockPos signPos;
    private final BlockPos anchorPos;
    private final long createdAt;
    private PortalShape shape;

    public Portal(
            UUID id,
            UUID worldId,
            String worldName,
            String key,
            String displayName,
            PortalShape shape,
            BlockPos signPos,
            BlockPos anchorPos,
            long createdAt) {
        this.id = Objects.requireNonNull(id);
        this.worldId = Objects.requireNonNull(worldId);
        this.worldName = Objects.requireNonNull(worldName);
        this.key = Objects.requireNonNull(key);
        this.displayName = Objects.requireNonNull(displayName);
        this.shape = Objects.requireNonNull(shape);
        this.signPos = Objects.requireNonNull(signPos);
        this.anchorPos = Objects.requireNonNull(anchorPos);
        this.createdAt = createdAt;
    }

    public UUID id() {
        return id;
    }

    public UUID worldId() {
        return worldId;
    }

    public String worldName() {
        return worldName;
    }

    public String key() {
        return key;
    }

    public String displayName() {
        return displayName;
    }

    public BlockPos signPos() {
        return signPos;
    }

    public BlockPos anchorPos() {
        return anchorPos;
    }

    public long createdAt() {
        return createdAt;
    }

    public PortalShape shape() {
        return shape;
    }

    public void shape(PortalShape shape) {
        this.shape = Objects.requireNonNull(shape);
    }

    /**
     * @return the world, or {@code null} when it is not loaded right now
     */
    public World world() {
        World world = Bukkit.getWorld(worldId);
        return world != null ? world : Bukkit.getWorld(worldName);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Portal portal && id.equals(portal.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return "Portal[" + key + " @" + worldName + " " + shape.min() + "]";
    }
}
