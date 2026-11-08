package dev.adenvt.stoneportal.portal;

import org.bukkit.Axis;

/**
 * Pure position math shared by every travel path (player, mob, boat), so all of them hit the same cell of
 * the partner interior and leave on the same side. No world access, no player required.
 */
public final class TravelGeometry {

    private TravelGeometry() {
    }

    /**
     * Maps a world position onto the partner's interior, preserving the column/row the traveller used on
     * the source gate. Positions outside the source interior clamp to the nearest edge cell.
     */
    public static BlockPos destinationCell(PortalShape from, PortalShape to,
                                           double x, double y, double z) {
        int column = from.normal() == Axis.Z
                ? clamp((int) Math.floor(x - from.min().x()), 0, from.width() - 1)
                : clamp((int) Math.floor(z - from.min().z()), 0, from.width() - 1);
        int row = clamp((int) Math.floor(y - from.min().y()), 0, from.height() - 1);
        return to.interiorAt(clamp(column, 0, to.width() - 1), clamp(row, 0, to.height() - 1));
    }

    /**
     * @return +1 when the position sits on the positive side of the portal plane, otherwise -1
     */
    public static int entrySide(PortalShape shape, double x, double z) {
        if (shape.normal() == Axis.Z) {
            return z >= shape.min().z() + 0.5D ? 1 : -1;
        }
        return x >= shape.min().x() + 0.5D ? 1 : -1;
    }

    static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
