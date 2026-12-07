package org.brahypno.dreamtinker.tools.modifiers.traits.material.ruin_wheel;

import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import org.brahypno.changelib.DamageHelper.DamageProbe;
import org.brahypno.dreamtinker.common.DreamtinkerDamageTypes;
import org.brahypno.dreamtinker.network.DNetwork;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import org.brahypno.esotericismtinker.utils.ETModifierCheck;
import org.joml.Vector3f;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MonsterMeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileHitModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;

import javax.annotation.Nullable;
import java.util.*;

public class RayAttack extends Modifier implements ProjectileHitModifierHook, MeleeHitModifierHook, MonsterMeleeHitModifierHook {
    private static final DustColorTransitionOptions HIT_SPARK =
            new DustColorTransitionOptions(new Vector3f(1.0f, 0.64f, 0.17f), new Vector3f(0.64f, 0.11f, 0.04f), 0.70f);

    private static void triggerBarrelRuin(
            LivingEntity attacker,
            Entity mainTarget,
            DamageSource branchSource,
            float originalDamage,
            int level,
            boolean showPrimaryHit
    ) {
        if (!(attacker.level() instanceof ServerLevel levelObj) || originalDamage <= 0.0F){
            return;
        }

        Vec3 dir = mainTarget.position().subtract(attacker.position());
        if (mainTarget instanceof Projectile projectile){
            // 1. 弹射物仍在飞行时，优先使用当前速度方向
            dir = projectile.getDeltaMovement();

            // 2. 弹射物已落地/插地时，deltaMovement 可能已经被清零；
            //    此时尝试用上一 tick 位置推断飞行方向。
            if (dir.lengthSqr() < 1.0E-4D){
                dir = projectile.position().subtract(
                        new Vec3(projectile.xo, projectile.yo, projectile.zo)
                );
            }

            // 3. 如果 old position 也不可靠，就用攻击者视点到弹射物落点的方向。
            if (dir.lengthSqr() < 1.0E-4D){
                dir = projectile.position().subtract(attacker.getEyePosition());
            }
        }
        if (dir.lengthSqr() < 1.0E-4D){
            dir = attacker.getLookAngle();
        }
        if (dir.lengthSqr() < 1.0E-4D){
            return;
        }
        dir = dir.normalize();

        double distance = 4.5D + 2.75D * level;
        double step = 0.75D;
        double radius = 0.65D;

        float damage = originalDamage * (0.45F + 0.10F * level);
        int maxTargets = 1 + level / 2;

        Set<UUID> hitEntities = new HashSet<>();
        hitEntities.add(attacker.getUUID());
        hitEntities.add(mainTarget.getUUID());

        int hit = 0;
        Vec3 visualStart = mainTarget.position();
        if (mainTarget instanceof LivingEntity living){
            visualStart = visualStart.add(0, living.getBbHeight() * 0.78, 0);
            if (showPrimaryHit)
                spawnImpactSparks(levelObj, living);
        }
        double scanned = 0;

        for (double traveled = step; traveled <= distance && hit < maxTargets; traveled += step) {
            scanned = traveled;
            Vec3 center = mainTarget.position().add(dir.scale(traveled));
            AABB box = new AABB(
                    center.x - radius, center.y - radius, center.z - radius,
                    center.x + radius, center.y + radius, center.z + radius
            );

            List<LivingEntity> candidates = levelObj.getEntitiesOfClass(
                    LivingEntity.class,
                    box,
                    entity -> entity.isAlive()
                              && !hitEntities.contains(entity.getUUID())
                              && !attacker.isAlliedTo(entity)
                              && !(entity instanceof ArmorStand stand && stand.isMarker())
            );

            candidates.sort(Comparator.comparingDouble(entity -> entity.distanceToSqr(center)));

            for (LivingEntity pierceTarget : candidates) {
                boolean hurt = DamageProbe.mediumDamageBoolean(pierceTarget, branchSource, damage);
                if (hurt){
                    spawnImpactSparks(levelObj, pierceTarget);
                    hitEntities.add(pierceTarget.getUUID());
                    damage *= 0.70F;
                    hit++;
                    break;
                }
            }
        }
        if (scanned > 0){
            // A successful primary impact fires the ray even if the follow-through finds no target.
            Vec3 visualEnd = visualStart.add(dir.scale(scanned));
            Vec3 midpoint = visualStart.lerp(visualEnd, 0.5);
            DNetwork.CHANNEL.send(PacketDistributor.NEAR.with(
                    () -> new PacketDistributor.TargetPoint(midpoint.x, midpoint.y, midpoint.z, 32, levelObj.dimension())),
                    new S2CEntityLink(S2CEntityLink.Style.DOOM_RAY, List.of(S2CEntityLink.Endpoint.fixed(visualStart)),
                                      S2CEntityLink.Endpoint.fixed(visualEnd)));
        }
    }

    private static void spawnImpactSparks(ServerLevel level, LivingEntity target) {
        double y = target.getY(0.78);
        double spread = Math.max(0.16, target.getBbWidth() * 0.37);
        level.sendParticles(HIT_SPARK, target.getX(), y, target.getZ(), 19, spread, 0.25, spread, 0.14);
        level.sendParticles(ParticleTypes.SMALL_FLAME, target.getX(), y, target.getZ(), 9, spread * 0.70, 0.19, spread * 0.70, 0.12);
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        Entity target = context.getTarget();
        if (!target.level().isClientSide){
            float Theoretical_damage = Math.max(0.5f, ETModifierCheck.getMeleeDamage(context.getAttacker(), context.getTarget(), tool, true));
            Theoretical_damage = Math.max(Theoretical_damage, damageDealt);
            DamageSource dmg = DreamtinkerDamageTypes.source(target.level().registryAccess(), DreamtinkerDamageTypes.ruin_wheel, context.makeDamageSource());
            triggerBarrelRuin(context.getAttacker(), target, dmg, Theoretical_damage, modifier.getLevel(), true);
        }
    }

    @Override
    public boolean onProjectileHitEntity(ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier, Projectile projectile, EntityHitResult hit, @Nullable LivingEntity attacker, @Nullable LivingEntity target, boolean notBlocked) {
        float damage = ETModifierCheck.getDamage(projectile);
        if (null != target && null != attacker && attacker.isAlive() && !attacker.level().isClientSide){
            DamageSource dmg = DreamtinkerDamageTypes.source(target.level().registryAccess(), DreamtinkerDamageTypes.ruin_wheel, projectile, attacker);
            triggerBarrelRuin(attacker, target, dmg, damage, modifier.getLevel(), notBlocked);
        }
        return false;
    }

    @Override
    public boolean onProjectileHitsBlock(ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier, Projectile projectile, BlockHitResult hit, @Nullable LivingEntity owner) {
        float damage = ETModifierCheck.getDamage(projectile);
        if (null != owner && owner.isAlive() && !owner.level().isClientSide){
            DamageSource dmg = DreamtinkerDamageTypes.source(owner.level().registryAccess(), DreamtinkerDamageTypes.ruin_wheel, projectile, owner);
            triggerBarrelRuin(owner, projectile, dmg, damage, modifier.getLevel(), false);
        }
        return false;
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        hookBuilder.addHook(this, ModifierHooks.PROJECTILE_HIT, ModifierHooks.MELEE_HIT, ModifierHooks.MONSTER_MELEE_HIT);
        super.registerHooks(hookBuilder);
    }

    @Override
    public void onMonsterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damage) {
        afterMeleeHit(tool, modifier, context, damage);
    }
}
