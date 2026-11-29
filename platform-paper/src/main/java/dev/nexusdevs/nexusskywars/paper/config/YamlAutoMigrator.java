package dev.nexusdevs.nexusskywars.paper.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public final class YamlAutoMigrator {
    private final Plugin plugin;

    public YamlAutoMigrator(Plugin plugin) {
        this.plugin = plugin;
    }

    public YamlConfiguration loadAndMigrate(String resourcePath) {
        File target = new File(plugin.getDataFolder(), resourcePath);
        if (!target.exists()) {
            target.getParentFile().mkdirs();
            plugin.saveResource(resourcePath, false);
        }
        YamlConfiguration existing = YamlConfiguration.loadConfiguration(target);
        try (InputStream in = plugin.getResource(resourcePath)) {
            if (in != null) {
                YamlConfiguration defaults = YamlConfiguration.loadConfiguration(
                        new InputStreamReader(in, StandardCharsets.UTF_8));
                boolean changed = false;
                for (String key : defaults.getKeys(true)) {
                    if (!defaults.isConfigurationSection(key) && !existing.contains(key)) {
                        existing.set(key, defaults.get(key));
                        changed = true;
                    }
                }
                if (changed) {
                    existing.save(target);
                    plugin.getLogger().info("Auto-migrated missing keys into " + resourcePath);
                }
            }
        } catch (IOException ex) {
            plugin.getLogger().warning("Failed to auto-migrate " + resourcePath + ": " + ex.getMessage());
        }
        return existing;
    }
}
