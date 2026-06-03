package com.luismarcelo.creepypasta;

import com.luismarcelo.creepypasta.entity.NightmareStalkerEntity;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

public class CreepyPastaNightmareMod implements ModInitializer {
    public static final String MOD_ID = "creepypasta_nightmare";

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    public static final RegistryKey<World> NIGHTMARE_WORLD = RegistryKey.of(RegistryKeys.WORLD, id("nightmare"));
    public static final RegistryKey<EntityType<?>> STALKER_KEY = RegistryKey.of(RegistryKeys.ENTITY_TYPE, id("stalker"));

    public static final SoundEvent SCREAMER_SOUND = registerSound("screamer");
    public static final SoundEvent BREATH_SOUND = registerSound("breath");
    public static final SoundEvent PRESENCE_SOUND = registerSound("presence");
    public static final SoundEvent MOAN_SOUND = registerSound("moan");

    public static final EntityType<NightmareStalkerEntity> STALKER = Registry.register(
            Registries.ENTITY_TYPE,
            id("stalker"),
            EntityType.Builder.create(NightmareStalkerEntity::new, SpawnGroup.MONSTER)
                    .dimensions(0.6F, 1.95F)
                    .maxTrackingRange(128)
                    .trackingTickInterval(1)
                    .build(STALKER_KEY)
    );

    private static SoundEvent registerSound(String name) {
        Identifier identifier = id(name);
        return Registry.register(Registries.SOUND_EVENT, identifier, SoundEvent.of(identifier));
    }

    @Override
    public void onInitialize() {
        FabricDefaultAttributeRegistry.register(STALKER, NightmareStalkerEntity.createAttributes());
        ServerTickEvents.END_SERVER_TICK.register(NightmareController::serverTick);

    }
}
