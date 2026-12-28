package net.cloudysmp.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

public class CloudyClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Settings.load();
        KeyMapping open = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.cloudyclient.menu", InputConstants.Type.KEYBOARD, InputConstants.KEY_U,
                KeyMapping.Category.MISC));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (open.consumeClick()) {
                if (mc.gui.screen() == null) mc.gui.setScreen(new MenuScreen());
            }
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("cloudyclient", "hud"),
                (graphics, delta) -> drawHud(graphics));
    }

    private static void drawHud(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gui.hud.isHidden()) return;
        boolean hide = Settings.on("Anti-Leak");
        int y = 6;
        if (Settings.on("FPS Counter")) y = line(g, mc, "FPS " + mc.getFps(), y);
        if (Settings.on("Coordinates")) {
            y = line(g, mc, hide ? "XYZ hidden" : String.format("XYZ %d %d %d",
                    mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ()), y);
        }
        if (Settings.on("Server Address") && mc.getCurrentServer() != null) {
            line(g, mc, hide ? "IP hidden" : mc.getCurrentServer().ip, y);
        }
    }

    private static int line(GuiGraphicsExtractor g, Minecraft mc, String text, int y) {
        g.text(mc.font, text, 6, y, 0xFFFFFFFF);
        return y + 11;
    }
}
