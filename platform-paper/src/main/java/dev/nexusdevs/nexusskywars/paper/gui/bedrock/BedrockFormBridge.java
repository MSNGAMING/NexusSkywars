package dev.nexusdevs.nexusskywars.paper.gui.bedrock;

import dev.nexusdevs.nexusskywars.api.model.GameModeType;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.lang.reflect.Method;
import java.util.UUID;

/**
 * Soft-depend bridge for Geyser/Floodgate Cumulus API.
 * Detects Bedrock clients without requiring Floodgate at runtime and renders native
 * touch-friendly SimpleForm menus plus mount-safe Victory Dance checks.
 */
public final class BedrockFormBridge {
    private final NexusSkywarsPlugin plugin;
    private final boolean floodgatePresent;

    public BedrockFormBridge(NexusSkywarsPlugin plugin) {
        this.plugin = plugin;
        this.floodgatePresent = Bukkit.getPluginManager().isPluginEnabled("floodgate");
    }

    public boolean isFloodgatePresent() {
        return floodgatePresent;
    }

    public boolean isBedrockPlayer(Player player) {
        if (!floodgatePresent || player == null) return false;
        try {
            Class<?> apiClass = Class.forName("org.geysermc.floodgate.api.FloodgateApi");
            Object api = apiClass.getMethod("getInstance").invoke(null);
            return (boolean) apiClass.getMethod("isFloodgatePlayer", UUID.class).invoke(api, player.getUniqueId());
        } catch (Throwable ex) {
            return false;
        }
    }

    public boolean openPlayForm(Player player) {
        if (!isBedrockPlayer(player)) return false;
        try {
            Class<?> apiClass = Class.forName("org.geysermc.floodgate.api.FloodgateApi");
            Object api = apiClass.getMethod("getInstance").invoke(null);

            Class<?> simpleFormClass = Class.forName("org.geysermc.cumulus.form.SimpleForm");
            Object builder = simpleFormClass.getMethod("builder").invoke(null);
            builder.getClass().getMethod("title", String.class).invoke(builder, "NexusSkywars");
            builder.getClass().getMethod("content", String.class).invoke(builder, "Choose a SkyWars mode to play:");

            GameModeType[] modes = {
                    GameModeType.SOLO_NORMAL,
                    GameModeType.SOLO_INSANE,
                    GameModeType.DOUBLES_INSANE,
                    GameModeType.RANKED_MINI,
                    GameModeType.LAB_TNT_MADNESS
            };
            Method buttonMethod = builder.getClass().getMethod("button", String.class);
            for (GameModeType m : modes) {
                buttonMethod.invoke(builder, m.getDisplayName());
            }

            // Wire validResultHandler via Consumer
            Class<?> respClass = Class.forName("org.geysermc.cumulus.response.SimpleFormResponse");
            java.util.function.Consumer<Object> handler = response -> {
                try {
                    int idx = (int) respClass.getMethod("clickedButtonId").invoke(response);
                    if (idx >= 0 && idx < modes.length) {
                        GameModeType chosen = modes[idx];
                        plugin.getScheduler().runForEntity(player,
                                () -> plugin.getMatchManager().joinQuickMatch(player, chosen));
                    }
                } catch (Throwable ignored) {}
            };
            builder.getClass().getMethod("validResultHandler", java.util.function.Consumer.class).invoke(builder, handler);
            Object form = builder.getClass().getMethod("build").invoke(builder);

            for (Method m : apiClass.getMethods()) {
                if (m.getName().equals("sendForm") && m.getParameterCount() == 2
                        && m.getParameterTypes()[0] == UUID.class) {
                    m.invoke(api, player.getUniqueId(), form);
                    return true;
                }
            }
        } catch (Throwable ignored) {}
        return false;
    }
}
