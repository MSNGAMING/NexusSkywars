package dev.nexusdevs.nexusskywars.core.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Editable, serializable menu blueprint shared across Java Inventories,
 * Paper Native Dialogs, and Bedrock Cumulus forms.
 */
public final class MenuBlueprint {
    private final String id;
    private String title;
    private int rows;
    private String fillMaterial;
    private final Map<Integer, SlotSpec> slots = new HashMap<>();

    public MenuBlueprint(String id, String title, int rows, String fillMaterial) {
        this.id = id;
        this.title = title;
        this.rows = Math.max(1, Math.min(6, rows));
        this.fillMaterial = fillMaterial;
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public int getRows() { return rows; }
    public void setRows(int rows) { this.rows = Math.max(1, Math.min(6, rows)); }
    public String getFillMaterial() { return fillMaterial; }
    public void setFillMaterial(String fillMaterial) { this.fillMaterial = fillMaterial; }
    public Map<Integer, SlotSpec> getSlots() { return slots; }

    public static final class SlotSpec {
        private String itemRef;
        private String displayName;
        private List<String> lore;
        private String action;
        private String permission;
        private String sound;
        private boolean glow;
        private String itemModel;
        private Integer customModelData;

        public SlotSpec(String itemRef, String displayName, List<String> lore, String action,
                        String permission, String sound, boolean glow, String itemModel, Integer customModelData) {
            this.itemRef = itemRef;
            this.displayName = displayName;
            this.lore = lore == null ? new ArrayList<>() : new ArrayList<>(lore);
            this.action = action == null ? "NONE" : action;
            this.permission = permission;
            this.sound = sound;
            this.glow = glow;
            this.itemModel = itemModel;
            this.customModelData = customModelData;
        }

        public String getItemRef() { return itemRef; }
        public void setItemRef(String itemRef) { this.itemRef = itemRef; }
        public String getDisplayName() { return displayName; }
        public void setDisplayName(String displayName) { this.displayName = displayName; }
        public List<String> getLore() { return lore; }
        public void setLore(List<String> lore) { this.lore = new ArrayList<>(lore); }
        public String getAction() { return action; }
        public void setAction(String action) { this.action = action; }
        public String getPermission() { return permission; }
        public void setPermission(String permission) { this.permission = permission; }
        public String getSound() { return sound; }
        public void setSound(String sound) { this.sound = sound; }
        public boolean isGlow() { return glow; }
        public void setGlow(boolean glow) { this.glow = glow; }
        public String getItemModel() { return itemModel; }
        public void setItemModel(String itemModel) { this.itemModel = itemModel; }
        public Integer getCustomModelData() { return customModelData; }
        public void setCustomModelData(Integer customModelData) { this.customModelData = customModelData; }
    }
}
