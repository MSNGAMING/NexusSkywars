package dev.nexusdevs.nexusskywars.paper.config;

import dev.nexusdevs.nexusskywars.api.model.ChestTier;
import dev.nexusdevs.nexusskywars.core.model.*;
import dev.nexusdevs.nexusskywars.paper.platform.TextEngine;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class ConfigManager {
    private final Plugin plugin;
    private final YamlAutoMigrator migrator;
    private final TextEngine textEngine;

    private YamlConfiguration mainConfig;
    private YamlConfiguration kitsYaml;
    private YamlConfiguration lootYaml;
    private YamlConfiguration perksYaml;
    private YamlConfiguration cosmeticsYaml;

    private final Map<String, KitDefinition> kits = new ConcurrentHashMap<>();
    private final Map<String, LootTable> lootTables = new ConcurrentHashMap<>();
    private final Map<String, PerkDefinition> perks = new ConcurrentHashMap<>();
    private final Map<String, CosmeticDefinition> cosmetics = new ConcurrentHashMap<>();
    private final Map<String, MenuBlueprint> menuBlueprints = new ConcurrentHashMap<>();

    public ConfigManager(Plugin plugin, TextEngine textEngine) {
        this.plugin = plugin;
        this.migrator = new YamlAutoMigrator(plugin);
        this.textEngine = textEngine;
    }

    public void reloadAll() {
        mainConfig = migrator.loadAndMigrate("config.yml");
        textEngine.setDefaultLocale(mainConfig.getString("plugin.default-locale", "en_US"));

        YamlConfiguration enMessages = migrator.loadAndMigrate("messages_en.yml");
        textEngine.loadBundle("en_us", enMessages);
        File[] localeFiles = plugin.getDataFolder().listFiles((dir, name) ->
                name.startsWith("messages_") && name.endsWith(".yml") && !name.equals("messages_en.yml"));
        if (localeFiles != null) {
            for (File f : localeFiles) {
                String code = f.getName().substring("messages_".length(), f.getName().length() - ".yml".length());
                textEngine.loadBundle(code, YamlConfiguration.loadConfiguration(f));
            }
        }

        kitsYaml = migrator.loadAndMigrate("kits.yml");
        lootYaml = migrator.loadAndMigrate("loot_tables.yml");
        perksYaml = migrator.loadAndMigrate("perks.yml");
        cosmeticsYaml = migrator.loadAndMigrate("cosmetics.yml");

        loadKits();
        loadLootTables();
        loadPerks();
        loadCosmetics();
        loadMenus();
    }

    private void loadKits() {
        kits.clear();
        ConfigurationSection sec = kitsYaml.getConfigurationSection("kits");
        if (sec == null) return;
        for (String id : sec.getKeys(false)) {
            ConfigurationSection k = sec.getConfigurationSection(id);
            if (k == null) continue;
            KitDefinition def = new KitDefinition(
                    id,
                    k.getString("display-name", id),
                    k.getString("icon", "IRON_SWORD"),
                    k.getDouble("price", 0),
                    k.getString("permission", ""),
                    k.getString("mode-scope", "ALL")
            );
            def.setLore(k.getStringList("lore"));
            ConfigurationSection itemsSec = k.getConfigurationSection("items");
            if (itemsSec != null) {
                for (String slotKey : itemsSec.getKeys(false)) {
                    try {
                        def.getSerializedSlotItems().put(Integer.parseInt(slotKey), itemsSec.getString(slotKey, ""));
                    } catch (NumberFormatException ignored) {}
                }
            }
            kits.put(id, def);
        }
    }

    public void saveKit(KitDefinition def) {
        kits.put(def.getId(), def);
        String base = "kits." + def.getId();
        kitsYaml.set(base + ".display-name", def.getDisplayName());
        kitsYaml.set(base + ".icon", def.getIconMaterial());
        kitsYaml.set(base + ".price", def.getPrice());
        kitsYaml.set(base + ".permission", def.getPermission());
        kitsYaml.set(base + ".mode-scope", def.getModeScope());
        kitsYaml.set(base + ".lore", def.getLore());
        kitsYaml.set(base + ".items", null);
        for (Map.Entry<Integer, String> entry : def.getSerializedSlotItems().entrySet()) {
            kitsYaml.set(base + ".items." + entry.getKey(), entry.getValue());
        }
        saveYaml(kitsYaml, "kits.yml");
    }

    private void loadLootTables() {
        lootTables.clear();
        ConfigurationSection sec = lootYaml.getConfigurationSection("tables");
        if (sec == null) return;
        for (String id : sec.getKeys(false)) {
            ConfigurationSection t = sec.getConfigurationSection(id);
            if (t == null) continue;
            String voteTier = t.getString("vote-tier", "NORMAL").toUpperCase();
            ChestTier chestTier;
            try {
                chestTier = ChestTier.valueOf(t.getString("chest-tier", "ISLAND").toUpperCase());
            } catch (IllegalArgumentException ex) {
                plugin.getLogger().warning("Invalid chest-tier for loot table '" + id + "', skipping.");
                continue;
            }
            LootTable table = new LootTable(id, voteTier, chestTier,
                    t.getInt("min-items", 4), t.getInt("max-items", 6));
            ConfigurationSection entries = t.getConfigurationSection("entries");
            if (entries != null) {
                for (String eid : entries.getKeys(false)) {
                    ConfigurationSection e = entries.getConfigurationSection(eid);
                    if (e == null) continue;
                    table.getEntries().add(new LootEntry(
                            eid,
                            e.getString("item", "STONE_SWORD"),
                            e.getString("b64", ""),
                            e.getInt("min", 1),
                            e.getInt("max", 1),
                            e.getDouble("weight", 10.0),
                            e.getString("essential", "NONE")
                    ));
                }
            }
            lootTables.put(id, table);
        }
    }

    public void saveLootTable(LootTable table) {
        lootTables.put(table.getId(), table);
        String base = "tables." + table.getId();
        lootYaml.set(base + ".vote-tier", table.getVoteTier());
        lootYaml.set(base + ".chest-tier", table.getChestTier().name());
        lootYaml.set(base + ".min-items", table.getMinItemsPerChest());
        lootYaml.set(base + ".max-items", table.getMaxItemsPerChest());
        lootYaml.set(base + ".entries", null);
        for (LootEntry e : table.getEntries()) {
            String eb = base + ".entries." + e.getId();
            lootYaml.set(eb + ".item", e.getItemRef());
            if (e.getSerializedBytesBase64() != null && !e.getSerializedBytesBase64().isEmpty()) {
                lootYaml.set(eb + ".b64", e.getSerializedBytesBase64());
            }
            lootYaml.set(eb + ".min", e.getMinAmount());
            lootYaml.set(eb + ".max", e.getMaxAmount());
            lootYaml.set(eb + ".weight", e.getWeight());
            lootYaml.set(eb + ".essential", e.getEssentialCategory());
        }
        saveYaml(lootYaml, "loot_tables.yml");
    }

    private void loadPerks() {
        perks.clear();
        ConfigurationSection sec = perksYaml.getConfigurationSection("perks");
        if (sec == null) return;
        for (String id : sec.getKeys(false)) {
            ConfigurationSection p = sec.getConfigurationSection(id);
            if (p == null) continue;
            perks.put(id, new PerkDefinition(
                    id,
                    p.getString("display-name", id),
                    p.getString("icon", "NETHER_STAR"),
                    p.getInt("max-tier", 5),
                    p.getDouble("base-cost", 1500),
                    p.getDouble("cost-multiplier", 1.8),
                    p.getDouble("base-value", 2.0),
                    p.getDouble("per-tier-step", 1.0),
                    p.getStringList("description")
            ));
        }
    }

    private void loadCosmetics() {
        cosmetics.clear();
        ConfigurationSection sec = cosmeticsYaml.getConfigurationSection("cosmetics");
        if (sec == null) return;
        for (String id : sec.getKeys(false)) {
            ConfigurationSection c = sec.getConfigurationSection(id);
            if (c == null) continue;
            CosmeticDefinition.Category cat;
            try {
                cat = CosmeticDefinition.Category.valueOf(c.getString("category", "CAGE").toUpperCase());
            } catch (IllegalArgumentException ex) {
                plugin.getLogger().warning("Invalid category for cosmetic '" + id + "', skipping.");
                continue;
            }
            cosmetics.put(id, new CosmeticDefinition(
                    id, cat,
                    c.getString("display-name", id),
                    c.getString("icon", "GLASS"),
                    c.getString("value-data", "GLASS"),
                    c.getDouble("price", 0),
                    c.getString("rarity", "COMMON"),
                    c.getBoolean("bedrock-mount-safe", true),
                    c.getStringList("lore")
            ));
        }
    }

    private void loadMenus() {
        menuBlueprints.clear();
        for (String menuFile : List.of("menus/play_menu.yml", "menus/admin_hub.yml")) {
            loadMenuYaml(migrator.loadAndMigrate(menuFile), menuFile);
        }
        File menusDir = new File(plugin.getDataFolder(), "menus");
        File[] extra = menusDir.listFiles((dir, name) -> name.endsWith(".yml"));
        if (extra != null) {
            for (File f : extra) {
                YamlConfiguration yaml = YamlConfiguration.loadConfiguration(f);
                String id = yaml.getString("id", f.getName().replace(".yml", ""));
                if (!menuBlueprints.containsKey(id)) {
                    loadMenuYaml(yaml, id);
                }
            }
        }
    }

    private void loadMenuYaml(YamlConfiguration yaml, String fallbackId) {
        String id = yaml.getString("id", fallbackId);
        MenuBlueprint bp = new MenuBlueprint(
                id,
                yaml.getString("title", id),
                yaml.getInt("rows", 5),
                yaml.getString("fill-material", "GRAY_STAINED_GLASS_PANE")
        );
        ConfigurationSection slotsSec = yaml.getConfigurationSection("slots");
        if (slotsSec != null) {
            for (String key : slotsSec.getKeys(false)) {
                try {
                    int slot = Integer.parseInt(key);
                    ConfigurationSection s = slotsSec.getConfigurationSection(key);
                    if (s == null) continue;
                    Integer cmd = s.contains("custom-model-data") ? s.getInt("custom-model-data") : null;
                    bp.getSlots().put(slot, new MenuBlueprint.SlotSpec(
                            s.getString("item", "STONE"),
                            s.getString("name", ""),
                            s.getStringList("lore"),
                            s.getString("action", "NONE"),
                            s.getString("permission", ""),
                            s.getString("sound", "UI_BUTTON_CLICK"),
                            s.getBoolean("glow", false),
                            s.getString("item-model", ""),
                            cmd
                    ));
                } catch (NumberFormatException ignored) {}
            }
        }
        menuBlueprints.put(id, bp);
    }

    public void saveMenuBlueprint(MenuBlueprint bp) {
        menuBlueprints.put(bp.getId(), bp);
        File target = new File(plugin.getDataFolder(), "menus/" + bp.getId() + ".yml");
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("config-version", 1);
        yaml.set("id", bp.getId());
        yaml.set("title", bp.getTitle());
        yaml.set("rows", bp.getRows());
        yaml.set("fill-material", bp.getFillMaterial());
        for (Map.Entry<Integer, MenuBlueprint.SlotSpec> entry : bp.getSlots().entrySet()) {
            String p = "slots." + entry.getKey();
            MenuBlueprint.SlotSpec s = entry.getValue();
            yaml.set(p + ".item", s.getItemRef());
            yaml.set(p + ".name", s.getDisplayName());
            yaml.set(p + ".lore", s.getLore());
            yaml.set(p + ".action", s.getAction());
            if (s.getPermission() != null && !s.getPermission().isEmpty()) yaml.set(p + ".permission", s.getPermission());
            if (s.getSound() != null && !s.getSound().isEmpty()) yaml.set(p + ".sound", s.getSound());
            if (s.isGlow()) yaml.set(p + ".glow", true);
            if (s.getItemModel() != null && !s.getItemModel().isEmpty()) yaml.set(p + ".item-model", s.getItemModel());
            if (s.getCustomModelData() != null) yaml.set(p + ".custom-model-data", s.getCustomModelData());
        }
        try {
            target.getParentFile().mkdirs();
            yaml.save(target);
        } catch (IOException ex) {
            plugin.getLogger().warning("Failed saving menu blueprint " + bp.getId() + ": " + ex.getMessage());
        }
    }

    private void saveYaml(YamlConfiguration yaml, String relPath) {
        try {
            yaml.save(new File(plugin.getDataFolder(), relPath));
        } catch (IOException ex) {
            plugin.getLogger().warning("Failed saving " + relPath + ": " + ex.getMessage());
        }
    }

    public Location getLobbySpawn() {
        String worldKeyStr = mainConfig.getString("plugin.lobby-world-key", "minecraft:overworld");
        NamespacedKey key = NamespacedKey.fromString(worldKeyStr);
        World world = key != null ? Bukkit.getWorld(key) : null;
        if (world == null && !Bukkit.getWorlds().isEmpty()) {
            world = Bukkit.getWorlds().getFirst();
        }
        return new Location(
                world,
                mainConfig.getDouble("plugin.lobby-spawn.x", 0.5),
                mainConfig.getDouble("plugin.lobby-spawn.y", 100.0),
                mainConfig.getDouble("plugin.lobby-spawn.z", 0.5),
                (float) mainConfig.getDouble("plugin.lobby-spawn.yaw", 0.0),
                (float) mainConfig.getDouble("plugin.lobby-spawn.pitch", 0.0)
        );
    }

    public void setLobbySpawn(Location loc) {
        if (loc.getWorld() != null) {
            mainConfig.set("plugin.lobby-world-key", loc.getWorld().getKey().toString());
        }
        mainConfig.set("plugin.lobby-spawn.x", loc.getX());
        mainConfig.set("plugin.lobby-spawn.y", loc.getY());
        mainConfig.set("plugin.lobby-spawn.z", loc.getZ());
        mainConfig.set("plugin.lobby-spawn.yaw", loc.getYaw());
        mainConfig.set("plugin.lobby-spawn.pitch", loc.getPitch());
        saveYaml(mainConfig, "config.yml");
    }

    public YamlConfiguration getMainConfig() { return mainConfig; }
    public Map<String, KitDefinition> getKits() { return kits; }
    public Map<String, LootTable> getLootTables() { return lootTables; }
    public Map<String, PerkDefinition> getPerks() { return perks; }
    public Map<String, CosmeticDefinition> getCosmetics() { return cosmetics; }
    public Map<String, MenuBlueprint> getMenuBlueprints() { return menuBlueprints; }
}
