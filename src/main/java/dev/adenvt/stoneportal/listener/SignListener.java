package dev.adenvt.stoneportal.listener;

import dev.adenvt.stoneportal.StonePortalPlugin;
import dev.adenvt.stoneportal.config.PluginConfig;
import dev.adenvt.stoneportal.portal.PortalSignParser;
import dev.adenvt.stoneportal.util.Text;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.SignChangeEvent;

import java.util.Optional;

public final class SignListener implements Listener {

    private final StonePortalPlugin plugin;

    public SignListener(StonePortalPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSignChange(SignChangeEvent event) {
        if (event.getSide() != Side.FRONT) {
            return;
        }
        Block block = event.getBlock();
        if (!Tag.WALL_SIGNS.isTagged(block.getType())) {
            return;
        }
        PluginConfig config = plugin.config();
        String line0 = Text.plain(event.line(0));
        String line1 = Text.plain(event.line(1));
        Optional<PortalSignParser.Parsed> parsed = PortalSignParser.parse(line0, line1,
                config.signKeyword(), config.nameMaxLength());
        if (parsed.isEmpty()) {
            return;
        }
        Player player = event.getPlayer();
        if (!player.hasPermission("stoneportal.create")) {
            plugin.messages().send(player, "no-permission");
            return;
        }
        plugin.styler().markValid(event);
        plugin.manager().tryRegister(player, block, line0, line1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        Block block = event.getBlockPlaced();
        if (Tag.WALL_SIGNS.isTagged(block.getType())) {
            if (!(block.getState() instanceof Sign sign)) {
                return;
            }
            SignSide front = sign.getSide(Side.FRONT);
            PluginConfig config = plugin.config();
            String line0 = Text.plain(front.line(0));
            String line1 = Text.plain(front.line(1));
            Optional<PortalSignParser.Parsed> parsed = PortalSignParser.parse(line0, line1,
                    config.signKeyword(), config.nameMaxLength());
            if (parsed.isEmpty()) {
                return;
            }
            plugin.styler().markValid(block);
            plugin.manager().tryRegister(event.getPlayer(), block, line0, line1);
            return;
        }
        if (plugin.config().frameMaterials().contains(block.getType())) {
            plugin.manager().retryPendingNear(block);
        }
    }
}
