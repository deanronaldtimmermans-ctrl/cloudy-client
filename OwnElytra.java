package net.cloudysmp.client;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

// remembers which player model is yours, so only your own elytra gets hidden inside your wings
public final class OwnElytra {
    private static final Set<Object> MINE = Collections.newSetFromMap(new WeakHashMap<>());

    public static void remember(Object state, boolean mine) {
        if (mine) MINE.add(state);
        else MINE.remove(state);
    }

    public static boolean hide(Object state) {
        return Settings.on("Wings") && MINE.contains(state);
    }
}
