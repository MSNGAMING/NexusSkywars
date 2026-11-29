package dev.nexusdevs.nexusskywars.paper.gui.engine;

import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public abstract class NexusMenu implements InventoryHolder {
    private static final Map<String, Sound> SOUND_CACHE = new ConcurrentHashMap<>();
    protected final NexusSkywarsPlugin plugin;
    protected final Player viewer;
    protected Inventory inventory;
    private final Map<Integer, Consumer<InventoryClickEvent>> clickHandlers = new HashMap<>();

    protected NexusMenu(NexusSkywarsPlugin plugin, Player viewer) {
        this.plugin = plugin;
        this.viewer = viewer;
    }

    public abstract Component title();
    public abstract int rows();
    public abstract void render();

    public boolean allowPlayerInventoryClick() {
        return false;
    }

    public void onPlayerInventoryClick(InventoryClickEvent event) {}

    public void onClose(InventoryCloseEvent event) {}

    public void open() {
        plugin.getScheduler().runForEntity(viewer, () -> {
            int size = Math.max(1, Math.min(6, rows())) * 9;
            this.inventory = Bukkit.createInventory(this, size, title());
            this.clickHandlers.clear();
            render();
            viewer.openInventory(this.inventory);
        });
    }

    public void refresh() {
        if (this.inventory == null) {
            open();
            return;
        }
        plugin.getScheduler().runForEntity(viewer, () -> {
            this.inventory.clear();
            this.clickHandlers.clear();
            render();
        });
    }

    protected void fillBackground(String materialName) {
        if (materialName == null || materialName.isBlank() || materialName.equalsIgnoreCase("AIR")) return;
        ItemStack pane = plugin.getItemAdapter().buildGuiItem(materialName, " ", null, Map.of(), false, null, null);
        for (int i = 0; i < inventory.getSize(); i++) {
            if (inventory.getItem(i) == null) {
                inventory.setItem(i, pane);
            }
        }
    }

    protected void setButton(int slot, ItemStack item, Consumer<InventoryClickEvent> handler) {
        if (slot < 0 || slot >= inventory.getSize()) return;
        inventory.setItem(slot, item);
        if (handler != null) {
            clickHandlers.put(slot, handler);
        } else {
            clickHandlers.remove(slot);
        }
    }

    protected void playSound(String soundName) {
        if (soundName == null || soundName.isBlank()) return;
        Sound s = resolveSound(soundName);
        if (s != null) {
            viewer.playSound(viewer.getLocation(), s, 0.7f, 1.1f);
        }
    }

    private static Sound resolveSound(String rawName) {
        String normalized = rawName.trim().toLowerCase(Locale.ROOT);
        return SOUND_CACHE.computeIfAbsent(normalized, key -> {
            NamespacedKey nsKey = NamespacedKey.fromString(key);
            if (nsKey != null) {
                Sound direct = Registry.SOUNDS.get(nsKey);
                if (direct != null) return direct;
            }
            for (Sound candidate : Registry.SOUNDS) {
                NamespacedKey candidateKey = Registry.SOUNDS.getKey(candidate);
                if (candidateKey != null && candidateKey.getKey().replace('.', '_').equalsIgnoreCase(key)) {
                    return candidate;
                }
            }
            return null;
        });
    }

    public void handleClick(InventoryClickEvent event) {
        int rawSlot = event.getRawSlot();
        if (rawSlot >= 0 && rawSlot < inventory.getSize()) {
            Consumer<InventoryClickEvent> handler = clickHandlers.get(rawSlot);
            if (handler != null) {
                handler.accept(event);
            }
        } else if (allowPlayerInventoryClick()) {
            onPlayerInventoryClick(event);
        }
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
