package com.luismarcelo.creepypasta.entity;

import com.luismarcelo.creepypasta.CreepyPastaNightmareMod;
import com.luismarcelo.creepypasta.NightmareController;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public class NightmareStalkerEntity extends ZombieEntity {
    private int touchCooldown = 0;
    private int breakCooldown = 0;
    private int teleportCooldown = 0;
    private boolean awakened = false;

    public NightmareStalkerEntity(EntityType<? extends NightmareStalkerEntity> entityType, World world) {
        super(entityType, world);
        this.setCanPickUpLoot(false);
        this.setPersistent();
        this.setCustomNameVisible(false);
        this.experiencePoints = 0;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return ZombieEntity.createZombieAttributes()
                .add(EntityAttributes.MAX_HEALTH, 220.0D)
                .add(EntityAttributes.MOVEMENT_SPEED, 0.42D)
                .add(EntityAttributes.ATTACK_DAMAGE, 10.0D)
                .add(EntityAttributes.FOLLOW_RANGE, 96.0D)
                .add(EntityAttributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected boolean burnsInDaylight() {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return CreepyPastaNightmareMod.BREATH_SOUND;
    }

    @Override
    protected SoundEvent getHurtSound(net.minecraft.entity.damage.DamageSource source) {
        return CreepyPastaNightmareMod.MOAN_SOUND;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return CreepyPastaNightmareMod.MOAN_SOUND;
    }

    @Override
    public boolean isBaby() {
        return false;
    }

    @Override
    public boolean canImmediatelyDespawn(double distanceSquared) {
        return false;
    }

    @Override
    public void tick() {
        super.tick();

        if (touchCooldown > 0) touchCooldown--;
        if (breakCooldown > 0) breakCooldown--;
        if (teleportCooldown > 0) teleportCooldown--;

        World world = this.getWorld();
        if (world.isClient() || !(world instanceof ServerWorld serverWorld)) return;

        PlayerEntity closest = world.getClosestPlayer(this, 96.0D);
        if (!(closest instanceof ServerPlayerEntity player) || player.isSpectator()) return;

        boolean seen = isPlayerLookingAtMe(player);
        if (!awakened && seen) {
            awakened = true;
            NightmareController.onStalkerSeen(this, player);
        }

        if (awakened) {
            this.setTarget(player);
            this.getNavigation().startMovingTo(player, 1.35D);
            if (teleportCooldown <= 0 && this.squaredDistanceTo(player) > 16.0D * 16.0D && this.getRandom().nextInt(5) == 0) {
                teleportNear(player);
                teleportCooldown = 120;
            }
        } else {
            this.setTarget(null);
            this.getNavigation().stop();
            this.setVelocity(Vec3d.ZERO);
        }

        if (this.squaredDistanceTo(player) < 2.0D * 2.0D && touchCooldown <= 0) {
            NightmareController.onStalkerTouch(this, player);
            touchCooldown = 120;
            awakened = true;
        }

        if (awakened && breakCooldown <= 0) {
            breakNearbyBlocks(serverWorld);
            breakCooldown = 18 + this.getRandom().nextInt(22);
        }
    }

    private boolean isPlayerLookingAtMe(ServerPlayerEntity player) {
        Vec3d look = player.getRotationVec(1.0F).normalize();
        Vec3d toEntity = this.getEyePos().subtract(player.getEyePos()).normalize();
        return look.dotProduct(toEntity) > 0.982D && player.squaredDistanceTo(this) < 64.0D * 64.0D;
    }

    private void teleportNear(ServerPlayerEntity player) {
        double angle = this.getRandom().nextDouble() * Math.PI * 2.0D;
        double radius = 3.0D + this.getRandom().nextDouble() * 5.0D;
        double x = player.getX() + Math.cos(angle) * radius;
        double z = player.getZ() + Math.sin(angle) * radius;
        double y = player.getY();
        this.refreshPositionAfterTeleport(x, y, z);
        this.getWorld().playSound(null, this.getBlockPos(), CreepyPastaNightmareMod.PRESENCE_SOUND, net.minecraft.sound.SoundCategory.HOSTILE, 1.0F, 0.55F);
    }

    private void breakNearbyBlocks(ServerWorld world) {
        int amount = 2 + this.getRandom().nextInt(5);
        BlockPos base = this.getBlockPos();
        for (int i = 0; i < amount; i++) {
            BlockPos pos = base.add(this.getRandom().nextBetween(-2, 2), this.getRandom().nextBetween(-1, 2), this.getRandom().nextBetween(-2, 2));
            BlockState state = world.getBlockState(pos);
            if (canCorrupt(state, world, pos)) {
                world.breakBlock(pos, false, this);
            }
        }
    }

    private boolean canCorrupt(BlockState state, World world, BlockPos pos) {
        return !state.isAir()
                && !state.isOf(Blocks.BEDROCK)
                && !state.isOf(Blocks.END_PORTAL_FRAME)
                && !state.isOf(Blocks.END_PORTAL)
                && state.getHardness(world, pos) >= 0.0F;
    }
}
