package dev.nexusdevs.nexusskywars.core.model;

public final class LootEntry {
    private String id;
    private String itemRef;
    private String serializedBytesBase64;
    private int minAmount;
    private int maxAmount;
    private double weight;
    private String essentialCategory; // NONE, WEAPON, BLOCKS, ARMOR, UTILITY

    public LootEntry(String id, String itemRef, String serializedBytesBase64,
                     int minAmount, int maxAmount, double weight, String essentialCategory) {
        this.id = id;
        this.itemRef = itemRef;
        this.serializedBytesBase64 = serializedBytesBase64;
        this.minAmount = Math.max(1, minAmount);
        this.maxAmount = Math.max(this.minAmount, maxAmount);
        this.weight = Math.max(0.1, weight);
        this.essentialCategory = essentialCategory == null ? "NONE" : essentialCategory.toUpperCase();
    }

    public String getId() { return id; }
    public String getItemRef() { return itemRef; }
    public void setItemRef(String itemRef) { this.itemRef = itemRef; }
    public String getSerializedBytesBase64() { return serializedBytesBase64; }
    public void setSerializedBytesBase64(String b64) { this.serializedBytesBase64 = b64; }
    public int getMinAmount() { return minAmount; }
    public void setMinAmount(int minAmount) { this.minAmount = Math.max(1, minAmount); }
    public int getMaxAmount() { return maxAmount; }
    public void setMaxAmount(int maxAmount) { this.maxAmount = Math.max(this.minAmount, maxAmount); }
    public double getWeight() { return weight; }
    public void setWeight(double weight) { this.weight = Math.max(0.1, weight); }
    public String getEssentialCategory() { return essentialCategory; }
    public void setEssentialCategory(String cat) { this.essentialCategory = cat == null ? "NONE" : cat.toUpperCase(); }
}
