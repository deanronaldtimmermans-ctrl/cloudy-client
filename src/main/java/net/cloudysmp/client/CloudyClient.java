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
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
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
        KillFx.register();
        JumpCircle.register();
        AnchorShake.register();
        Swords.register();
        Trail.register();
        Nametags.register();
        Freelook.register();
        FpsBoost.register();
        LevelRenderEvents.COLLECT_SUBMITS.register(AnchorShake::render);
        InventoryStyle.register();
        FastMouse.register();
        StrongBlur.register();
        HudElementRegistry.replaceElement(VanillaHudElements.HOTBAR, original -> (graphics, delta) -> {
            if (Hotbar.custom()) Hotbar.draw(graphics);
            else original.extractRenderState(graphics, delta);
            Hotbar.armor(graphics);
        });
        Capes.makeFolder();
        SwingBlock.register();
        LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register(SwingBlock::outline);
        KeyMapping zoom = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.cloudyclient.zoom", InputConstants.Type.KEYBOARD, InputConstants.KEY_C,
                KeyMapping.Category.MISC));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> world(mc, zoom.isDown()));
        // hide the normal crosshair while one of ours is on
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (graphics, delta) -> {
            if (!ownCrosshair()) original.extractRenderState(graphics, delta);
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("cloudyclient", "hud"),
                (graphics, delta) -> drawHud(graphics));
    }

    private static boolean ownCrosshair() {
        for (String name : Settings.CATEGORIES.get("Crosshair")) {
            if (name.equals("Elytra Crosshair") ? elytra() : Settings.on(name)) return true;
        }
        return false;
    }

    private static boolean elytra() {
        var p = Minecraft.getInstance().player;
        return Settings.on("Elytra Crosshair") && p != null && p.isFallFlying();
    }

    private static final String[] WINGS = {
        "......#.#......", "....###.###....", "..#####.#####..", ".######.######.", "###.###.###.###",
        "##..##...##..##", "#...#.....#...#"};

    // two little wings while you fly
    private static void wings(GuiGraphicsExtractor g, int x, int y) {
        for (int pass = 0; pass < 2; pass++) {
            for (int row = 0; row < WINGS.length; row++) {
                for (int col = 0; col < WINGS[row].length(); col++) {
                    if (WINGS[row].charAt(col) != '#') continue;
                    int px = x - 7 + col, py = y - 3 + row;
                    if (pass == 0) g.fill(px - 1, py - 1, px + 2, py + 2, 0xA0100818);
                    else g.fill(px, py, px + 1, py + 1, row < 3 ? 0xFFFFFFFF : Theme.light());
                }
            }
        }
    }

    private static final long STARTED = System.currentTimeMillis();
    private static double topSpeed;
    private static double walked;

    private static void drawHud(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.gui.hud.isHidden()) return;
        var level = mc.level;
        int w = g.guiWidth(), h = g.guiHeight();
        effects(g, w, h, System.currentTimeMillis());

        double dx = p.getX() - p.xo, dz = p.getZ() - p.zo;
        double speed = Math.sqrt(dx * dx + dz * dz) * 20;
        if (speed < 200) topSpeed = Math.max(topSpeed, speed);

        if (!(mc.gui.screen() instanceof HudEditScreen)) {
            Spotify.split(g, mc.font);
            Hud.draw(g, mc, false);
        }

        boolean lowArmor = false;
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack stack = p.getItemBySlot(slot);
            if (stack.isDamageableItem() && percent(stack) < 20) lowArmor = true;
        }
        ItemStack off = p.getOffhandItem();
        long minutes = (System.currentTimeMillis() - STARTED) / 60000;

        List<String[]> warnings = new ArrayList<>();
        if (on("Low Armor Warning") && lowArmor) warnings.add(new String[] {asked, "LOW ARMOR"});
        if (on("Low Health Warning") && p.getHealth() <= 8) warnings.add(new String[] {asked, "LOW HEALTH"});
        if (on("Low Food Warning") && p.getFoodData().getFoodLevel() <= 6) warnings.add(new String[] {asked, "EAT SOMETHING"});
        if (on("No Totem Warning") && !off.is(Items.TOTEM_OF_UNDYING)) warnings.add(new String[] {asked, "NO TOTEM IN OFFHAND"});
        if (on("Void Warning") && level.dimension() == Level.END && p.getY() < 20) warnings.add(new String[] {asked, "VOID BELOW"});
        if (on("Break Reminder") && minutes >= 60 && minutes % 60 < 1) warnings.add(new String[] {asked, "Time for a short break"});
        float wy = h / 2.0F + 14;
        for (String[] warning : warnings) {
            float size = Opt.factor(warning[0], "size");
            g.pose().pushMatrix();
            g.pose().translate(w / 2.0F, wy);
            g.pose().scale(size, size);
            g.text(mc.font, warning[1], -mc.font.width(warning[1]) / 2, 0,
                    Opt.fade(Opt.color(warning[0], 0xFFFF7744), Opt.factor(warning[0], "opacity")));
            g.pose().popMatrix();
            wy += 11 * size;
        }

        if (mc.options.getCameraType().isFirstPerson()) {
            if (elytra()) wings(g, w / 2, h / 2);
            else crosshair(g, w / 2, h / 2);
        }
        Freelook.draw(g);

    }

    // the text lines of the info widget
    static Lines infoLines(Minecraft mc, LocalPlayer p) {
        Lines lines = new Lines();
        var level = mc.level;
        long now = System.currentTimeMillis();
        boolean hide = Settings.on("Anti-Leak");
        double dx = p.getX() - p.xo, dz = p.getZ() - p.zo;
        double speed = Math.sqrt(dx * dx + dz * dz) * 20;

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

        String[] names = {"Helmet", "Chest", "Legs", "Boots"};
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < 4; i++) {
            ItemStack stack = p.getItemBySlot(slots[i]);
            if (stack.isDamageableItem() && on("Armor Status")) lines.add(names[i] + " " + percent(stack) + "%");
        }
        if (on("Held Item Durability") && held.isDamageableItem()) lines.add("Held " + percent(held) + "%");
        if (on("Offhand Durability") && off.isDamageableItem()) lines.add("Offhand " + percent(off) + "%");
        return lines;
    }

    private static Integer normalFov;
    private static Boolean normalBobbing;
    private static Float normalRain;

    private static void world(Minecraft mc, boolean zoomKey) {
        boolean zooming = on("Zoom") && zoomKey && mc.gui.screen() == null;
        if (zooming && normalFov == null) {
            normalFov = mc.options.fov().get();
            mc.options.fov().set(Opt.get("Zoom", "fov"));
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
            mc.level.setRainLevel(on("No Rain") ? 0.0F : Opt.factor("World Rain", "strength"));
        } else if (normalRain != null) {
            mc.level.setRainLevel(normalRain);
            normalRain = null;
        }
    }

    // remembers which feature is adding a line, for its own color and opacity
    private static String asked = "";

    private static boolean on(String name) {
        asked = name;
        return Settings.on(name);
    }

    static final class Lines extends ArrayList<String> {
        final List<String> owners = new ArrayList<>();

        @Override
        public boolean add(String line) {
            owners.add(asked);
            return super.add(line);
        }
    }

    private static void effects(GuiGraphicsExtractor g, int w, int h, long now) {
        tint(g, w, h, "Purple Tint", 0x22A040FF);
        tint(g, w, h, "Blue Tint", 0x222080FF);
        tint(g, w, h, "Warm Tint", 0x1EFF9020);
        tint(g, w, h, "Night Tint", 0x55000025);
        particles(g, w, h, now, "Rain Overlay", 90, 0x80BCD8FF, 1, 7, 0.35, 0);
        particles(g, w, h, now, "Snow Overlay", 70, 0xC0FFFFFF, 2, 2, 0.03, 8);
        particles(g, w, h, now, "Falling Leaves", 25, 0xC0D9822B, 3, 2, 0.025, 20);
        particles(g, w, h, now, "Confetti", 20, 0xC0FF5C8A, 2, 3, 0.05, 6);
        particles(g, w, h, now + 7000, "Confetti", 20, 0xC05CC8FF, 3, 2, 0.06, 6);
        if (on("Fireflies")) {
            int amount = (int) (18 * Opt.factor("Fireflies", "amount"));
            double time = now * (double) Opt.factor("Fireflies", "speed");
            int color = Opt.fade(0xD0D8FF6A, Opt.factor("Fireflies", "opacity"));
            for (int i = 0; i < amount; i++) {
                int x = (int) (w / 2.0 + Math.sin(time / 1900.0 + i * 3) * w * 0.45);
                int y = (int) (h * 0.6 + Math.cos(time / 1500.0 + i * 5) * h * 0.3);
                g.fill(x, y, x + 2, y + 2, color);
            }
        }
        if (on("Cinematic Bars")) {
            int bar = (int) (h / 12 * Opt.factor("Cinematic Bars", "size"));
            int color = Opt.fade(0xFF000000, Opt.factor("Cinematic Bars", "opacity"));
            g.fill(0, 0, w, bar, color);
            g.fill(0, h - bar, w, h, color);
        }
        if (on("Screen Frame")) {
            int t = Opt.get("Screen Frame", "thick");
            float fade = Opt.factor("Screen Frame", "opacity");
            int top = Opt.fade(Opt.color("Screen Frame", 0xFFA46BFF), fade);
            int side = Opt.fade(Opt.color("Screen Frame", 0xFF4DB8FF), fade);
            g.fill(0, 0, w, t, top);
            g.fill(0, h - t, w, h, top);
            g.fill(0, 0, t, h, side);
            g.fill(w - t, 0, w, h, side);
        }
    }

    private static void tint(GuiGraphicsExtractor g, int w, int h, String name, int color) {
        if (on(name)) g.fill(0, 0, w, h, Opt.fade(color, Opt.factor(name, "opacity")));
    }

    private static void particles(GuiGraphicsExtractor g, int w, int h, long now, String name, int amount,
            int color, int sizeX, int sizeY, double fall, int sway) {
        if (!on(name)) return;
        int total = (int) (amount * Opt.factor(name, "amount"));
        double time = now * (double) Opt.factor(name, "speed");
        int faded = Opt.fade(color, Opt.factor(name, "opacity"));
        for (int i = 0; i < total; i++) {
            int x = Math.floorMod(i * 97 + (int) (Math.sin(time / 500.0 + i) * sway), w);
            int y = (int) ((i * 53L + (long) (time * fall)) % h);
            g.fill(x, y, x + sizeX, y + sizeY, faded);
        }
    }

    // drawn on top of the normal crosshair
    private static void crosshair(GuiGraphicsExtractor g, int x, int y) {
        boolean shape = on("Dot Crosshair") || on("Plus Crosshair") || on("Box Crosshair") || on("Big Crosshair");
        String tintName = on("Green Crosshair") ? "Green Crosshair" : on("Purple Crosshair") ? "Purple Crosshair"
                : on("Red Crosshair") ? "Red Crosshair" : null;
        int base = 0xFFFFFFFF;
        if (tintName != null) {
            base = Opt.color(tintName, tintName.startsWith("Green") ? 0xFF40FF60
                    : tintName.startsWith("Purple") ? 0xFFA46BFF : 0xFFFF4040);
        }
        if (on("Dot Crosshair")) cross(g, x, y, "Dot Crosshair", base, new int[][] {{-1, -1, 1, 1}});
        String plus = on("Plus Crosshair") ? "Plus Crosshair" : !shape ? tintName : null;
        if (plus != null) cross(g, x, y, plus, base, new int[][] {{-5, 0, 6, 1}, {0, -5, 1, 6}});
        if (on("Box Crosshair")) {
            cross(g, x, y, "Box Crosshair", base,
                    new int[][] {{-4, -4, 5, -3}, {-4, 4, 5, 5}, {-4, -3, -3, 4}, {4, -3, 5, 4}});
        }
        if (on("Big Crosshair")) {
            cross(g, x, y, "Big Crosshair", base,
                    new int[][] {{-12, 0, -3, 1}, {4, 0, 13, 1}, {0, -12, 1, -3}, {0, 4, 1, 13}});
        }
    }

    private static void cross(GuiGraphicsExtractor g, int x, int y, String name, int base, int[][] parts) {
        int color = Opt.fade(Opt.color(name, base), Opt.factor(name, "opacity"));
        float size = Opt.factor(name, "size");
        g.pose().pushMatrix();
        g.pose().translate((float) x, (float) y);
        g.pose().scale(size, size);
        for (int[] r : parts) g.fill(r[0], r[1], r[2], r[3], color);
        g.pose().popMatrix();
    }

    static int percent(ItemStack stack) {
        return 100 * (stack.getMaxDamage() - stack.getDamageValue()) / stack.getMaxDamage();
    }

    private static void count(Lines lines, LocalPlayer p, String setting, String label, Item item) {
        if (!on(setting)) return;
        int total = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack stack = p.getInventory().getItem(i);
            if (stack.is(item)) total += stack.getCount();
        }
        lines.add(label + " " + total);
    }

}
