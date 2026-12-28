package net.cloudysmp.client;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class MenuScreen extends Screen {
    private final Map<String, Button> buttons = new LinkedHashMap<>();

    public MenuScreen() {
        super(Component.literal("Cloudy Client"));
    }

    @Override
    protected void init() {
        buttons.clear();
        EditBox search = new EditBox(font, width / 2 - 100, 20, 200, 20, Component.literal("Search"));
        search.setHint(Component.literal("Search features..."));
        search.setResponder(this::filter);
        addRenderableWidget(search);
        for (String name : Settings.ON.keySet()) {
            Button b = Button.builder(label(name), btn -> {
                Settings.toggle(name);
                btn.setMessage(label(name));
            }).bounds(width / 2 - 100, 0, 200, 20).build();
            buttons.put(name, addRenderableWidget(b));
        }
        filter("");
        setInitialFocus(search);
    }

    private static Component label(String name) {
        return Component.literal(name + (Settings.on(name) ? ": ON" : ": OFF"));
    }

    private void filter(String query) {
        int y = 46;
        for (Map.Entry<String, Button> e : buttons.entrySet()) {
            boolean show = e.getKey().toLowerCase().contains(query.toLowerCase());
            e.getValue().visible = show;
            if (show) {
                e.getValue().setY(y);
                y += 22;
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
