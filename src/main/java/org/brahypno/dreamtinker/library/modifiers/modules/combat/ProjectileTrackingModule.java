package org.brahypno.dreamtinker.library.modifiers.modules.combat;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import org.brahypno.changelib.projectile.GuidanceProfile;
import org.brahypno.changelib.projectile.ProjectileGuidance;
import org.brahypno.dreamtinker.network.DNetwork;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import slimeknights.mantle.data.loadable.primitive.BooleanLoadable;
import slimeknights.mantle.data.loadable.primitive.FloatLoadable;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.mantle.data.predicate.IJsonPredicate;
import slimeknights.mantle.data.predicate.entity.LivingEntityPredicate;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileLaunchModifierHook;
import slimeknights.tconstruct.library.modifiers.modules.ModifierModule;
import slimeknights.tconstruct.library.modifiers.modules.util.ModifierCondition;
import slimeknights.tconstruct.library.modifiers.modules.util.ModuleBuilder;
import slimeknights.tconstruct.library.module.HookProvider;
import slimeknights.tconstruct.library.module.ModuleHook;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Predicate;

/**
 * Enables flight guidance using serializable living entity predicates.
 */
public record ProjectileTrackingModule(
        IJsonPredicate<LivingEntity> target,
        IJsonPredicate<LivingEntity> holder,
        boolean lookTarget,
        float lookRange,
        ModifierCondition<IToolStackView> condition
) implements ModifierModule, ProjectileLaunchModifierHook, ModifierCondition.ConditionalModule<IToolStackView> {
    public static final RecordLoadable<ProjectileTrackingModule> LOADER = RecordLoadable.create(
            LivingEntityPredicate.LOADER.defaultField("target", ProjectileTrackingModule::target),
            LivingEntityPredicate.LOADER.defaultField("holder", ProjectileTrackingModule::holder),
            BooleanLoadable.INSTANCE.defaultField("look_target", false, ProjectileTrackingModule::lookTarget),
            FloatLoadable.FROM_ZERO.defaultField("look_range", 16.0f, ProjectileTrackingModule::lookRange),
            ModifierCondition.TOOL_FIELD,
            ProjectileTrackingModule::new);
    private static final List<ModuleHook<?>> DEFAULT_HOOKS = HookProvider.defaultHooks(ModifierHooks.PROJECTILE_LAUNCH);

    @Override
    public void onProjectileLaunch(
            IToolStackView tool, ModifierEntry modifier, LivingEntity shooter, Projectile projectile,
            @Nullable AbstractArrow arrow, ModDataNBT persistentData, boolean primary) {
        if (projectile.level().isClientSide() || !condition.matches(tool, modifier) || !holder.matches(shooter)){
            return;
        }

        ProjectileGuidance<LivingEntity> guidance = new ProjectileGuidance<>(projectile, GuidanceProfile.DEFAULT,
                LivingEntity.class, lookTarget ? new LookLock(projectile, target) : target::matches);
        if (lookTarget){
            Entity selected = selectLookTarget(shooter, lookRange);
            if (!(selected instanceof LivingEntity living) || !target.matches(living)){
                ProjectileGuidance.detach(projectile);
                return;
            }
            guidance.lockOn(living);
        }
        guidance.attach();
    }

    // For a fixed lock ChangeLib checks this predicate immediately before steering, after
    // rejecting lost, allied, out-of-range and behind-the-projectile targets.
    private static final class LookLock implements Predicate<LivingEntity> {
        private final Projectile projectile;
        private final IJsonPredicate<LivingEntity> filter;
        private boolean announced;

        private LookLock(Projectile projectile, IJsonPredicate<LivingEntity> filter) {
            this.projectile = projectile;
            this.filter = filter;
        }

        @Override
        public boolean test(LivingEntity living) {
            if (!filter.matches(living))
                return false;
            if (!announced && projectile.level() instanceof ServerLevel level){
                Vec3 velocity = projectile.getDeltaMovement();
                Vec3 offset = living.getBoundingBox().getCenter().subtract(projectile.position());
                if (velocity.cross(offset).lengthSqr() > 1.0E-10 * velocity.lengthSqr() * offset.lengthSqr()){
                    announced = true;
                    var from = new S2CEntityLink.Endpoint(projectile.getId(), projectile.position());
                    DNetwork.CHANNEL.send(PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(
                            projectile.getX(), projectile.getY(), projectile.getZ(), 48, level.dimension())),
                            new S2CEntityLink(S2CEntityLink.Style.VIEW_TRACING, List.of(from), S2CEntityLink.Endpoint.of(living)));
                }
            }
            return true;
        }
    }

    /**
     * Resolves the launch-time look target, respecting blocks in front of the entity.
     */
    @Nullable
    private static Entity selectLookTarget(LivingEntity viewer, double range) {
        Vec3 eyePos = viewer.getEyePosition();
        Vec3 look = viewer.getLookAngle();
        Vec3 end = eyePos.add(look.scale(range));
        HitResult blockHit = viewer.level().clip(new ClipContext(
                eyePos, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer));

        double maxDistanceSq = range * range;
        if (blockHit.getType() != HitResult.Type.MISS){
            maxDistanceSq = blockHit.getLocation().distanceToSqr(eyePos);
        }
        AABB searchBox = viewer.getBoundingBox().expandTowards(look.scale(range)).inflate(3.0D, 3.0D, 3.0D);
        Entity best = null;
        double bestDistanceSq = maxDistanceSq;
        for (Entity candidate : viewer.level().getEntities(viewer, searchBox, e -> e.isPickable() && !e.isSpectator())) {
            float pickRadius = Math.max(0.3F, candidate.getPickRadius());
            AABB box = candidate.getBoundingBox().inflate(pickRadius);
            EntityHitResult hit = box.clip(eyePos, end).map(pos -> new EntityHitResult(candidate, pos)).orElse(null);
            if (box.contains(eyePos)){
                if (0.0D <= bestDistanceSq){
                    best = candidate;
                    bestDistanceSq = 0.0D;
                }
                continue;
            }
            if (hit != null){
                double distSq = eyePos.distanceToSqr(hit.getLocation());
                if (distSq < bestDistanceSq){
                    best = candidate;
                    bestDistanceSq = distSq;
                }
            }
        }
        return best;
    }

    @Override
    public List<ModuleHook<?>> getDefaultHooks() {
        return DEFAULT_HOOKS;
    }

    @Override
    public RecordLoadable<ProjectileTrackingModule> getLoader() {
        return LOADER;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder extends ModuleBuilder.Stack<Builder> {
        private IJsonPredicate<LivingEntity> target = LivingEntityPredicate.ANY;
        private IJsonPredicate<LivingEntity> holder = LivingEntityPredicate.ANY;
        private boolean lookTarget;
        private float lookRange = 16.0f;

        public Builder target(IJsonPredicate<LivingEntity> target) {
            this.target = target;
            return this;
        }

        public Builder holder(IJsonPredicate<LivingEntity> holder) {
            this.holder = holder;
            return this;
        }

        /**
         * Locks to the entity under the shooter's crosshair at launch instead of searching nearby entities.
         */
        public Builder lookTarget(float range) {
            this.lookTarget = true;
            this.lookRange = range;
            return this;
        }

        public ProjectileTrackingModule build() {
            return new ProjectileTrackingModule(target, holder, lookTarget, lookRange, condition);
        }
    }
}
