package com.luismarcelo.creepypasta;

import com.luismarcelo.creepypasta.entity.NightmareStalkerEntity;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.block.entity.SignText;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

public final class NightmareController {
    private static final Random RANDOM = new Random();
    private static final Map<UUID, Integer> HORROR_STAGE = new HashMap<>();
    private static final Map<UUID, Integer> EVENT_COOLDOWN = new HashMap<>();
    private static int serverTicks = 0;

    private static final BlockPos NIGHTMARE_SPAWN = new BlockPos(0, 92, 0);
    private static final BlockPos RETURN_PORTAL = new BlockPos(18, 92, 0);
    private static final String GUARD_TAG = "nightmare_guardian";

    private static final String[] WHISPERS = {
            "...не оборачивайся...",
            "ты слышал это?",
            "HELP!!!",
            "кто-то стоит за деревом",
            "мир не успевает прогрузиться",
            "не смотри ему в лицо",
            "ночь двигается",
            "он уже знает дорогу"
    };

    private NightmareController() {}

    public static void serverTick(MinecraftServer server) {
        serverTicks++;
        if (serverTicks % 20 != 0) return;

        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            UUID id = player.getUuid();
            int stage = HORROR_STAGE.getOrDefault(id, 0);
            int cooldown = EVENT_COOLDOWN.getOrDefault(id, 0);

            if (serverTicks % 200 == 0 && stage < 100) {
                stage++;
                HORROR_STAGE.put(id, stage);
            }
            if (cooldown > 0) {
                EVENT_COOLDOWN.put(id, cooldown - 1);
                continue;
            }

            ServerWorld world = player.getServerWorld();

            if (world.getRegistryKey() == CreepyPastaNightmareMod.NIGHTMARE_WORLD) {
                decorateNightmareAround(world, player.getBlockPos(), Math.max(2, stage / 10));
                buildReturnPortal(world);
                ensureOneGuardian(world);
                checkPortalEscape(player, world);
                if (RANDOM.nextInt(70) == 0) shiftTime(world);
                EVENT_COOLDOWN.put(id, 2 + RANDOM.nextInt(3));
                continue;
            }

            if (stage >= 8) maybeSpawnStalkerNear(player, false);
            if (stage >= 4 && RANDOM.nextInt(Math.max(10, 70 - stage)) == 0) sendGlitch(player);
            if (stage >= 12 && RANDOM.nextInt(Math.max(12, 95 - stage)) == 0) strikeLightningNear(world, player.getBlockPos());
            if (stage >= 16 && RANDOM.nextInt(Math.max(10, 80 - stage)) == 0) shiftTime(world);
            if (stage >= 20 && RANDOM.nextInt(Math.max(5, 45 - stage / 2)) == 0) infectArea(world, player.getBlockPos(), Math.max(1, stage / 12));
            if (stage >= 28 && RANDOM.nextInt(Math.max(5, 55 - stage / 2)) == 0) placeHelpSign(world, randomSurfaceNear(world, player.getBlockPos(), 10));
            if (stage >= 36 && RANDOM.nextInt(Math.max(6, 65 - stage / 2)) == 0) corruptChunk(world, new ChunkPos(player.getBlockPos()), Math.max(8, stage / 2));

            EVENT_COOLDOWN.put(id, Math.max(1, 6 - stage / 25));
        }
    }

    public static void onStalkerSeen(NightmareStalkerEntity stalker, ServerPlayerEntity player) {
        playScreamer(player);
        sendGlitch(player);
        if (RANDOM.nextBoolean()) {
            teleportEntityNear(stalker, player, 3.5D, 7.0D);
        }
    }

    public static void onStalkerTouch(NightmareStalkerEntity stalker, ServerPlayerEntity player) {
        playScreamer(player);
        sendGlitch(player);

        MinecraftServer server = player.getServer();
        if (server == null) return;
        ServerWorld nightmare = server.getWorld(CreepyPastaNightmareMod.NIGHTMARE_WORLD);
        if (nightmare == null) return;

        prepareNightmareWorld(nightmare);
        player.teleport(nightmare, NIGHTMARE_SPAWN.getX() + 0.5D, NIGHTMARE_SPAWN.getY() + 1.0D, NIGHTMARE_SPAWN.getZ() + 0.5D, Set.of(), player.getYaw(), player.getPitch(), true);
        prepareNightmareArrival(player);
    }

    public static void prepareNightmareArrival(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        if (world.getRegistryKey() != CreepyPastaNightmareMod.NIGHTMARE_WORLD) return;
        prepareNightmareWorld(world);
        ensureOneGuardian(world);
        player.sendMessage(Text.literal("...выход есть, но он не один...").formatted(Formatting.DARK_RED), false);
    }

    private static void prepareNightmareWorld(ServerWorld world) {
        buildSpawnPlatform(world);
        buildReturnPortal(world);
        for (int i = 0; i < 24; i++) {
            BlockPos pos = randomSurfaceNear(world, NIGHTMARE_SPAWN, 48);
            if (i % 3 == 0) placeCross(world, pos);
            else if (i % 3 == 1) placeDeadTree(world, pos);
            else placeHelpSign(world, pos);
        }
    }

    private static void buildSpawnPlatform(ServerWorld world) {
        for (int x = -7; x <= 7; x++) {
            for (int z = -7; z <= 7; z++) {
                BlockPos p = new BlockPos(NIGHTMARE_SPAWN.getX() + x, NIGHTMARE_SPAWN.getY(), NIGHTMARE_SPAWN.getZ() + z);
                world.setBlockState(p, Blocks.DEEPSLATE_TILES.getDefaultState(), Block.NOTIFY_ALL);
                if (RANDOM.nextInt(9) == 0) world.setBlockState(p.up(), Blocks.COBWEB.getDefaultState(), Block.NOTIFY_ALL);
            }
        }
        placeCross(world, NIGHTMARE_SPAWN.add(-5, 1, -5));
        placeCross(world, NIGHTMARE_SPAWN.add(5, 1, 5));
        placeHelpSign(world, NIGHTMARE_SPAWN.add(0, 1, -4));
    }

    private static void buildReturnPortal(ServerWorld world) {
        BlockPos base = RETURN_PORTAL;
        for (int y = -1; y <= 3; y++) {
            world.setBlockState(base.add(-2, y, 0), Blocks.CRYING_OBSIDIAN.getDefaultState(), Block.NOTIFY_ALL);
            world.setBlockState(base.add(2, y, 0), Blocks.CRYING_OBSIDIAN.getDefaultState(), Block.NOTIFY_ALL);
        }
        for (int x = -2; x <= 2; x++) {
            world.setBlockState(base.add(x, -1, 0), Blocks.BLACKSTONE.getDefaultState(), Block.NOTIFY_ALL);
            world.setBlockState(base.add(x, 3, 0), Blocks.CRYING_OBSIDIAN.getDefaultState(), Block.NOTIFY_ALL);
        }
        for (int y = 0; y <= 2; y++) {
            for (int x = -1; x <= 1; x++) {
                world.setBlockState(base.add(x, y, 0), Blocks.NETHER_PORTAL.getDefaultState(), Block.NOTIFY_ALL);
            }
        }
        placeCross(world, base.add(-5, 0, -4));
        placeCross(world, base.add(5, 0, 4));
    }

    private static void ensureOneGuardian(ServerWorld world) {
        Box area = new Box(RETURN_PORTAL).expand(128.0D);
        List<NightmareStalkerEntity> guards = world.getEntitiesByClass(NightmareStalkerEntity.class, area, e -> e.getCommandTags().contains(GUARD_TAG));
        for (int i = 1; i < guards.size(); i++) {
            guards.get(i).discard();
        }
        if (!guards.isEmpty()) return;

        NightmareStalkerEntity guard = CreepyPastaNightmareMod.STALKER.create(world);
        if (guard == null) return;
        guard.refreshPositionAndAngles(RETURN_PORTAL.getX() + 0.5D, RETURN_PORTAL.getY() + 1.0D, RETURN_PORTAL.getZ() - 6.5D, 0.0F, 0.0F);
        guard.addCommandTag(GUARD_TAG);
        guard.setPersistent();
        world.spawnEntity(guard);
    }

    private static void checkPortalEscape(ServerPlayerEntity player, ServerWorld nightmare) {
        if (player.getBlockPos().isWithinDistance(RETURN_PORTAL, 3.0D)) {
            Box area = new Box(RETURN_PORTAL).expand(10.0D);
            boolean guarded = !nightmare.getEntitiesByClass(NightmareStalkerEntity.class, area, e -> e.getCommandTags().contains(GUARD_TAG) && e.isAlive()).isEmpty();
            if (guarded) {
                if (serverTicks % 80 == 0) player.sendMessage(Text.literal("портал смотрит на стража").formatted(Formatting.DARK_PURPLE), false);
                return;
            }
            ServerWorld overworld = player.getServer().getOverworld();
            BlockPos spawn = overworld.getSpawnPos();
            player.teleport(overworld, spawn.getX() + 0.5D, spawn.getY() + 2.0D, spawn.getZ() + 0.5D, Set.of(), player.getYaw(), player.getPitch(), true);
            player.sendMessage(Text.literal("...ты вышел, но след остался...").formatted(Formatting.GRAY), false);
        }
    }

    private static void maybeSpawnStalkerNear(ServerPlayerEntity player, boolean guardian) {
        ServerWorld world = player.getServerWorld();
        Box near = player.getBoundingBox().expand(96.0D);
        if (!world.getEntitiesByClass(NightmareStalkerEntity.class, near, Entity::isAlive).isEmpty()) return;

        BlockPos pos = randomSurfaceNear(world, player.getBlockPos(), 34);
        NightmareStalkerEntity stalker = CreepyPastaNightmareMod.STALKER.create(world);
        if (stalker == null) return;
        stalker.refreshPositionAndAngles(pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D, 0.0F, 0.0F);
        if (guardian) stalker.addCommandTag(GUARD_TAG);
        stalker.setPersistent();
        world.spawnEntity(stalker);
        world.playSound(null, pos, CreepyPastaNightmareMod.PRESENCE_SOUND, SoundCategory.HOSTILE, 0.65F, 0.55F);
    }

    private static void teleportEntityNear(Entity entity, ServerPlayerEntity player, double min, double max) {
        double angle = RANDOM.nextDouble() * Math.PI * 2.0D;
        double r = min + RANDOM.nextDouble() * (max - min);
        double x = player.getX() + Math.cos(angle) * r;
        double z = player.getZ() + Math.sin(angle) * r;
        entity.refreshPositionAfterTeleport(x, player.getY(), z);
    }

    private static void playScreamer(ServerPlayerEntity player) {
        player.getServerWorld().playSound(null, player.getBlockPos(), CreepyPastaNightmareMod.SCREAMER_SOUND, SoundCategory.HOSTILE, 2.0F, 0.65F);
    }

    private static void sendGlitch(ServerPlayerEntity player) {
        String msg = WHISPERS[RANDOM.nextInt(WHISPERS.length)];
        player.sendMessage(Text.literal(msg).formatted(Formatting.DARK_RED), false);
    }

    private static void strikeLightningNear(ServerWorld world, BlockPos center) {
        BlockPos pos = randomSurfaceNear(world, center, 18);
        LightningEntity lightning = EntityType.LIGHTNING_BOLT.create(world);
        if (lightning != null) {
            lightning.refreshPositionAfterTeleport(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
            world.spawnEntity(lightning);
        }
    }

    private static void shiftTime(ServerWorld world) {
        long time = world.getTimeOfDay();
        world.setTimeOfDay((time + 13000L + RANDOM.nextInt(4000)) % 24000L);
        world.setWeather(0, 600 + RANDOM.nextInt(1200), true, RANDOM.nextBoolean());
    }

    private static void infectArea(ServerWorld world, BlockPos center, int intensity) {
        int tries = 8 + intensity * 5;
        for (int i = 0; i < tries; i++) {
            BlockPos pos = center.add(RANDOM.nextInt(17) - 8, RANDOM.nextInt(7) - 3, RANDOM.nextInt(17) - 8);
            BlockState state = world.getBlockState(pos);
            if (canChange(world, pos, state)) {
                if (RANDOM.nextInt(4) == 0) world.breakBlock(pos, false);
                else world.setBlockState(pos, infectionBlock().getDefaultState(), Block.NOTIFY_ALL);
            }
        }
        if (RANDOM.nextInt(5) == 0) placeDeadTree(world, randomSurfaceNear(world, center, 12));
        if (RANDOM.nextInt(5) == 0) placeCross(world, randomSurfaceNear(world, center, 12));
    }

    private static void corruptChunk(ServerWorld world, ChunkPos chunk, int strength) {
        int amount = Math.min(70, strength);
        for (int i = 0; i < amount; i++) {
            int x = chunk.getStartX() + RANDOM.nextInt(16);
            int z = chunk.getStartZ() + RANDOM.nextInt(16);
            int y = world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z) - RANDOM.nextInt(8);
            BlockPos pos = new BlockPos(x, y, z);
            BlockState state = world.getBlockState(pos);
            if (canChange(world, pos, state)) {
                if (RANDOM.nextBoolean()) world.breakBlock(pos, false);
                else world.setBlockState(pos, infectionBlock().getDefaultState(), Block.NOTIFY_ALL);
            }
        }
    }

    private static Block infectionBlock() {
        return switch (RANDOM.nextInt(8)) {
            case 0 -> Blocks.SCULK;
            case 1 -> Blocks.SCULK_VEIN;
            case 2 -> Blocks.BLACKSTONE;
            case 3 -> Blocks.COBWEB;
            case 4 -> Blocks.CRYING_OBSIDIAN;
            case 5 -> Blocks.SOUL_SAND;
            case 6 -> Blocks.DEEPSLATE;
            default -> Blocks.AIR;
        };
    }

    private static boolean canChange(World world, BlockPos pos, BlockState state) {
        return !state.isAir()
                && !state.isOf(Blocks.BEDROCK)
                && !state.isOf(Blocks.END_PORTAL)
                && !state.isOf(Blocks.END_PORTAL_FRAME)
                && state.getHardness(world, pos) >= 0.0F;
    }

    private static void decorateNightmareAround(ServerWorld world, BlockPos center, int intensity) {
        if (RANDOM.nextInt(3) == 0) infectArea(world, center, intensity);
        if (RANDOM.nextInt(4) == 0) placeDeadTree(world, randomSurfaceNear(world, center, 32));
        if (RANDOM.nextInt(5) == 0) placeCross(world, randomSurfaceNear(world, center, 32));
        if (RANDOM.nextInt(5) == 0) placeHelpSign(world, randomSurfaceNear(world, center, 32));
    }

    private static BlockPos randomSurfaceNear(ServerWorld world, BlockPos center, int radius) {
        int x = center.getX() + RANDOM.nextInt(radius * 2 + 1) - radius;
        int z = center.getZ() + RANDOM.nextInt(radius * 2 + 1) - radius;
        int y = world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z);
        if (y < world.getBottomY() + 2) y = center.getY();
        return new BlockPos(x, y, z);
    }

    private static void placeDeadTree(ServerWorld world, BlockPos base) {
        if (!world.getBlockState(base).isAir()) base = base.up();
        int h = 4 + RANDOM.nextInt(5);
        for (int y = 0; y < h; y++) {
            world.setBlockState(base.up(y), Blocks.DARK_OAK_LOG.getDefaultState(), Block.NOTIFY_ALL);
        }
        BlockPos top = base.up(h - 1);
        world.setBlockState(top.east(), Blocks.DARK_OAK_LOG.getDefaultState(), Block.NOTIFY_ALL);
        world.setBlockState(top.west(), Blocks.DARK_OAK_LOG.getDefaultState(), Block.NOTIFY_ALL);
        world.setBlockState(top.north(), Blocks.DARK_OAK_LOG.getDefaultState(), Block.NOTIFY_ALL);
        world.setBlockState(top.south(), Blocks.DARK_OAK_LOG.getDefaultState(), Block.NOTIFY_ALL);
        if (RANDOM.nextBoolean()) world.setBlockState(top.up(), Blocks.COBWEB.getDefaultState(), Block.NOTIFY_ALL);
    }

    private static void placeCross(ServerWorld world, BlockPos base) {
        if (!world.getBlockState(base).isAir()) base = base.up();
        BlockState block = Blocks.DEEPSLATE_BRICKS.getDefaultState();
        world.setBlockState(base, block, Block.NOTIFY_ALL);
        world.setBlockState(base.up(), block, Block.NOTIFY_ALL);
        world.setBlockState(base.up(2), block, Block.NOTIFY_ALL);
        world.setBlockState(base.up(2).east(), block, Block.NOTIFY_ALL);
        world.setBlockState(base.up(2).west(), block, Block.NOTIFY_ALL);
    }

    private static void placeHelpSign(ServerWorld world, BlockPos base) {
        if (!world.getBlockState(base).isAir()) base = base.up();
        world.setBlockState(base, Blocks.OAK_SIGN.getDefaultState(), Block.NOTIFY_ALL);
        BlockEntity be = world.getBlockEntity(base);
        if (be instanceof SignBlockEntity sign) {
            SignText text = sign.getText(true)
                    .withMessage(0, Text.literal("HELP!!!").formatted(Formatting.DARK_RED))
                    .withMessage(1, Text.literal("HELP!!!").formatted(Formatting.DARK_RED))
                    .withMessage(2, Text.literal("HELP!!!").formatted(Formatting.DARK_RED))
                    .withMessage(3, Text.literal("RUN").formatted(Formatting.BLACK));
            sign.setText(text, true);
            sign.markDirty();
            world.updateListeners(base, world.getBlockState(base), world.getBlockState(base), Block.NOTIFY_ALL);
        }
    }
}
