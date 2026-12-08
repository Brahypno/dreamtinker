package org.brahypno.dreamtinker.Entity;

import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import javax.annotation.Nullable;

public class WingSlashProjectile extends AbstractSlashProjectile {
    public static final float BROKEN_OATH_BLADE_PIXEL = 0.14f;
    private static final EntityDataAccessor<Boolean> BROKEN_OATH =
            SynchedEntityData.defineId(WingSlashProjectile.class, EntityDataSerializers.BOOLEAN);
    private static final DustColorTransitionOptions OATH_SHARD =
            new DustColorTransitionOptions(new Vector3f(0.58f, 0.51f, 0.73f), new Vector3f(0.16f, 0.09f, 0.22f), 0.85f);

    public WingSlashProjectile(EntityType<? extends WingSlashProjectile> type, Level level) {
        super(type, level);
    }

    public WingSlashProjectile(Level level) {
        this(DreamtinkerEntityTypes.WING_SLASH.get(), level);
    }

    public WingSlashProjectile(EntityType<? extends WingSlashProjectile> type, Level level, LivingEntity owner) {
        super(type, level, owner);
    }

    public static void shootBrokenOath(Level level, LivingEntity owner, Vec3 direction, float power,
                                       int life, byte pierce, double speed) {
        var projectile = new WingSlashProjectile(DreamtinkerEntityTypes.WING_SLASH.get(), level, owner);
        projectile.entityData.set(BROKEN_OATH, true);
        shootProjectile(projectile, level, owner, direction, power, life, pierce, speed,
                        0xBFD5FF, 230, 1.35f, 0.85f, 0f);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(BROKEN_OATH, false);
    }

    public boolean isBrokenOath() {
        return entityData.get(BROKEN_OATH);
    }

    @Override
    protected double getEntityHitHalfWidth() {
        // Approximate the solid blade, excluding its translucent trailing fringe.
        return isBrokenOath() ? 6 * BROKEN_OATH_BLADE_PIXEL : super.getEntityHitHalfWidth();
    }

    @Override
    protected double getEntityHitHalfHeight() {
        return isBrokenOath() ? 8 * BROKEN_OATH_BLADE_PIXEL : super.getEntityHitHalfHeight();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (isBrokenOath())
            tag.putBoolean("BrokenOath", true);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(BROKEN_OATH, tag.getBoolean("BrokenOath"));
    }

    @Override
    protected void doPostHurtEffects(Entity target, @Nullable Entity owner) {
        super.doPostHurtEffects(target, owner);
        spawnOathImpact(target.position().add(0, target.getBbHeight() * 0.65, 0));
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        spawnOathImpact(hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(0.08)));
        super.onHitBlock(hit);
    }

    private void spawnOathImpact(Vec3 point) {
        if (isBrokenOath() && level() instanceof ServerLevel serverLevel){
            serverLevel.sendParticles(OATH_SHARD, point.x, point.y, point.z, 19, 0.29, 0.25, 0.29, 0.13);
            serverLevel.sendParticles(ParticleTypes.SMOKE, point.x, point.y, point.z, 3, 0.22, 0.18, 0.22, 0.06);
        }
    }

    @Override
    protected void spawnClientParticles() {
        if (!isBrokenOath())
            return;
        Vec3 motion = getDeltaMovement();
        Vec3 behind = position().subtract(motion.scale(0.50));
        if (tickCount % 4 == 0)
            level().addParticle(ParticleTypes.SMOKE, behind.x, behind.y, behind.z, 0, 0.01, 0);
        Vec3 across = new Vec3(-motion.z, 0, motion.x).normalize().scale((tickCount & 1) == 0 ? 0.22 : -0.22);
        Vec3 ember = behind.add(across);
        level().addParticle(OATH_SHARD, ember.x, ember.y + 0.04, ember.z, 0, 0.008, 0);
    }

    public static WingSlashProjectile shootFrom(
            Level level,
            LivingEntity owner,
            float power,
            int maxLife,
            byte pierceLevel,
            double speed
    ) {
        return shootFrom(
                level,
                owner,
                owner.getLookAngle(),
                power,
                maxLife,
                pierceLevel,
                speed,
                0xEDE9DD,
                220,
                1.0F,
                1.0F,
                18.0F
        );
    }

    public static WingSlashProjectile shootFrom(
            Level level,
            LivingEntity owner,
            float power,
            int maxLife,
            byte pierceLevel,
            double speed,
            int rgb,
            int alpha,
            float lengthScale,
            float widthScale,
            float spinSpeed
    ) {
        return shootFrom(
                level,
                owner,
                owner.getLookAngle(),
                power,
                maxLife,
                pierceLevel,
                speed,
                rgb,
                alpha,
                lengthScale,
                widthScale,
                spinSpeed
        );
    }

    public static WingSlashProjectile shootFrom(
            Level level,
            LivingEntity owner,
            Vec3 direction,
            float power,
            int maxLife,
            byte pierceLevel,
            double speed,
            int rgb,
            int alpha,
            float lengthScale,
            float widthScale,
            float spinSpeed
    ) {
        return shootProjectile(
                new WingSlashProjectile(DreamtinkerEntityTypes.WING_SLASH.get(), level, owner),
                level,
                owner,
                direction,
                power,
                maxLife,
                pierceLevel,
                speed,
                rgb,
                alpha,
                lengthScale,
                widthScale,
                spinSpeed
        );
    }

    public static WingSlashProjectile shootFrom(
            Level level,
            LivingEntity owner,
            Vec3 direction,
            float power,
            int maxLife,
            float maxDistance,
            byte pierceLevel,
            double speed,
            int rgb,
            int alpha,
            float lengthScale,
            float widthScale,
            float spinSpeed
    ) {
        return shootProjectile(
                new WingSlashProjectile(DreamtinkerEntityTypes.WING_SLASH.get(), level, owner),
                level,
                owner,
                direction,
                power,
                maxLife,
                maxDistance,
                pierceLevel,
                speed,
                rgb,
                alpha,
                lengthScale,
                widthScale,
                spinSpeed
        );
    }
}
