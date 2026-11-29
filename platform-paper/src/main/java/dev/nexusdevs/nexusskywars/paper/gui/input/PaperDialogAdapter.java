package dev.nexusdevs.nexusskywars.paper.gui.input;

import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.lang.reflect.Method;
import java.util.List;
import java.util.function.Consumer;

/**
 * Runtime-safe capability adapter for Paper 1.21.7-26.3 Native Dialog API.
 * Uses reflection against io.papermc.paper.dialog.Dialog so a single Java 21 JAR
 * compiles cleanly against 1.21.4 while unlocking modal Dialog forms on 1.21.7-26.3.
 */
public final class PaperDialogAdapter {
    private final NexusSkywarsPlugin plugin;

    public PaperDialogAdapter(NexusSkywarsPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isAvailable() {
        return plugin.getVersionSupport().supportsNativeDialogs();
    }

    /**
     * Attempts to display a Paper 1.21.7+ Native Dialog with a text field.
     * Returns true if displayed natively, false to trigger seamless chat fallback.
     */
    public boolean tryShowTextDialog(Player player, String title, String label, String initial, Consumer<String> onSubmit) {
        if (!isAvailable()) return false;
        try {
            Class<?> dialogClass = Class.forName("io.papermc.paper.dialog.Dialog");
            Class<?> dialogBaseClass = Class.forName("io.papermc.paper.registry.data.dialog.DialogBase");
            Class<?> dialogInputClass = Class.forName("io.papermc.paper.registry.data.dialog.input.DialogInput");
            Class<?> dialogTypeClass = Class.forName("io.papermc.paper.registry.data.dialog.type.DialogType");
            Class<?> actionButtonClass = Class.forName("io.papermc.paper.registry.data.dialog.ActionButton");
            Class<?> dialogActionClass = Class.forName("io.papermc.paper.registry.data.dialog.action.DialogAction");

            // Build TextDialogInput via DialogInput.text("value", Component).initial(initial).build()
            Method textBuilderMethod = dialogInputClass.getMethod("text", String.class, Component.class);
            Object inputBuilder = textBuilderMethod.invoke(null, "value", plugin.getTextEngine().parse(label));
            inputBuilder.getClass().getMethod("initial", String.class).invoke(inputBuilder, initial == null ? "" : initial);
            Object textInput = inputBuilder.getClass().getMethod("build").invoke(inputBuilder);

            // Build DialogBase
            Method baseBuilderMethod = dialogBaseClass.getMethod("builder", Component.class);
            Object baseBuilder = baseBuilderMethod.invoke(null, plugin.getTextEngine().parse(title));
            baseBuilder.getClass().getMethod("inputs", List.class).invoke(baseBuilder, List.of(textInput));
            Object dialogBase = baseBuilder.getClass().getMethod("build").invoke(baseBuilder);

            // Build DialogAction.customClick callback
            Class<?> callbackInterface = Class.forName("io.papermc.paper.registry.data.dialog.action.DialogActionCallback");
            Class<?> clickOptionsClass = Class.forName("net.kyori.adventure.text.event.ClickCallback$Options");
            Object options = clickOptionsClass.getMethod("defaults").invoke(null);

            Object proxyCallback = java.lang.reflect.Proxy.newProxyInstance(
                    callbackInterface.getClassLoader(),
                    new Class<?>[]{callbackInterface},
                    (proxy, method, args) -> {
                        if (method.getName().equals("accept") && args != null && args.length >= 1 && args[0] != null) {
                            Object responseView = args[0];
                            String val = (String) responseView.getClass().getMethod("getText", String.class)
                                    .invoke(responseView, "value");
                            if (val != null) {
                                plugin.getScheduler().runForEntity(player, () -> onSubmit.accept(val));
                            }
                        }
                        return null;
                    }
            );

            Method customClickMethod = dialogActionClass.getMethod("customClick", callbackInterface, clickOptionsClass);
            Object submitAction = customClickMethod.invoke(null, proxyCallback, options);

            Method btnBuilderMethod = actionButtonClass.getMethod("builder", Component.class);
            Object okBtnBuilder = btnBuilderMethod.invoke(null, plugin.getTextEngine().parse("<green>Save"));
            okBtnBuilder.getClass().getMethod("action", dialogActionClass).invoke(okBtnBuilder, submitAction);
            Object okBtn = okBtnBuilder.getClass().getMethod("build").invoke(okBtnBuilder);

            Object cancelBtnBuilder = btnBuilderMethod.invoke(null, plugin.getTextEngine().parse("<red>Cancel"));
            Object cancelBtn = cancelBtnBuilder.getClass().getMethod("build").invoke(cancelBtnBuilder);

            Method confirmMethod = dialogTypeClass.getMethod("confirmation", actionButtonClass, actionButtonClass);
            Object dialogType = confirmMethod.invoke(null, okBtn, cancelBtn);

            // Create Dialog via Dialog.create(factory -> factory.empty().base(...).type(...))
            Class<?> consumerClass = Consumer.class;
            Method createMethod = dialogClass.getMethod("create", consumerClass);
            Consumer<Object> factoryConsumer = factory -> {
                try {
                    Object empty = factory.getClass().getMethod("empty").invoke(factory);
                    empty.getClass().getMethod("base", dialogBaseClass).invoke(empty, dialogBase);
                    empty.getClass().getMethod("type", dialogTypeClass).invoke(empty, dialogType);
                } catch (Throwable ignored) {}
            };
            Object dialog = createMethod.invoke(null, factoryConsumer);

            // Audience#showDialog(DialogLike)
            for (Method m : player.getClass().getMethods()) {
                if (m.getName().equals("showDialog") && m.getParameterCount() == 1) {
                    m.invoke(player, dialog);
                    return true;
                }
            }
            return false;
        } catch (Throwable ex) {
            return false;
        }
    }
}
