package dev.nexusdevs.nexusskywars.paper.hooks;

import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;

import java.lang.reflect.Method;

/**
 * Zero-hard-dependency custom asset resolver for ItemsAdder (ia:), Nexo (nexo:),
 * Oraxen (oraxen:), and CraftEngine (ce:) item identifiers.
 */
public final class CustomAssetResolver {
    private final boolean itemsAdder = Bukkit.getPluginManager().isPluginEnabled("ItemsAdder");
    private final boolean nexo = Bukkit.getPluginManager().isPluginEnabled("Nexo");
    private final boolean oraxen = Bukkit.getPluginManager().isPluginEnabled("Oraxen");
    private final boolean craftEngine = Bukkit.getPluginManager().isPluginEnabled("CraftEngine");

    public ItemStack resolve(String itemRef) {
        if (itemRef == null || !itemRef.contains(":")) return null;
        try {
            if (itemRef.startsWith("ia:") && itemsAdder) {
                Class<?> cls = Class.forName("dev.lone.itemsadder.api.CustomStack");
                Object stack = cls.getMethod("getInstance", String.class).invoke(null, itemRef.substring(3));
                if (stack != null) return (ItemStack) stack.getClass().getMethod("getItemStack").invoke(stack);
            } else if (itemRef.startsWith("nexo:") && nexo) {
                Class<?> cls = Class.forName("com.nexomc.nexo.api.NexoItems");
                Object builder = cls.getMethod("itemFromId", String.class).invoke(null, itemRef.substring(5));
                if (builder != null) return (ItemStack) builder.getClass().getMethod("build").invoke(builder);
            } else if (itemRef.startsWith("oraxen:") && oraxen) {
                Class<?> cls = Class.forName("io.th0rgal.oraxen.api.OraxenItems");
                Object builder = cls.getMethod("getItemById", String.class).invoke(null, itemRef.substring(7));
                if (builder != null) return (ItemStack) builder.getClass().getMethod("build").invoke(builder);
            } else if (itemRef.startsWith("ce:") && craftEngine) {
                Class<?> cls = Class.forName("net.momirealms.craftengine.bukkit.api.CraftEngineItems");
                for (Method m : cls.getMethods()) {
                    if (m.getName().equals("byId") && m.getParameterCount() == 1) {
                        Object item = m.invoke(null, itemRef.substring(3));
                        if (item != null) return (ItemStack) item.getClass().getMethod("buildItemStack").invoke(item);
                    }
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    public String getDetectedSummary() {
        StringBuilder sb = new StringBuilder();
        if (itemsAdder) sb.append("ItemsAdder ");
        if (nexo) sb.append("Nexo ");
        if (oraxen) sb.append("Oraxen ");
        if (craftEngine) sb.append("CraftEngine ");
        return sb.isEmpty() ? "Vanilla item_model only" : sb.toString().trim();
    }
}
