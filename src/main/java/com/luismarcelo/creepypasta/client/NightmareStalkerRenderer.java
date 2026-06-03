package com.luismarcelo.creepypasta.client;

import com.luismarcelo.creepypasta.CreepyPastaNightmareMod;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.ZombieEntityRenderer;
import net.minecraft.client.render.entity.state.ZombieEntityRenderState;
import net.minecraft.util.Identifier;

public class NightmareStalkerRenderer extends ZombieEntityRenderer {
    private static final Identifier TEXTURE = CreepyPastaNightmareMod.id("textures/entity/stalker.png");

    public NightmareStalkerRenderer(EntityRendererFactory.Context context) {
        super(context);
    }

    @Override
    public Identifier getTexture(ZombieEntityRenderState state) {
        return TEXTURE;
    }
}
