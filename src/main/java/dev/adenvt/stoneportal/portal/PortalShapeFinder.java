package dev.adenvt.stoneportal.portal;

import org.bukkit.Axis;
import org.bukkit.Material;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

/**
 * Detects a rectangular stone brick frame around an anchor block. The algorithm only
 * works inside the plane the sign is attached to, so an open front side never lets the
 * flood fill escape into the rest of the world.
 */
public final class PortalShapeFinder {

    public static final Set<Material> INTERIOR_MATERIALS = Collections.unmodifiableSet(
            EnumSet.of(Material.AIR, Material.CAVE_AIR, Material.VOID_AIR, Material.NETHER_PORTAL));

    private static final int[][] PLANE_YZ = {{0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
    private static final int[][] PLANE_XY = {{0, 1, 0}, {0, -1, 0}, {1, 0, 0}, {-1, 0, 0}};

    private final Set<Material> frameMaterials;
    private final int minWidth;
    private final int maxWidth;
    private final int minHeight;
    private final int maxHeight;

    public PortalShapeFinder(Set<Material> frameMaterials, int minWidth, int maxWidth, int minHeight, int maxHeight) {
        this.frameMaterials = Set.copyOf(frameMaterials);
        this.minWidth = minWidth;
        this.maxWidth = maxWidth;
        this.minHeight = minHeight;
        this.maxHeight = maxHeight;
    }

    public record Located(PortalShape shape, BlockPos anchor) {
    }

    public Optional<Located> find(BlockView view, BlockPos anchor) {
        if (!isFrame(view.getType(anchor))) {
            return Optional.empty();
        }
        for (Axis normal : new Axis[]{Axis.X, Axis.Z}) {
            for (int[] direction : directions(normal)) {
                BlockPos seed = anchor.add(direction[0], direction[1], direction[2]);
                if (!isInterior(view.getType(seed))) {
                    continue;
                }
                Optional<PortalShape> shape = validate(view, anchor, normal, seed);
                if (shape.isPresent()) {
                    return Optional.of(new Located(shape.get(), anchor));
                }
            }
        }
        return Optional.empty();
    }

    /**
     * Cheap check used by the revalidation task: the stored geometry still has a full
     * frame ring and nothing but air or portal blocks inside.
     */
    public boolean stillValid(BlockView view, PortalShape shape) {
        for (BlockPos pos : shape.ring()) {
            if (!isFrame(view.getType(pos))) {
                return false;
            }
        }
        for (BlockPos pos : shape.interior()) {
            if (!isInterior(view.getType(pos))) {
                return false;
            }
        }
        return true;
    }

    private Optional<PortalShape> validate(BlockView view, BlockPos anchor, Axis normal, BlockPos seed) {
        int[][] plane = directions(normal);
        int cap = maxWidth * maxHeight;

        Set<BlockPos> region = new LinkedHashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        region.add(seed);
        queue.add(seed);
        while (!queue.isEmpty()) {
            BlockPos current = queue.poll();
            for (int[] direction : plane) {
                BlockPos next = current.add(direction[0], direction[1], direction[2]);
                if (region.contains(next) || !isInterior(view.getType(next))) {
                    continue;
                }
                region.add(next);
                queue.add(next);
                if (region.size() > cap) {
                    return Optional.empty();
                }
            }
        }

        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (BlockPos pos : region) {
            minX = Math.min(minX, pos.x());
            minY = Math.min(minY, pos.y());
            minZ = Math.min(minZ, pos.z());
            maxX = Math.max(maxX, pos.x());
            maxY = Math.max(maxY, pos.y());
            maxZ = Math.max(maxZ, pos.z());
        }

        boolean singleLayer = normal == Axis.X ? minX == maxX : minZ == maxZ;
        if (!singleLayer) {
            return Optional.empty();
        }

        int width = normal == Axis.X ? maxZ - minZ + 1 : maxX - minX + 1;
        int height = maxY - minY + 1;
        if (width < minWidth || width > maxWidth || height < minHeight || height > maxHeight) {
            return Optional.empty();
        }
        if (region.size() != width * height) {
            return Optional.empty();
        }

        PortalShape shape = new PortalShape(new BlockPos(minX, minY, minZ), new BlockPos(maxX, maxY, maxZ),
                normal, width, height);
        if (!shape.ring().contains(anchor)) {
            return Optional.empty();
        }
        for (BlockPos pos : shape.ring()) {
            if (!isFrame(view.getType(pos))) {
                return Optional.empty();
            }
        }
        for (BlockPos pos : shape.interior()) {
            if (isFrame(view.getType(pos.add(normalOffset(normal, 1))))) {
                return Optional.empty();
            }
            if (isFrame(view.getType(pos.add(normalOffset(normal, -1))))) {
                return Optional.empty();
            }
        }
        return Optional.of(shape);
    }

    private boolean isFrame(Material material) {
        return frameMaterials.contains(material);
    }

    private static boolean isInterior(Material material) {
        return INTERIOR_MATERIALS.contains(material);
    }

    private static int[][] directions(Axis normal) {
        return normal == Axis.X ? PLANE_YZ : PLANE_XY;
    }

    private static int[] normalOffset(Axis normal, int amount) {
        return normal == Axis.X ? new int[]{amount, 0, 0} : new int[]{0, 0, amount};
    }
}
