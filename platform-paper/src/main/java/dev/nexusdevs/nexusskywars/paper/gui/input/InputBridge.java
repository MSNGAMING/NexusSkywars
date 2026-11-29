package dev.nexusdevs.nexusskywars.paper.gui.input;

import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import org.bukkit.entity.Player;

import java.util.function.Consumer;

/**
 * Unified input prompt layer: displays Paper 1.21.7+ Native Dialogs when available,
 * and seamlessly falls back to AsyncChatEvent capture on 1.21.0-1.21.6 or Bedrock.
 */
public final class InputBridge {
    private final NexusSkywarsPlugin plugin;
    private final PaperDialogAdapter dialogAdapter;
    private final ChatInputFallback chatFallback;

    public InputBridge(NexusSkywarsPlugin plugin, ChatInputFallback chatFallback) {
        this.plugin = plugin;
        this.dialogAdapter = new PaperDialogAdapter(plugin);
        this.chatFallback = chatFallback;
    }

    public void promptText(Player player, String title, String label, String currentValue, Consumer<String> onSubmit) {
        if (!plugin.getBedrockFormBridge().isBedrockPlayer(player)
                && dialogAdapter.tryShowTextDialog(player, title, label, currentValue, onSubmit)) {
            return;
        }
        chatFallback.prompt(player, title + " - " + label, currentValue, onSubmit);
    }

    public boolean isNativeDialogsActive() {
        return dialogAdapter.isAvailable();
    }
}
