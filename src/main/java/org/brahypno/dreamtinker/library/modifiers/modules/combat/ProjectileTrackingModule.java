package org.brahypno.dreamtinker.library.modifiers.modules.combat;

import net.minecraft.server.TickTask;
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
import org.brahypno.dreamtinker.tools.DreamtinkerModifiers;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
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

        Predicate<LivingEntity> eligible = target::matches;
        if (lookTarget || DreamtinkerModifiers.Ids.love_shooting.equals(modifier.getId()))
            eligible = new TrackingLock(projectile, target, lookTarget);
        ProjectileGuidance<LivingEntity> guidance = new ProjectileGuidance<>(projectile, GuidanceProfile.DEFAULT,
                LivingEntity.class, eligible);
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

    private static final class TrackingLock implements Predicate<LivingEntity> {
        private static final Map<ServerLevel, Map<Integer, Turn>> PENDING = new WeakHashMap<>();
        private record Turn(S2CEntityLink.Endpoint from, S2CEntityLink.Endpoint to) {}

        private final Projectile projectile;
        private final IJsonPredicate<LivingEntity> filter;
        private final boolean fixed;
        private int announced = -1;

        private TrackingLock(Projectile projectile, IJsonPredicate<LivingEntity> filter, boolean fixed) {
            this.projectile = projectile;
            this.filter = filter;
            this.fixed = fixed;
        }

        @Override
        public boolean test(LivingEntity living) {
            if (!filter.matches(living))
                return false;
            if (announced == living.getId() || !(projectile.level() instanceof ServerLevel level))
                return true;
            Vec3 velocity = projectile.getDeltaMovement();
            Vec3 offset = living.getBoundingBox().getCenter().subtract(projectile.position());
            if (velocity.cross(offset).lengthSqr() <= 1.0E-10 * velocity.lengthSqr() * offset.lengthSqr()){
                announced = -1;
                if (!fixed && PENDING.containsKey(level))
                    PENDING.get(level).remove(projectile.getId());
                return true;
            }

            announced = living.getId();
            var from = new S2CEntityLink.Endpoint(projectile.getId(), projectile.position());
            var to = S2CEntityLink.Endpoint.of(living);
            if (fixed){
                send(level, S2CEntityLink.Style.VIEW_TRACING, List.of(from), to);
            }else {
                // ChangeLib visits successively better candidates. Only the last accepted
                // one steers this arrow. Coalesce simultaneous arrows by their final lock.
                PENDING.computeIfAbsent(level, world -> {
                    var server = world.getServer();
                    server.tell(new TickTask(server.getTickCount(), () -> flush(world)));
                    return new HashMap<>();
                }).put(projectile.getId(), new Turn(from, to));
            }
            return true;
        }

        private static void flush(ServerLevel level) {
            Map<S2CEntityLink.Endpoint, List<S2CEntityLink.Endpoint>> groups = new HashMap<>();
            for (Turn turn : PENDING.remove(level).values())
                groups.computeIfAbsent(turn.to(), key -> new ArrayList<>()).add(turn.from());
            groups.forEach((target, arrows) -> send(level, S2CEntityLink.Style.LOVE_SHOOTING, arrows, target));
        }

        private static void send(ServerLevel level, S2CEntityLink.Style style, List<S2CEntityLink.Endpoint> arrows,
                                 S2CEntityLink.Endpoint target) {
            Vec3 pos = arrows.get(0).position();
            DNetwork.CHANNEL.send(PacketDistributor.NEAR.with(() ->
                    new PacketDistributor.TargetPoint(pos.x, pos.y, pos.z, 48, level.dimension())),
                    new S2CEntityLink(style, arrows, target));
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
