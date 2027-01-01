package net.cloudysmp.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

/*
 * Turns the expensive video settings down and puts yours back when you switch it off.
 * Looked up by name, so a renamed setting is skipped and never stops the build.
 */
final class FpsBoost {
    private static final String[][] LOW = {{"particles", "MINIMAL"}, {"cloudStatus", "OFF"},
        {"entityShadows", "false"}, {"biomeBlendRadius", "0"}, {"entityDistanceScaling", "0.75"}};

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            boolean want = Settings.on("FPS Boost");
            if (want == Settings.get("fps.active", "no").equals("yes")) return;
            for (String[] option : LOW) change(mc, option[0], option[1], want);
            Settings.set("fps.active", want ? "yes" : "no");
        });
    }

    private static void change(Minecraft mc, String name, String low, boolean on) {
        try {
            Object option = mc.options.getClass().getMethod(name).invoke(mc.options);
            Object now = option.getClass().getMethod("get").invoke(option);
            String wanted = low;
            if (on) Settings.set("fps." + name, now instanceof Enum<?> e ? e.name() : String.valueOf(now));
            else wanted = Settings.get("fps." + name, null);
            if (wanted == null) return;
            Object value = null;
            if (now instanceof Enum<?> e) {
                for (Object kind : e.getDeclaringClass().getEnumConstants()) {
                    if (((Enum<?>) kind).name().equals(wanted)) value = kind;
                }
            } else if (now instanceof Boolean) value = Boolean.valueOf(wanted);
            else if (now instanceof Integer) value = Integer.valueOf(wanted);
            else if (now instanceof Double) value = Double.valueOf(wanted);
            if (value != null) option.getClass().getMethod("set", Object.class).invoke(option, value);
        } catch (ReflectiveOperationException | RuntimeException skipped) {
            skipped.printStackTrace();
        }
    }
}
