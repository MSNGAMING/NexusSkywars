package dev.nexusdevs.nexusskywars.api.model;

public enum ChestTier {
    ISLAND("Island"),
    SEMI_MID("Semi-Mid"),
    CENTER("Center");

    private final String displayName;

    ChestTier(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
