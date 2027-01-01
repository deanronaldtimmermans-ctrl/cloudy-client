package net.cloudysmp.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

// hold a key to look around yourself while you keep walking the same way; scroll to zoom out or in
public final class Freelook {
    private static boolean active;
    private static float yaw, pitch;
    private static Object before;
    private static long changed;

    static int key() {
        try {
            int code = Integer.parseInt(Settings.get("freelook.key", "75")); // K
            return KeyState.real(code) ? code : 75;
        } catch (NumberFormatException e) {
            return 75;
        }
    }

    static String keyName(int code) {
        if ((code >= 65 && code <= 90) || (code >= 48 && code <= 57)) return String.valueOf((char) code);
        if (code >= 290 && code <= 314) return "F" + (code - 289);
        return switch (code) {
            case 32 -> "Space";
            case 96 -> "`";
            case 258 -> "Tab";
            case 280 -> "Caps Lock";
            case 340 -> "Left Shift";
            case 341 -> "Left Ctrl";
            case 342 -> "Left Alt";
            case 344 -> "Right Shift";
            case 345 -> "Right Ctrl";
            case 346 -> "Right Alt";
            default -> "Key " + code;
        };
    }

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            var p = mc.player;
            boolean want = p != null && mc.screen == null && Settings.on("Freelook")
                    && KeyState.down(key());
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

    static void draw(GuiGraphics g) {
        if (!active) return;
        var font = Minecraft.getInstance().font;
        String text = Opt.get("Freelook", "distance") + " blocks";
        int w = font.width(text) + 24, x = g.guiWidth() / 2 - w / 2, y = 24;
        Theme.box(g, x, y, w, 18, System.currentTimeMillis() - changed < 600 ? 0xF02A1F42 : 0xD0141020);
        Theme.box(g, x + 6, y + 6, 6, 6, Theme.light());
        g.drawString(font, text, x + 17, y + 5, 0xFFFFFFFF);
    }
}
