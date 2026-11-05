package dev.adenvt.stoneportal.util;

import dev.adenvt.stoneportal.StonePortalPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;

public final class Messages {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private final StonePortalPlugin plugin;
    private YamlConfiguration config = new YamlConfiguration();

    public Messages(StonePortalPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        File file = new File(plugin.getDataFolder(), "messages.yml");
        if (!file.exists()) {
            plugin.saveResource("messages.yml", false);
        }
        config = YamlConfiguration.loadConfiguration(file);
    }

    public void send(CommandSender sender, String key, String... placeholders) {
        if (sender == null) {
            return;
        }
        sender.sendMessage(component(config.getString("prefix", "") + raw(key), placeholders));
    }

    public void sendRaw(CommandSender sender, String key, String... placeholders) {
        if (sender == null) {
            return;
        }
        sender.sendMessage(component(raw(key), placeholders));
    }

    public String raw(String key, String... placeholders) {
        String text = config.getString(key, key);
        for (int index = 0; index + 1 < placeholders.length; index += 2) {
            text = text.replace("{" + placeholders[index] + "}", placeholders[index + 1]);
        }
        return text;
    }

    public String status(boolean active) {
        return raw(active ? "status-active" : "status-waiting");
    }

    private static Component component(String text, String... placeholders) {
        for (int index = 0; index + 1 < placeholders.length; index += 2) {
            text = text.replace("{" + placeholders[index] + "}", placeholders[index + 1]);
        }
        return LEGACY.deserialize(text);
    }
}
