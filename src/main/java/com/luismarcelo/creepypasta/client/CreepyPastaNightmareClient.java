package com.luismarcelo.creepypasta.client;

import com.luismarcelo.creepypasta.CreepyPastaNightmareMod;
import com.luismarcelo.creepypasta.entity.NightmareStalkerEntity;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.Random;

public class CreepyPastaNightmareClient implements ClientModInitializer {
    private static final Identifier SCREAMER_TEXTURE = CreepyPastaNightmareMod.id("textures/gui/screamer.png");
    private static final Random RANDOM = new Random();
    private static int screamerTicks = 0;
    private static int lookCooldown = 0;
    private static int breathCooldown = 0;
    private static int randomScreamerTimer = 20 * 180;

    @Override
    public void onInitializeClient() {
        @SuppressWarnings({"rawtypes", "unchecked"})
        EntityRendererFactory rendererFactory = (context) -> new NightmareStalkerRenderer(context);
        EntityRendererRegistry.register(CreepyPastaNightmareMod.STALKER, rendererFactory);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || client.world == null) return;
            if (screamerTicks > 0) screamerTicks--;
            if (lookCooldown > 0) lookCooldown--;
            if (breathCooldown > 0) breathCooldown--;
            if (randomScreamerTimer > 0) randomScreamerTimer--;

            if (randomScreamerTimer <= 0) {
                triggerScreamer(client, 24 + RANDOM.nextInt(18));
                randomScreamerTimer = 20 * (180 + RANDOM.nextInt(300)); // не часто: 3–8 минут
            }

            ClientPlayerEntity player = client.player;
            Box area = player.getBoundingBox().expand(64.0D);
            for (NightmareStalkerEntity stalker : client.world.getEntitiesByClass(NightmareStalkerEntity.class, area, e -> !e.isRemoved())) {
                double distance = stalker.distanceTo(player);

                if (distance < 18.0D && breathCooldown <= 0) {
                    player.playSound(CreepyPastaNightmareMod.BREATH_SOUND, 0.38F, 0.65F);
                    breathCooldown = 60 + RANDOM.nextInt(80);
                }

                if ((distance < 2.5D || isLookingAt(player, stalker)) && lookCooldown <= 0) {
                    triggerScreamer(client, 32 + RANDOM.nextInt(20));
                    lookCooldown = 20 * 25;
                }
            }
        });

        HudRenderCallback.EVENT.register((drawContext, tickDelta) -> {
            if (screamerTicks <= 0) return;
            MinecraftClient client = MinecraftClient.getInstance();
            int width = client.getWindow().getScaledWidth();
            int height = client.getWindow().getScaledHeight();
            drawContext.fill(0, 0, width, height, 0xFF000000);
            drawContext.drawTexture(RenderLayer::getGuiTextured, SCREAMER_TEXTURE, 0, 0, 0.0F, 0.0F, width, height, width, height);
            if (screamerTicks % 4 < 2) drawContext.fill(0, 0, width, height, 0x44FFFFFF);
        });
    }

    private static void triggerScreamer(MinecraftClient client, int ticks) {
        screamerTicks = Math.max(screamerTicks, ticks);
        if (client.player != null) {
            client.player.playSound(CreepyPastaNightmareMod.SCREAMER_SOUND, 1.5F, 0.65F);
        }
    }

    private static boolean isLookingAt(ClientPlayerEntity player, NightmareStalkerEntity entity) {
        Vec3d look = player.getRotationVec(1.0F).normalize();
        Vec3d toEntity = entity.getEyePos().subtract(player.getEyePos()).normalize();
        return look.dotProduct(toEntity) > 0.985D && player.squaredDistanceTo(entity) < 64.0D * 64.0D;
    }
}
