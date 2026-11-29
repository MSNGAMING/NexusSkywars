package dev.nexusdevs.nexusskywars.paper.platform;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class TextEngine {
    private final MiniMessage miniMessage = MiniMessage.miniMessage();
    private final PlainTextComponentSerializer plain = PlainTextComponentSerializer.plainText();
    private final Map<String, Map<String, String>> localeBundles = new ConcurrentHashMap<>();
    private volatile String defaultLocale = "en_US";

    public void setDefaultLocale(String locale) {
        this.defaultLocale = locale == null ? "en_US" : locale;
    }

    public void loadBundle(String localeKey, YamlConfiguration yaml) {
        Map<String, String> entries = new ConcurrentHashMap<>();
        for (String key : yaml.getKeys(true)) {
            if (yaml.isString(key)) {
                entries.put(key, yaml.getString(key, ""));
            }
        }
        localeBundles.put(localeKey.toLowerCase(Locale.ROOT), entries);
    }

    public String raw(String key, Locale viewerLocale) {
        String defaultKey = defaultLocale.toLowerCase(Locale.ROOT);
        Map<String, String> defaultBundle = localeBundles.getOrDefault(defaultKey, Map.of());
        if (viewerLocale == null) {
            return defaultBundle.getOrDefault(key, key);
        }
        String locKey = viewerLocale.toString().toLowerCase(Locale.ROOT);
        Map<String, String> bundle = localeBundles.get(locKey);
        if (bundle == null) {
            String langKey = viewerLocale.getLanguage().toLowerCase(Locale.ROOT);
            bundle = localeBundles.get(langKey);
            if (bundle == null) {
                for (Map.Entry<String, Map<String, String>> entry : localeBundles.entrySet()) {
                    if (entry.getKey().startsWith(langKey + "_")) {
                        bundle = entry.getValue();
                        break;
                    }
                }
            }
        }
        if (bundle != null && bundle.containsKey(key)) {
            return bundle.get(key);
        }
        return defaultBundle.getOrDefault(key, key);
    }

    public Component parse(String miniMessageText) {
        if (miniMessageText == null || miniMessageText.isEmpty()) {
            return Component.empty();
        }
        return miniMessage.deserialize(miniMessageText);
    }

    public Component parseItemText(String miniMessageText) {
        return parse(miniMessageText).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public List<Component> parseItemLore(List<String> lines, Map<String, String> placeholders) {
        List<Component> result = new ArrayList<>(lines.size());
        for (String line : lines) {
            result.add(parseItemText(applyPlaceholders(line, placeholders)));
        }
        return result;
    }

    public String applyPlaceholders(String input, Map<String, String> placeholders) {
        if (input == null || placeholders == null || placeholders.isEmpty()) return input;
        String out = input;
        for (Map.Entry<String, String> e : placeholders.entrySet()) {
            String val = e.getValue() == null ? "" : e.getValue();
            out = out.replace("{" + e.getKey() + "}", val);
        }
        return out;
    }

    public Component message(String key, CommandSender recipient, Map<String, String> placeholders) {
        Locale loc = (recipient instanceof Player p) ? p.locale() : Locale.US;
        String prefix = raw("prefix", loc);
        String body = applyPlaceholders(raw(key, loc), placeholders);
        return parse(prefix + body);
    }

    public void send(CommandSender recipient, String key, Map<String, String> placeholders) {
        recipient.sendMessage(message(key, recipient, placeholders));
    }

    public void send(CommandSender recipient, String key) {
        send(recipient, key, Map.of());
    }

    public void sendRaw(CommandSender recipient, String miniMessageText) {
        recipient.sendMessage(parse(miniMessageText));
    }

    public String toPlain(Component component) {
        return plain.serialize(component);
    }
}
