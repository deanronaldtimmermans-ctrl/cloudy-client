package net.cloudysmp.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

public class CloudyClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Settings.load();
        KeyMapping open = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.cloudyclient.menu", InputConstants.Type.KEYBOARD, InputConstants.KEY_U,
                KeyMapping.Category.MISC));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player != null) {
                double dx = mc.player.getX() - mc.player.xo, dz = mc.player.getZ() - mc.player.zo;
                double step = Math.sqrt(dx * dx + dz * dz);
                if (step < 10) walked += step;
            }
            while (open.consumeClick()) {
                if (mc.gui.screen() == null) mc.gui.setScreen(new MenuScreen());
            }
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(Cosmetics::render);
        KeyMapping earlier = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.cloudyclient.lyrics_back", InputConstants.Type.KEYBOARD, InputConstants.KEY_LEFT,
                KeyMapping.Category.MISC));
        KeyMapping later = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.cloudyclient.lyrics_forward", InputConstants.Type.KEYBOARD, InputConstants.KEY_RIGHT,
                KeyMapping.Category.MISC));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (earlier.consumeClick()) Spotify.shift(-2000);
            while (later.consumeClick()) Spotify.shift(2000);
        });
        Spotify.start();
        KeyMapping zoom = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.cloudyclient.zoom", InputConstants.Type.KEYBOARD, InputConstants.KEY_C,
                KeyMapping.Category.MISC));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> world(mc, zoom.isDown()));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("cloudyclient", "hud"),
                (graphics, delta) -> drawHud(graphics));
    }

    private static final long STARTED = System.currentTimeMillis();
    private static double topSpeed;
    private static double walked;

    private static void drawHud(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.gui.hud.isHidden()) return;
        boolean hide = Settings.on("Anti-Leak");
        List<String> lines = new ArrayList<>();
        var level = mc.level;
        long now = System.currentTimeMillis();
        int w = g.guiWidth(), h = g.guiHeight();
        effects(g, w, h, now);

        double dx = p.getX() - p.xo, dz = p.getZ() - p.zo;
        double speed = Math.sqrt(dx * dx + dz * dz) * 20;
        if (speed < 200) topSpeed = Math.max(topSpeed, speed);

        if (on("BlxnK Watermark")) lines.add("BlxnK Client");
        if (on("FPS Counter")) lines.add("FPS " + mc.getFps());
        if (on("Ping") && mc.getConnection() != null) {
            var info = mc.getConnection().getPlayerInfo(p.getUUID());
            if (info != null) lines.add("Ping " + info.getLatency() + " ms");
        }
        if (on("Coordinates")) lines.add(hide ? "XYZ hidden" : "XYZ " + p.getBlockX() + " " + p.getBlockY() + " " + p.getBlockZ());
        if (on("Nether Coordinates")) {
            boolean nether = level.dimension() == Level.NETHER;
            int nx = nether ? p.getBlockX() * 8 : p.getBlockX() / 8;
            int nz = nether ? p.getBlockZ() * 8 : p.getBlockZ() / 8;
            lines.add(hide ? "Portal XZ hidden" : (nether ? "Overworld " : "Nether ") + nx + " " + nz);
        }
        if (on("Chunk Position")) lines.add(hide ? "Chunk hidden" : "Chunk " + (p.getBlockX() >> 4) + " " + (p.getBlockZ() >> 4));
        if (on("Direction")) lines.add("Facing " + p.getDirection().getName());
        if (on("Dimension")) lines.add(level.dimension() == Level.NETHER ? "Nether" : level.dimension() == Level.END ? "The End" : "Overworld");
        if (on("Light Level")) lines.add("Light " + level.getMaxLocalRawBrightness(p.blockPosition()));
        if (on("Players Online") && mc.getConnection() != null) lines.add("Online " + mc.getConnection().getOnlinePlayers().size());
        if (on("Clock")) lines.add(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")));
        long minutes = (now - STARTED) / 60000;
        if (on("Play Time")) lines.add("Playing " + (minutes / 60) + "h " + (minutes % 60) + "m");
        if (on("World Day")) lines.add("Day " + level.getGameTime() / 24000);
        if (on("Speed Meter")) lines.add(String.format("Speed %.1f b/s", speed));
        if (on("Top Speed")) lines.add(String.format("Top %.1f b/s", topSpeed));
        if (on("Distance Walked")) lines.add("Walked " + (int) walked + " blocks");
        if (on("Memory Usage")) {
            Runtime r = Runtime.getRuntime();
            lines.add("RAM " + (r.totalMemory() - r.freeMemory()) / 1048576 + " MB");
        }
        if (on("Hunger and Saturation")) lines.add(String.format("Food %d  Saturation %.1f",
                p.getFoodData().getFoodLevel(), p.getFoodData().getSaturationLevel()));
        if (on("Health Number")) lines.add(String.format("Health %.1f", p.getHealth() + p.getAbsorptionAmount()));
        if (on("Armor Points")) lines.add("Armor " + p.getArmorValue());
        if (on("XP Level")) lines.add("Level " + p.experienceLevel);
        if (on("Attack Cooldown")) lines.add("Attack " + (int) (p.getAttackStrengthScale(0.0F) * 100) + "%");
        if (on("Air Supply")) lines.add("Air " + Math.max(0, p.getAirSupply() * 100 / p.getMaxAirSupply()) + "%");
        if (on("Fall Distance")) lines.add(String.format("Fall %.1f", (double) p.fallDistance));
        if (on("Movement State")) lines.add(p.isFallFlying() ? "Gliding" : p.isSprinting() ? "Sprinting" : p.isShiftKeyDown() ? "Sneaking" : "Walking");

        int empty = 0;
        for (int i = 0; i < 36; i++) if (p.getInventory().getItem(i).isEmpty()) empty++;
        if (on("Empty Slots")) lines.add("Empty slots " + empty);
        if (on("Selected Slot")) lines.add("Slot " + (p.getInventory().getSelectedSlot() + 1));
        ItemStack held = p.getMainHandItem();
        ItemStack off = p.getOffhandItem();
        if (on("Held Item Name") && !held.isEmpty()) lines.add(held.getHoverName().getString());
        if (on("Offhand Item Name") && !off.isEmpty()) lines.add("Offhand: " + off.getHoverName().getString());

        count(lines, p, "Totem Count", "Totems", Items.TOTEM_OF_UNDYING);
        count(lines, p, "Crystal Count", "Crystals", Items.END_CRYSTAL);
        count(lines, p, "Obsidian Count", "Obsidian", Items.OBSIDIAN);
        count(lines, p, "Pearl Count", "Pearls", Items.ENDER_PEARL);
        count(lines, p, "XP Bottle Count", "XP Bottles", Items.EXPERIENCE_BOTTLE);
        count(lines, p, "Gapple Count", "Gapples", Items.GOLDEN_APPLE);
        count(lines, p, "Anchor Count", "Anchors", Items.RESPAWN_ANCHOR);
        count(lines, p, "Glowstone Count", "Glowstone", Items.GLOWSTONE);
        count(lines, p, "Arrow Count", "Arrows", Items.ARROW);
        count(lines, p, "God Apple Count", "God Apples", Items.ENCHANTED_GOLDEN_APPLE);
        count(lines, p, "Cobweb Count", "Cobwebs", Items.COBWEB);
        count(lines, p, "Ender Chest Count", "Ender Chests", Items.ENDER_CHEST);
        count(lines, p, "Shield Count", "Shields", Items.SHIELD);
        count(lines, p, "Elytra Count", "Elytras", Items.ELYTRA);
        count(lines, p, "Rocket Count", "Rockets", Items.FIREWORK_ROCKET);
        count(lines, p, "Wind Charge Count", "Wind Charges", Items.WIND_CHARGE);
        count(lines, p, "Mace Count", "Maces", Items.MACE);
        count(lines, p, "Chorus Count", "Chorus", Items.CHORUS_FRUIT);
        count(lines, p, "Golden Carrot Count", "Gold Carrots", Items.GOLDEN_CARROT);
        count(lines, p, "Steak Count", "Steak", Items.COOKED_BEEF);
        count(lines, p, "Potion Count", "Potions", Items.POTION);
        count(lines, p, "Splash Potion Count", "Splash Potions", Items.SPLASH_POTION);
        count(lines, p, "Water Bucket Count", "Water", Items.WATER_BUCKET);
        count(lines, p, "Lava Bucket Count", "Lava", Items.LAVA_BUCKET);
        count(lines, p, "TNT Count", "TNT", Items.TNT);
        count(lines, p, "Diamond Count", "Diamonds", Items.DIAMOND);
        count(lines, p, "Netherite Count", "Netherite", Items.NETHERITE_INGOT);
        count(lines, p, "Emerald Count", "Emeralds", Items.EMERALD);
        count(lines, p, "Iron Count", "Iron", Items.IRON_INGOT);
        count(lines, p, "Gold Count", "Gold", Items.GOLD_INGOT);
        count(lines, p, "Torch Count", "Torches", Items.TORCH);

        boolean lowArmor = false;
        String[] names = {"Helmet", "Chest", "Legs", "Boots"};
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < 4; i++) {
            ItemStack stack = p.getItemBySlot(slots[i]);
            if (!stack.isDamageableItem()) continue;
            int left = percent(stack);
            if (left < 20) lowArmor = true;
            if (on("Armor Status")) lines.add(names[i] + " " + left + "%");
        }
        if (on("Held Item Durability") && held.isDamageableItem()) lines.add("Held " + percent(held) + "%");
        if (on("Offhand Durability") && off.isDamageableItem()) lines.add("Offhand " + percent(off) + "%");

        int color = on("Rainbow Text") ? 0xFF000000 | java.awt.Color.HSBtoRGB((now % 3000) / 3000.0F, 0.6F, 1.0F)
                : on("Purple Text") ? 0xFFB57BFF : on("Blue Text") ? 0xFF5CC8FF
                : on("Green Text") ? 0xFF6BFF7A : on("Yellow Text") ? 0xFFFFE14D : 0xFFFFFFFF;
        int first = 6;
        if (on("Server Address") && mc.getCurrentServer() != null) {
            String ip = hide ? "Server hidden" : mc.getCurrentServer().ip;
            int boxWidth = 36 + mc.font.width(ip);
            int bx = on("HUD On Right") ? w - 6 - boxWidth : 6;
            if (!on("No HUD Background")) g.fill(bx - 3, 3, bx + boxWidth + 3, 33, 0x90000000);
            ServerIcon.draw(g, mc.font, bx, 6, hide);
            g.text(mc.font, ip, bx + 30, 14, 0xFFFFFFFF);
            first = 38;
        }
        Spotify.draw(g, mc.font, w, h);
        if (on("Armor HUD")) armorHud(g, mc, p, w, h);
        // second column when the list gets too tall
        int perColumn = Math.max(1, (h - first - 6) / 11);
        for (int i = 0; i < lines.size(); i++) {
            String text = lines.get(i);
            int column = i / perColumn;
            int x = on("HUD On Right") ? w - 6 - mc.font.width(text) - column * 110 : 6 + column * 110;
            int y = first + (i % perColumn) * 11;
            if (!on("No HUD Background")) g.fill(x - 3, y - 2, x + 3 + mc.font.width(text), y + 9, 0x90000000);
            g.text(mc.font, text, x, y, color);
        }

        List<String> warnings = new ArrayList<>();
        if (on("Low Armor Warning") && lowArmor) warnings.add("LOW ARMOR");
        if (on("Low Health Warning") && p.getHealth() <= 8) warnings.add("LOW HEALTH");
        if (on("Low Food Warning") && p.getFoodData().getFoodLevel() <= 6) warnings.add("EAT SOMETHING");
        if (on("No Totem Warning") && !off.is(Items.TOTEM_OF_UNDYING)) warnings.add("NO TOTEM IN OFFHAND");
        if (on("Void Warning") && level.dimension() == Level.END && p.getY() < 20) warnings.add("VOID BELOW");
        if (on("Break Reminder") && minutes >= 60 && minutes % 60 < 1) warnings.add("Time for a short break");
        int wy = h / 2 + 14;
        for (String text : warnings) {
            g.text(mc.font, text, w / 2 - mc.font.width(text) / 2, wy, 0xFFFF7744);
            wy += 11;
        }

        crosshair(g, w / 2, h / 2);

        if (on("Keystrokes")) {
            int x = on("HUD On Right") ? 6 : w - 68, top = 6;
            key(g, mc, "W", x + 21, top, 20, mc.options.keyUp.isDown());
            key(g, mc, "A", x, top + 21, 20, mc.options.keyLeft.isDown());
            key(g, mc, "S", x + 21, top + 21, 20, mc.options.keyDown.isDown());
            key(g, mc, "D", x + 42, top + 21, 20, mc.options.keyRight.isDown());
            key(g, mc, "LMB", x, top + 42, 30, mc.options.keyAttack.isDown());
            key(g, mc, "RMB", x + 32, top + 42, 30, mc.options.keyUse.isDown());
            key(g, mc, "SPACE", x, top + 63, 62, mc.options.keyJump.isDown());
        }
    }

    private static Integer normalFov;
    private static Boolean normalBobbing;
    private static Float normalRain;

    private static void world(Minecraft mc, boolean zoomKey) {
        boolean zooming = on("Zoom") && zoomKey && mc.gui.screen() == null;
        if (zooming && normalFov == null) {
            normalFov = mc.options.fov().get();
            mc.options.fov().set(30);
        } else if (!zooming && normalFov != null) {
            mc.options.fov().set(normalFov);
            normalFov = null;
        }

        if (on("No View Bobbing") && normalBobbing == null) {
            normalBobbing = mc.options.bobView().get();
            mc.options.bobView().set(false);
        } else if (!on("No View Bobbing") && normalBobbing != null) {
            mc.options.bobView().set(normalBobbing);
            normalBobbing = null;
        }

        if (mc.level == null) {
            normalRain = null;
            return;
        }
        if (on("World Rain") || on("No Rain")) {
            if (normalRain == null) normalRain = mc.level.getRainLevel(1.0F);
            mc.level.setRainLevel(on("No Rain") ? 0.0F : 1.0F);
        } else if (normalRain != null) {
            mc.level.setRainLevel(normalRain);
            normalRain = null;
        }
    }

    private static void armorHud(GuiGraphicsExtractor g, Minecraft mc, LocalPlayer p, int w, int h) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        int y = h / 2 - 40;
        for (EquipmentSlot slot : slots) {
            ItemStack stack = p.getItemBySlot(slot);
            if (stack.isEmpty()) continue;
            if (!on("No HUD Background")) g.fill(w - 52, y - 1, w - 2, y + 18, 0x90000000);
            g.item(stack, w - 20, y);
            if (stack.isDamageableItem()) {
                int left = percent(stack);
                String text = left + "%";
                int color = left > 50 ? 0xFF6BFF7A : left > 20 ? 0xFFFFE14D : 0xFFFF5555;
                g.text(mc.font, text, w - 23 - mc.font.width(text), y + 5, color);
            }
            y += 20;
        }
    }

    private static boolean on(String name) {
        return Settings.on(name);
    }

    private static void effects(GuiGraphicsExtractor g, int w, int h, long now) {
        if (on("Purple Tint")) g.fill(0, 0, w, h, 0x22A040FF);
        if (on("Blue Tint")) g.fill(0, 0, w, h, 0x222080FF);
        if (on("Warm Tint")) g.fill(0, 0, w, h, 0x1EFF9020);
        if (on("Night Tint")) g.fill(0, 0, w, h, 0x55000025);
        if (on("Rain Overlay")) particles(g, w, h, now, 90, 0x80BCD8FF, 1, 7, 0.35, 0);
        if (on("Snow Overlay")) particles(g, w, h, now, 70, 0xC0FFFFFF, 2, 2, 0.03, 8);
        if (on("Falling Leaves")) particles(g, w, h, now, 25, 0xC0D9822B, 3, 2, 0.025, 20);
        if (on("Confetti")) {
            particles(g, w, h, now, 20, 0xC0FF5C8A, 2, 3, 0.05, 6);
            particles(g, w, h, now + 7000, 20, 0xC05CC8FF, 3, 2, 0.06, 6);
        }
        if (on("Fireflies")) {
            for (int i = 0; i < 18; i++) {
                int x = (int) (w / 2.0 + Math.sin(now / 1900.0 + i * 3) * w * 0.45);
                int y = (int) (h * 0.6 + Math.cos(now / 1500.0 + i * 5) * h * 0.3);
                g.fill(x, y, x + 2, y + 2, 0xD0D8FF6A);
            }
        }
        if (on("Cinematic Bars")) {
            g.fill(0, 0, w, h / 12, 0xFF000000);
            g.fill(0, h - h / 12, w, h, 0xFF000000);
        }
        if (on("Screen Frame")) {
            g.fill(0, 0, w, 2, 0xFFA46BFF);
            g.fill(0, h - 2, w, h, 0xFFA46BFF);
            g.fill(0, 0, 2, h, 0xFF4DB8FF);
            g.fill(w - 2, 0, w, h, 0xFF4DB8FF);
        }
    }

    private static void particles(GuiGraphicsExtractor g, int w, int h, long now, int amount,
            int color, int sizeX, int sizeY, double fall, int sway) {
        for (int i = 0; i < amount; i++) {
            int x = Math.floorMod(i * 97 + (int) (Math.sin(now / 500.0 + i) * sway), w);
            int y = (int) ((i * 53L + (long) (now * fall)) % h);
            g.fill(x, y, x + sizeX, y + sizeY, color);
        }
    }

    // drawn on top of the normal crosshair
    private static void crosshair(GuiGraphicsExtractor g, int x, int y) {
        int color = on("Green Crosshair") ? 0xFF40FF60 : on("Purple Crosshair") ? 0xFFA46BFF
                : on("Red Crosshair") ? 0xFFFF4040 : 0xFFFFFFFF;
        boolean colored = color != 0xFFFFFFFF;
        if (on("Dot Crosshair")) g.fill(x - 1, y - 1, x + 1, y + 1, color);
        if (on("Plus Crosshair") || (colored && !on("Dot Crosshair") && !on("Box Crosshair") && !on("Big Crosshair"))) {
            g.fill(x - 5, y, x + 6, y + 1, color);
            g.fill(x, y - 5, x + 1, y + 6, color);
        }
        if (on("Box Crosshair")) {
            g.fill(x - 4, y - 4, x + 5, y - 3, color);
            g.fill(x - 4, y + 4, x + 5, y + 5, color);
            g.fill(x - 4, y - 3, x - 3, y + 4, color);
            g.fill(x + 4, y - 3, x + 5, y + 4, color);
        }
        if (on("Big Crosshair")) {
            g.fill(x - 12, y, x - 3, y + 1, color);
            g.fill(x + 4, y, x + 13, y + 1, color);
            g.fill(x, y - 12, x + 1, y - 3, color);
            g.fill(x, y + 4, x + 1, y + 13, color);
        }
    }

    private static int percent(ItemStack stack) {
        return 100 * (stack.getMaxDamage() - stack.getDamageValue()) / stack.getMaxDamage();
    }

    private static void count(List<String> lines, LocalPlayer p, String setting, String label, Item item) {
        if (!Settings.on(setting)) return;
        int total = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack stack = p.getInventory().getItem(i);
            if (stack.is(item)) total += stack.getCount();
        }
        lines.add(label + " " + total);
    }

    private static void key(GuiGraphicsExtractor g, Minecraft mc, String label, int x, int y, int w, boolean down) {
        g.fill(x, y, x + w, y + 20, down ? 0xC0A46BFF : 0x90000000);
        g.text(mc.font, label, x + (w - mc.font.width(label)) / 2, y + 6, 0xFFFFFFFF);
    }
}
