package dev.nexusdevs.nexusskywars.paper.storage;

import dev.nexusdevs.nexusskywars.paper.platform.ItemAdapter;
import dev.nexusdevs.nexusskywars.paper.platform.PlatformScheduler;
import org.bukkit.GameMode;
import org.bukkit.attribute.Attribute;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class PlayerSnapshotStore {
    private final SqlStorageManager storage;
    private final ItemAdapter itemAdapter;
    private final PlatformScheduler scheduler;

    public PlayerSnapshotStore(SqlStorageManager storage, ItemAdapter itemAdapter, PlatformScheduler scheduler) {
        this.storage = storage;
        this.itemAdapter = itemAdapter;
        this.scheduler = scheduler;
    }

    public void capture(Player player) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("gamemode", player.getGameMode().name());
        var maxHpAttr = player.getAttribute(Attribute.MAX_HEALTH);
        yaml.set("maxHealth", maxHpAttr != null ? maxHpAttr.getBaseValue() : 20.0);
        yaml.set("health", player.getHealth());
        yaml.set("food", player.getFoodLevel());
        yaml.set("saturation", player.getSaturation());
        yaml.set("level", player.getLevel());
        yaml.set("exp", player.getExp());

        ItemStack[] contents = player.getInventory().getContents();
        List<String> encodedContents = new ArrayList<>(contents.length);
        for (ItemStack item : contents) {
            encodedContents.add(itemAdapter.serializeBase64(item));
        }
        yaml.set("contents", encodedContents);

        storage.saveRawSnapshot(player.getUniqueId(), yaml.saveToString());
    }

    public void restoreIfPresent(Player player) {
        UUID uuid = player.getUniqueId();
        storage.consumeRawSnapshot(uuid).thenAccept(opt -> opt.ifPresent(raw ->
                scheduler.runForEntity(player, () -> applySnapshot(player, raw))));
    }

    private void applySnapshot(Player player, String rawYaml) {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(rawYaml);
        } catch (Exception ignored) {
            return;
        }
        player.getInventory().clear();
        for (PotionEffect effect : player.getActivePotionEffects()) {
            player.removePotionEffect(effect.getType());
        }
        List<String> encoded = yaml.getStringList("contents");
        ItemStack[] restored = new ItemStack[player.getInventory().getSize()];
        for (int i = 0; i < Math.min(encoded.size(), restored.length); i++) {
            restored[i] = itemAdapter.deserializeBase64(encoded.get(i));
        }
        player.getInventory().setContents(restored);
        try {
            player.setGameMode(GameMode.valueOf(yaml.getString("gamemode", "SURVIVAL")));
        } catch (IllegalArgumentException ignored) {
            player.setGameMode(GameMode.SURVIVAL);
        }
        var maxHpAttr = player.getAttribute(Attribute.MAX_HEALTH);
        double restoredMaxHp = Math.max(2.0, yaml.getDouble("maxHealth", 20.0));
        if (maxHpAttr != null) {
            maxHpAttr.setBaseValue(restoredMaxHp);
        }
        double maxHp = maxHpAttr != null ? maxHpAttr.getValue() : restoredMaxHp;
        player.setHealth(Math.min(maxHp, Math.max(1.0, yaml.getDouble("health", 20.0))));
        player.setFoodLevel(yaml.getInt("food", 20));
        player.setSaturation((float) yaml.getDouble("saturation", 5.0));
        player.setLevel(yaml.getInt("level", 0));
        player.setExp((float) yaml.getDouble("exp", 0.0));
    }
}
