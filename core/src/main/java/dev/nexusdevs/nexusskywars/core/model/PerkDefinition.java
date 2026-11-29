package dev.nexusdevs.nexusskywars.core.model;

import java.util.List;

public record PerkDefinition(
        String id,
        String displayName,
        String iconMaterial,
        int maxTier,
        double baseCost,
        double costMultiplier,
        double baseValue,
        double perTierStep,
        List<String> description
) {
    public double costForTier(int nextTier) {
        return Math.round(baseCost * Math.pow(costMultiplier, Math.max(0, nextTier - 1)));
    }

    public double valueAtTier(int tier) {
        if (tier <= 0) return 0.0;
        return baseValue + (tier - 1) * perTierStep;
    }
}
