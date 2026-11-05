package dev.adenvt.stoneportal.command;

import dev.adenvt.stoneportal.StonePortalPlugin;
import dev.adenvt.stoneportal.portal.Portal;
import dev.adenvt.stoneportal.portal.PortalRegistry;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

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
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "list" -> list(sender);
            case "info" -> info(sender, args.length > 1 ? args[1] : null);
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

    private void list(CommandSender sender) {
        Map<String, List<Portal>> groups = groups();
        plugin.messages().sendRaw(sender, "list-header", "count", String.valueOf(groups.size()));
        for (List<Portal> portals : groups.values()) {
            boolean active = portals.size() == PortalRegistry.MAX_PER_NAME;
            plugin.messages().sendRaw(sender, "list-name",
                    "name", portals.get(0).displayName(),
                    "count", String.valueOf(portals.size()),
                    "status", plugin.messages().status(active));
            for (Portal portal : portals) {
                plugin.messages().sendRaw(sender, "list-entry",
                        "world", portal.worldName(),
                        "x", String.valueOf(portal.shape().min().x()),
                        "y", String.valueOf(portal.shape().min().y()),
                        "z", String.valueOf(portal.shape().min().z()),
                        "status", plugin.messages().status(active));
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
            plugin.messages().sendRaw(sender, "info-entry",
                    "world", portal.worldName(),
                    "x", String.valueOf(portal.shape().min().x()),
                    "y", String.valueOf(portal.shape().min().y()),
                    "z", String.valueOf(portal.shape().min().z()),
                    "status", plugin.messages().status(active),
                    "sx", String.valueOf(portal.signPos().x()),
                    "sy", String.valueOf(portal.signPos().y()),
                    "sz", String.valueOf(portal.signPos().z()));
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
            return List.of("list", "info", "reload").stream()
                    .filter(option -> option.startsWith(args[0].toLowerCase(Locale.ROOT)))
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
