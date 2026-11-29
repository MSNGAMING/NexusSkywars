package dev.nexusdevs.nexusskywars.core.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class KitDefinition {
    private final String id;
    private String displayName;
    private String iconMaterial;
    private String customModelRef;
    private double price;
    private String permission;
    private String modeScope; // ALL, NORMAL, INSANE, RANKED
    private List<String> lore = new ArrayList<>();
    private Map<Integer, String> serializedSlotItems = new HashMap<>();

    public KitDefinition(String id, String displayName, String iconMaterial, double price, String permission, String modeScope) {
        this.id = id;
        this.displayName = displayName;
        this.iconMaterial = iconMaterial;
        this.price = price;
        this.permission = permission;
        this.modeScope = modeScope == null ? "ALL" : modeScope;
    }

    public String getId() { return id; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getIconMaterial() { return iconMaterial; }
    public void setIconMaterial(String iconMaterial) { this.iconMaterial = iconMaterial; }
    public String getCustomModelRef() { return customModelRef; }
    public void setCustomModelRef(String customModelRef) { this.customModelRef = customModelRef; }
    public double getPrice() { return price; }
    public void setPrice(double price) { this.price = Math.max(0, price); }
    public String getPermission() { return permission; }
    public void setPermission(String permission) { this.permission = permission; }
    public String getModeScope() { return modeScope; }
    public void setModeScope(String modeScope) { this.modeScope = modeScope; }
    public List<String> getLore() { return lore; }
    public void setLore(List<String> lore) { this.lore = new ArrayList<>(lore); }
    public Map<Integer, String> getSerializedSlotItems() { return serializedSlotItems; }
}
