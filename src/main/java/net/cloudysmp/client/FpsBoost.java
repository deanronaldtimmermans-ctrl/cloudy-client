package net.cloudysmp.client;

import net.minecraft.server.level.ParticleStatus;
import net.minecraft.client.Options;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.CloudStatus;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

// turns the expensive video settings down and puts yours back when you switch it off
final class FpsBoost {
    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            boolean want = Settings.on("FPS Boost");
            if (want == Settings.get("fps.active", "no").equals("yes")) return;
            Options o = mc.options;
            change(o.particles(), "particles", ParticleStatus.MINIMAL, ParticleStatus::valueOf, want);
            change(o.cloudStatus(), "cloudStatus", CloudStatus.OFF, CloudStatus::valueOf, want);
            change(o.entityShadows(), "entityShadows", false, Boolean::valueOf, want);
            change(o.biomeBlendRadius(), "biomeBlendRadius", 0, Integer::valueOf, want);
            change(o.entityDistanceScaling(), "entityDistanceScaling", 0.75, Double::valueOf, want);
            Settings.set("fps.active", want ? "yes" : "no");
        });
    }

    private static <T> void change(OptionInstance<T> option, String name, T low, Function<String, T> read,
            boolean on) {
        if (on) {
            T now = option.get();
            Settings.set("fps." + name, now instanceof Enum<?> e ? e.name() : String.valueOf(now));
            option.set(low);
            return;
        }
        String saved = Settings.get("fps." + name, null);
        if (saved == null) return;
        try {
            option.set(read.apply(saved));
        } catch (IllegalArgumentException damaged) {
            damaged.printStackTrace();
        }
    }
}
