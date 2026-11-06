package dev.adenvt.stoneportal.wand;

import dev.adenvt.stoneportal.StonePortalPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

/**
 * The admin tool: a stone brick that builds a whole frame when placed. It is identified by a
 * persistent data tag, so a plain stone brick can never trigger it.
 */
public final class PortalWand {

    private final NamespacedKey key;

    public PortalWand(StonePortalPlugin plugin) {
        this.key = new NamespacedKey(plugin, "wand");
    }

    public ItemStack create() {
        ItemStack item = new ItemStack(Material.STONE_BRICKS);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(plain(Component.text("Portal Frame Wand", NamedTextColor.AQUA)));
        meta.lore(List.of(
                plain(Component.text("Place it to build a 5x5 stone brick frame", NamedTextColor.GRAY)),
                plain(Component.text("with a [Portal] sign ready for a name.", NamedTextColor.GRAY))));
        meta.setEnchantmentGlintOverride(true);
        meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    public boolean isWand(ItemStack item) {
        if (item == null || item.getType() != Material.STONE_BRICKS || !item.hasItemMeta()) {
            return false;
        }
        return item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    /** Removes every wand from the player's inventory and returns how many stacks were dropped. */
    public int removeFrom(Player player) {
        PlayerInventory inventory = player.getInventory();
        int removed = 0;
        ItemStack[] contents = inventory.getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            if (isWand(contents[slot])) {
                inventory.setItem(slot, null);
                removed++;
            }
        }
        if (isWand(inventory.getItemInOffHand())) {
            inventory.setItemInOffHand(null);
            removed++;
        }
        return removed;
    }

    private static Component plain(Component component) {
        return component.decoration(TextDecoration.ITALIC, false);
    }
}
