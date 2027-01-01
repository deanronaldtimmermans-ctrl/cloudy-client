package net.cloudysmp.client;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.client.renderer.item.ItemModel;

/*
 * Draws swords as knives and other blades, everywhere on your screen. The real item never changes.
 * The game builds one model for every sword; we wrap it and pick the blade while it is being drawn.
 */
final class Swords {
    static final String[] STYLES = {"Knife", "Karambit", "Katana", "Dagger", "Butterfly", "Neon"};
    private static final Map<String, ItemModel> BLADES = new ConcurrentHashMap<>();

    static void register() {
        ModelLoadingPlugin.register(plugin -> plugin.modifyItemModelAfterBake().register((model, context) -> {
            var id = context.itemId();
            if (id.getNamespace().equals("cloudyclient")) {
                BLADES.put(id.getPath(), model);
                return model;
            }
            if (!id.getNamespace().equals("minecraft") || !id.getPath().endsWith("_sword")) return model;
            String material = id.getPath().substring(0, id.getPath().length() - "_sword".length());
            ItemModel wrapped = (state, stack, resolver, displayContext, level, owner, seed) -> {
                ItemModel blade = null;
                if (Settings.on("Cool Swords")) {
                    String style = STYLES[Opt.get("Cool Swords", "style")].toLowerCase(java.util.Locale.ROOT);
                    blade = BLADES.get(style + "_" + material);
                }
                (blade == null ? model : blade).update(state, stack, resolver, displayContext, level, owner, seed);
            };
            return wrapped;
        }));
    }
}
