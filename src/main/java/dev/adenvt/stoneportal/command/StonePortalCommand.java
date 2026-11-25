package dev.adenvt.stoneportal.command;

import dev.adenvt.stoneportal.StonePortalPlugin;
import dev.adenvt.stoneportal.portal.Portal;
import dev.adenvt.stoneportal.portal.PortalRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class StonePortalCommand implements CommandExecutor, TabCompleter {

    private final StonePortalPlugin plugin;

    public StonePortalCommand(StonePortalPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("stoneportal.admin")) {
            plugin.messages().send(sender, "no-permission");
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage("/" + label + " list");
            sender.sendMessage("/" + label + " info <name>");
            sender.sendMessage("/" + label + " reload");
            sender.sendMessage("/" + label + " wand [on|off]");
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "list" -> list(sender);
            case "info" -> info(sender, args.length > 1 ? args[1] : null);
            case "wand" -> wand(sender, args);
            case "reload" -> {
                plugin.reloadAll();
                plugin.messages().send(sender, "reloaded");
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private void wand(CommandSender sender, String[] args) {
        String mode = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "on";
        if (!mode.equals("on") && !mode.equals("off")) {
            sender.sendMessage("/stoneportal wand [on|off]");
            return;
        }
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "wand-players-only");
            return;
        }
        if (mode.equals("off")) {
            boolean removed = plugin.wand().removeFrom(player) > 0;
            plugin.messages().send(player, removed ? "wand-ended" : "wand-not-equipped");
            return;
        }
        Map<Integer, ItemStack> leftover =
                player.getInventory().addItem(plugin.wand().create());
        leftover.values().forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
        plugin.messages().send(player, "wand-given");
    }

    private void list(CommandSender sender) {
        Map<String, List<Portal>> groups = groups();
        plugin.messages().sendRaw(sender, "list-header", "count", String.valueOf(groups.size()));
        for (List<Portal> portals : groups.values()) {
            boolean active = portals.size() == PortalRegistry.MAX_PER_NAME;
            plugin.messages()
                    .sendRaw(
                            sender,
                            "list-name",
                            "name",
                            portals.get(0).displayName(),
                            "count",
                            String.valueOf(portals.size()),
                            "status",
                            plugin.messages().status(active));
            for (Portal portal : portals) {
                plugin.messages()
                        .sendRaw(
                                sender,
                                "list-entry",
                                "world",
                                portal.worldName(),
                                "x",
                                String.valueOf(portal.shape().min().x()),
                                "y",
                                String.valueOf(portal.shape().min().y()),
                                "z",
                                String.valueOf(portal.shape().min().z()),
                                "status",
                                plugin.messages().status(active));
            }
        }
    }

    private void info(CommandSender sender, String name) {
        if (name == null) {
            return;
        }
        String key = name.trim().toLowerCase(Locale.ROOT);
        List<Portal> portals = groups().getOrDefault(key, List.of());
        if (portals.isEmpty()) {
            plugin.messages().send(sender, "info-missing", "name", name);
            return;
        }
        boolean active = portals.size() == PortalRegistry.MAX_PER_NAME;
        plugin.messages().sendRaw(sender, "info-header", "name", portals.get(0).displayName());
        for (Portal portal : portals) {
            plugin.messages()
                    .sendRaw(
                            sender,
                            "info-entry",
                            "world",
                            portal.worldName(),
                            "x",
                            String.valueOf(portal.shape().min().x()),
                            "y",
                            String.valueOf(portal.shape().min().y()),
                            "z",
                            String.valueOf(portal.shape().min().z()),
                            "status",
                            plugin.messages().status(active),
                            "sx",
                            String.valueOf(portal.signPos().x()),
                            "sy",
                            String.valueOf(portal.signPos().y()),
                            "sz",
                            String.valueOf(portal.signPos().z()));
        }
    }

    private Map<String, List<Portal>> groups() {
        Map<String, List<Portal>> groups = new TreeMap<>();
        for (Portal portal : plugin.registry().all()) {
            groups.computeIfAbsent(portal.key(), key -> new ArrayList<>()).add(portal);
        }
        return groups;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("stoneportal.admin")) {
            return List.of();
        }
        if (args.length == 1) {
            return List.of("list", "info", "reload", "wand").stream()
                    .filter(option -> option.startsWith(args[0].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("wand")) {
            return List.of("on", "off").stream()
                    .filter(option -> option.startsWith(args[1].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("info")) {
            return groups().keySet().stream()
                    .filter(key -> key.startsWith(args[1].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        return List.of();
    }
}
