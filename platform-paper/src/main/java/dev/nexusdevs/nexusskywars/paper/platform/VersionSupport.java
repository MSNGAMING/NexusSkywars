package dev.nexusdevs.nexusskywars.paper.platform;

import org.bukkit.Bukkit;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class VersionSupport {
    private static final Pattern VERSION_PATTERN = Pattern.compile("(\\d+)\\.(\\d+)(?:\\.(\\d+))?");

    private final int major;
    private final int minor;
    private final int patch;
    private final boolean folia;
    private final boolean purpur;
    private final boolean supportsItemModel;
    private final boolean supportsTooltipDisplay;
    private final boolean supportsNativeDialogs;
    private final boolean supportsTickWorldBorder;
    private final String rawVersion;

    public VersionSupport() {
        this.rawVersion = Bukkit.getMinecraftVersion();
        Matcher m = VERSION_PATTERN.matcher(rawVersion);
        if (m.find()) {
            this.major = Integer.parseInt(m.group(1));
            this.minor = Integer.parseInt(m.group(2));
            this.patch = m.group(3) != null ? Integer.parseInt(m.group(3)) : 0;
        } else {
            this.major = 1;
            this.minor = 21;
            this.patch = 0;
        }
        this.folia = hasClass("io.papermc.paper.threadedregions.RegionizedServer");
        this.purpur = hasClass("org.purpurmc.purpur.PurpurConfig");
        this.supportsItemModel = isAtLeast(1, 21, 4);
        this.supportsTooltipDisplay = isAtLeast(1, 21, 5);
        this.supportsNativeDialogs = isAtLeast(1, 21, 7) && hasClass("io.papermc.paper.dialog.Dialog");
        this.supportsTickWorldBorder = isAtLeast(1, 21, 11);
    }

    public boolean isAtLeast(int reqMajor, int reqMinor, int reqPatch) {
        if (this.major != reqMajor) return this.major > reqMajor;
        if (this.minor != reqMinor) return this.minor > reqMinor;
        return this.patch >= reqPatch;
    }

    public boolean isFolia() { return folia; }
    public boolean isPurpur() { return purpur; }
    public boolean supportsItemModel() { return supportsItemModel; }
    public boolean supportsTooltipDisplay() { return supportsTooltipDisplay; }
    public boolean supportsNativeDialogs() { return supportsNativeDialogs; }
    public boolean supportsTickWorldBorder() { return supportsTickWorldBorder; }
    public String getRawVersion() { return rawVersion; }
    public int getMajor() { return major; }
    public int getMinor() { return minor; }
    public int getPatch() { return patch; }

    public String getServerBrandSummary() {
        String brand = folia ? "Folia" : (purpur ? "Purpur" : "Paper");
        return brand + " " + rawVersion + " (Java " + Runtime.version().feature() + ")";
    }

    public static boolean hasClass(String fqcn) {
        try {
            Class.forName(fqcn);
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }
}
