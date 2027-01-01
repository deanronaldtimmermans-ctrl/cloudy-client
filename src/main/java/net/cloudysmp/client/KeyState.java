package net.cloudysmp.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;

// is a key held right now? (GLFW key codes)
final class KeyState {
    static boolean down(int code) {
        return InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), code);
    }

    // only codes the keyboard library knows; asking for others fills the log with errors
    static boolean real(int c) {
        return c == 32 || c == 39 || (c >= 44 && c <= 57) || c == 59 || c == 61 || (c >= 65 && c <= 93) || c == 96
                || (c >= 256 && c <= 269) || (c >= 280 && c <= 284) || (c >= 290 && c <= 314)
                || (c >= 320 && c <= 336) || (c >= 340 && c <= 348);
    }
}
