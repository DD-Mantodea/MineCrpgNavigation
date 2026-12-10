package com.mantodea.minecrpg.navigation.core.heightfield;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class NavigationAreaRegistry {
    public static final ResourceKey<Registry<NavigationArea>> KEY = 
        ResourceKey.createRegistryKey(
            ResourceLocation.fromNamespaceAndPath("minecrpg", "navigation_area")
        );

    public static final DeferredRegister<NavigationArea> REGISTER = 
        DeferredRegister.create(KEY, "minecrpg");

    public static final Registry<NavigationArea> REGISTRY = 
        REGISTER.makeRegistry(builder -> 
            builder.sync(true)
                .defaultKey(ResourceLocation.fromNamespaceAndPath("minecrpg", "null"))    
        );

    private NavigationAreaRegistry() {}
}
