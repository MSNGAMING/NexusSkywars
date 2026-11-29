package dev.nexusdevs.nexusskywars.paper.platform;

import dev.nexusdevs.nexusskywars.paper.hooks.CustomAssetResolver;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.lang.reflect.Method;
import java.util.Base64;
import java.util.List;
import java.util.Map;

public final class ItemAdapter {
    private final VersionSupport versionSupport;
    private final TextEngine textEngine;
    private final CustomAssetResolver assetResolver;

    public ItemAdapter(VersionSupport versionSupport, TextEngine textEngine, CustomAssetResolver assetResolver) {
        this.versionSupport = versionSupport;
        this.textEngine = textEngine;
        this.assetResolver = assetResolver;
    }

    public ItemStack resolveItem(String itemRef, int amount) {
        if (itemRef == null || itemRef.isBlank()) {
            return new ItemStack(Material.BARRIER, Math.max(1, amount));
        }
        if (itemRef.startsWith("b64:")) {
            ItemStack decoded = deserializeBase64(itemRef.substring(4));
            if (decoded != null) {
                decoded.setAmount(Math.max(1, amount));
                return decoded;
            }
        }
        ItemStack custom = assetResolver.resolve(itemRef);
        if (custom != null) {
            custom.setAmount(Math.max(1, amount));
            return custom;
        }
        Material mat = Material.matchMaterial(itemRef.toUpperCase());
        if (mat == null || !mat.isItem()) {
            mat = Material.PAPER;
        }
        return new ItemStack(mat, Math.max(1, amount));
    }

    public ItemStack buildGuiItem(String itemRef, String displayName, List<String> lore,
                                  Map<String, String> placeholders, boolean glow,
                                  String itemModelKey, Integer customModelData) {
        ItemStack stack = resolveItem(itemRef, 1);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) return stack;

        if (displayName != null && !displayName.isEmpty()) {
            Component nameComp = textEngine.parseItemText(textEngine.applyPlaceholders(displayName, placeholders));
            meta.displayName(nameComp);
        }
        if (lore != null && !lore.isEmpty()) {
            meta.lore(textEngine.parseItemLore(lore, placeholders));
        }
        if (glow) {
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);

        if (itemModelKey != null && !itemModelKey.isBlank() && versionSupport.supportsItemModel()) {
            applyItemModel(meta, itemModelKey);
        }
        if (customModelData != null) {
            applyCustomModelData(meta, customModelData);
        }
        stack.setItemMeta(meta);
        return stack;
    }

    public void applyHideTooltip(ItemMeta meta, boolean hide) {
        if (!versionSupport.supportsTooltipDisplay()) return;
        try {
            Method m = meta.getClass().getMethod("setHideTooltip", boolean.class);
            m.invoke(meta, hide);
        } catch (Throwable ignored) {}
    }

    private void applyItemModel(ItemMeta meta, String keyStr) {
        try {
            NamespacedKey key = NamespacedKey.fromString(keyStr);
            if (key == null) return;
            Method m = meta.getClass().getMethod("setItemModel", NamespacedKey.class);
            m.invoke(meta, key);
        } catch (Throwable ignored) {}
    }

    @SuppressWarnings("deprecation")
    private void applyCustomModelData(ItemMeta meta, int cmd) {
        try {
            meta.setCustomModelData(cmd);
        } catch (Throwable ignored) {}
    }

    public String serializeBase64(ItemStack stack) {
        if (stack == null || stack.getType().isAir()) return "";
        byte[] bytes = stack.serializeAsBytes();
        return Base64.getEncoder().encodeToString(bytes);
    }

    public ItemStack deserializeBase64(String base64) {
        if (base64 == null || base64.isBlank()) return null;
        try {
            byte[] bytes = Base64.getDecoder().decode(base64);
            return ItemStack.deserializeBytes(bytes);
        } catch (Throwable ex) {
            return null;
        }
    }
}
