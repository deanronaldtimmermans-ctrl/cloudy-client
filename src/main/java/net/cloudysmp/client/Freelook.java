package net.cloudysmp.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

// hold a key to look around yourself while you keep walking the same way; scroll to zoom out or in
public final class Freelook {
    private static boolean active;
    private static float yaw, pitch;
    private static Object before;
    private static long changed;

    static int key() {
        try {
            return Integer.parseInt(Settings.get("freelook.key", "25")); // V
        } catch (NumberFormatException e) {
            return 25;
        }
    }

    static String keyName(int code) {
        if (code >= 4 && code <= 29) return String.valueOf((char) ('A' + code - 4));
        if (code >= 30 && code <= 38) return String.valueOf(code - 29);
        if (code >= 58 && code <= 69) return "F" + (code - 57);
        return switch (code) {
            case 39 -> "0";
            case 43 -> "Tab";
            case 44 -> "Space";
            case 53 -> "`";
            case 57 -> "Caps Lock";
            case 224 -> "Left Ctrl";
            case 225 -> "Left Shift";
            case 226 -> "Left Alt";
            case 228 -> "Right Ctrl";
            case 229 -> "Right Shift";
            case 230 -> "Right Alt";
            default -> "Key " + code;
        };
    }

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            var p = mc.player;
            boolean want = p != null && mc.gui.screen() == null && Settings.on("Freelook")
                    && InputConstants.isKeyDown(key());
            if (want == active) return;
            if (want) {
                yaw = p.getViewYRot(1.0F);
                pitch = p.getViewXRot(1.0F);
                before = mc.options.getCameraType();
                camera(mc, "THIRD_PERSON_BACK");
            } else if (before != null) {
                camera(mc, ((Enum<?>) before).name());
            }
            active = want;
        });
    }

    // looked up by name, so it can never stop the build
    private static void camera(Minecraft mc, String wanted) {
        try {
            Class<?> type = ((Enum<?>) before).getDeclaringClass();
            for (Object kind : type.getEnumConstants()) {
                if (((Enum<?>) kind).name().equals(wanted)) {
                    mc.options.getClass().getMethod("setCameraType", type).invoke(mc.options, kind);
                    return;
                }
            }
        } catch (ReflectiveOperationException missing) {
            missing.printStackTrace();
        }
    }

    // mouse movement turns the camera instead of you
    public static boolean turn(double x, double y) {
        if (!active) return false;
        yaw += (float) (x * 0.15);
        pitch = (float) Math.max(-90, Math.min(90, pitch + y * 0.15));
        return true;
    }

    public static float yaw(float normal) {
        return active ? yaw : normal;
    }

    public static float pitch(float normal) {
        return active ? pitch : normal;
    }

    public static float distance(float normal) {
        return active ? Opt.get("Freelook", "distance") : normal;
    }

    // the mouse wheel changes how far away the camera is
    public static boolean scroll(double amount) {
        if (!active || amount == 0) return false;
        int next = Opt.get("Freelook", "distance") - (int) Math.signum(amount);
        Settings.set("o.Freelook.distance", String.valueOf(Math.max(2, Math.min(40, next))));
        changed = System.currentTimeMillis();
        return true;
    }

    static void draw(GuiGraphicsExtractor g) {
        if (!active) return;
        var font = Minecraft.getInstance().font;
        String text = Opt.get("Freelook", "distance") + " blocks";
        int w = font.width(text) + 24, x = g.guiWidth() / 2 - w / 2, y = 24;
        Theme.box(g, x, y, w, 18, System.currentTimeMillis() - changed < 600 ? 0xF02A1F42 : 0xD0141020);
        Theme.box(g, x + 6, y + 6, 6, 6, Theme.light());
        g.text(font, text, x + 17, y + 5, 0xFFFFFFFF);
    }
}
