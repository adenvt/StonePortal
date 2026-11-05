package dev.adenvt.stoneportal.portal;

import org.bukkit.Axis;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Validated portal geometry: the interior rectangle, the surrounding ring of frame
 * blocks and which axis the flat side of the portal faces.
 *
 * @param min     lowest x/y/z corner of the interior
 * @param max     highest x/y/z corner of the interior
 * @param normal  plane normal, either X or Z (never Y)
 * @param width   interior width along the in-plane horizontal axis
 * @param height  interior height along Y
 */
public record PortalShape(BlockPos min, BlockPos max, Axis normal, int width, int height) {

    public PortalShape {
        if (normal == Axis.Y) {
            throw new IllegalArgumentException("a portal plane cannot be horizontal");
        }
    }

    /**
     * Axis the portal block itself needs, i.e. the in-plane horizontal axis.
     */
    public Axis blockAxis() {
        return normal == Axis.Z ? Axis.X : Axis.Z;
    }

    /**
     * Maps an interior column/row to a world position. Negative values address the
     * ring around the interior.
     */
    public BlockPos interiorAt(int column, int row) {
        if (normal == Axis.Z) {
            return new BlockPos(min.x() + column, min.y() + row, min.z());
        }
        return new BlockPos(min.x(), min.y() + row, min.z() + column);
    }

    public List<BlockPos> interior() {
        List<BlockPos> cells = new ArrayList<>(width * height);
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                cells.add(interiorAt(column, row));
            }
        }
        return cells;
    }

    public Set<BlockPos> ring() {
        Set<BlockPos> blocks = new LinkedHashSet<>();
        for (int row = -1; row <= height; row++) {
            for (int column = -1; column <= width; column++) {
                boolean perimeter = row == -1 || row == height || column == -1 || column == width;
                if (perimeter) {
                    blocks.add(interiorAt(column, row));
                }
            }
        }
        return blocks;
    }

    public BlockPos center() {
        return interiorAt(width / 2, height / 2);
    }

    public boolean sameGeometry(PortalShape other) {
        return min.equals(other.min) && max.equals(other.max) && normal == other.normal;
    }
}
