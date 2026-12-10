package com.mantodea.minecrpg.navigation.core.heightfield;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class NavigationAreas {
    public static final DeferredHolder<NavigationArea, NavigationArea> NULL = 
        NavigationAreaRegistry.REGISTER.register(
            "null", 
            () -> new NavigationArea(false, 0)
        );

    public static final DeferredHolder<NavigationArea, NavigationArea> GROUND = 
        NavigationAreaRegistry.REGISTER.register(
            "ground", 
            () -> new NavigationArea(true, 1)
        );

    public static final DeferredHolder<NavigationArea, NavigationArea> WATER = 
        NavigationAreaRegistry.REGISTER.register(
            "water", 
            () -> new NavigationArea(true, 2)
        );

    private NavigationAreas() {}

    public static void register(IEventBus modEventBus) {
        NavigationAreaRegistry.REGISTER.register(modEventBus);
    }
}
