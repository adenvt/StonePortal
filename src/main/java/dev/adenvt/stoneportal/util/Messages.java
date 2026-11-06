package dev.adenvt.stoneportal.util;

import dev.adenvt.stoneportal.StonePortalPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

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

        // Keys added in a later version resolve from the bundled file instead of printing the key.
        try (InputStream bundled = plugin.getResource("messages.yml")) {
            if (bundled != null) {
                config.setDefaults(YamlConfiguration.loadConfiguration(
                        new InputStreamReader(bundled, StandardCharsets.UTF_8)));
                config.options().copyDefaults(true);
            }
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not read the bundled messages.yml: " + exception.getMessage());
        }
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
        // getString(key) is what consults the bundled defaults; the two-argument form does not.
        String text = config.getString(key);
        if (text == null) {
            text = key;
        }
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
