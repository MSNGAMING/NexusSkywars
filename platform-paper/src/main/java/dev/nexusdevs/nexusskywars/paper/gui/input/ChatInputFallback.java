package dev.nexusdevs.nexusskywars.paper.gui.input;

import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Modern Paper AsyncChatEvent input capture (replaces deprecated Bukkit Conversation API)
 * used on 1.21.0-1.21.6 servers and whenever a player prefers quick chat entry.
 */
public final class ChatInputFallback implements Listener {
    private final NexusSkywarsPlugin plugin;
    private final Map<UUID, Consumer<String>> pending = new ConcurrentHashMap<>();

    public ChatInputFallback(NexusSkywarsPlugin plugin) {
        this.plugin = plugin;
    }

    public void prompt(Player player, String promptTitle, String currentValue, Consumer<String> onSubmit) {
        pending.put(player.getUniqueId(), onSubmit);
        player.closeInventory();
        plugin.getTextEngine().sendRaw(player,
                "<gradient:#38bdf8:#818cf8><bold>INPUT:</bold></gradient> <white>" + promptTitle +
                        " <gray>(current: <yellow>" + (currentValue == null ? "" : currentValue) +
                        "<gray>) — type value in chat or <red>cancel<gray>.");
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        Consumer<String> callback = pending.remove(id);
        if (callback == null) return;

        event.setCancelled(true);
        String text = plugin.getTextEngine().toPlain(event.message()).trim();
        if (text.equalsIgnoreCase("cancel")) {
            plugin.getScheduler().runForEntity(event.getPlayer(),
                    () -> plugin.getTextEngine().send(event.getPlayer(), "input-cancelled"));
            return;
        }
        plugin.getScheduler().runForEntity(event.getPlayer(), () -> callback.accept(text));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        pending.remove(event.getPlayer().getUniqueId());
    }
}
