package org.brahypno.dreamtinker.tools.modifiers.traits.Compat.enigmaticLegacy.material.soul_aether;

import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.network.PacketDistributor;
import org.brahypno.dreamtinker.common.DreamtinkerEffects;
import org.brahypno.dreamtinker.network.DNetwork;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import org.brahypno.dreamtinker.tools.DreamtinkerModifiers;
import org.brahypno.dreamtinker.tools.modifiers.traits.Compat.enigmaticLegacy.CursedRingBound;
import org.brahypno.dreamtinker.utils.CompatUtils.EnigmaticLegacyCompat;
import org.brahypno.esotericismtinker.utils.ETHelper;
import org.jetbrains.annotations.NotNull;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.build.ModifierRemovalHook;
import slimeknights.tconstruct.library.modifiers.hook.build.ValidateModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MonsterMeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileHitModifierHook;
import slimeknights.tconstruct.library.modifiers.modules.build.ModifierTraitModule;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import static org.brahypno.dreamtinker.config.DreamtinkerConfig.ExilesFaultyAbsorbHPPercentage;
import static org.brahypno.dreamtinker.config.DreamtinkerConfig.ExilesFaultyCurseHPPercentage;

public class ExilesFaulty extends Modifier implements ProjectileHitModifierHook, MeleeHitModifierHook, MonsterMeleeHitModifierHook, ModifierRemovalHook, ValidateModifierHook {
    // The curse runs before damage. Combine its visual with the result of this same attack.
    private final Map<ToolAttackContext, Float> pendingCuts = new WeakHashMap<>();

    @Override
    protected void registerHooks(ModuleHookMap.@NotNull Builder hookBuilder) {
        hookBuilder.addHook(this, ModifierHooks.PROJECTILE_HIT, ModifierHooks.MELEE_HIT, ModifierHooks.MONSTER_MELEE_HIT, ModifierHooks.REMOVE,
                            ModifierHooks.VALIDATE);
        hookBuilder.addModule(new ModifierTraitModule(DreamtinkerModifiers.cursed_ring_bound.getId(), 1, true));
        super.registerHooks(hookBuilder);
    }

    @Override
    public Component onRemoved(IToolStackView tool, Modifier modifier) {
        tool.getPersistentData().remove(CursedRingBound.TAG_DEEP_CURSE);
        return null;
    }

    @Override
    public Component validate(IToolStackView tool, ModifierEntry modifier) {
        tool.getPersistentData().putBoolean(CursedRingBound.TAG_DEEP_CURSE, true);
        return null;
    }

    @Override
    public float beforeMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damage, float baseKnockback, float knockback) {
        LivingEntity target = ETHelper.getLivingTarget(context.getTarget());
        LivingEntity attacker = context.getAttacker();
        if (target != null && !target.level().isClientSide){
            float before = target.getHealth();
            if (applyCurse(attacker, target))
                pendingCuts.put(context, before - target.getHealth());
        }

        return knockback;
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        if (context.getAttacker().level().isClientSide)
            return;
        Float cut = pendingCuts.remove(context);
        // Tinkers snapshots health before the curse, even when LivingHurtEvent later cancels the weapon hit.
        float gain = cut != null && damageDealt <= cut ? 0 : absorptionFor(damageDealt);
        resolveHit(context.getAttacker(), ETHelper.getLivingTarget(context.getTarget()), gain, cut != null);
    }

    @Override
    public void failedMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageAttempted) {
        if (!context.getAttacker().level().isClientSide && pendingCuts.remove(context) != null)
            resolveHit(context.getAttacker(), ETHelper.getLivingTarget(context.getTarget()), 0, true);
    }

    @Override
    public boolean onProjectileHitEntity(ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier, Projectile projectile, EntityHitResult hit, @Nullable LivingEntity attacker, @Nullable LivingEntity target, boolean notBlocked) {
        if (null != attacker && !attacker.level().isClientSide){
            float data = (float) (projectile.getDeltaMovement().length() * (projectile instanceof AbstractArrow arrow ? arrow.getBaseDamage() : 1));
            resolveHit(attacker, target, absorptionFor(data), applyCurse(attacker, target));
        }
        return false;
    }

    private boolean applyCurse(LivingEntity attacker, @Nullable LivingEntity target) {
        boolean cut = false;
        if (attacker instanceof Player player){
            float cursesPercentage = (float) (EnigmaticLegacyCompat.getCurseAmount(player) * ExilesFaultyCurseHPPercentage.get());
            if (target != null){
                float targetHealth = 1 < cursesPercentage ? 1 : target.getMaxHealth() * (1 - cursesPercentage);
                float before = target.getHealth();
                if (targetHealth < before)
                    target.setHealth(targetHealth);
                cut = target.getHealth() < before;
                target.removeEffect(DreamtinkerEffects.cursed.get());
                target.addEffect(new MobEffectInstance(DreamtinkerEffects.cursed.get(), 100, 0, false, false, false));
            }
            float attackerHealth = 1 < cursesPercentage ? 1 : attacker.getMaxHealth() * (1 - cursesPercentage);
            if (attackerHealth < attacker.getHealth())
                attacker.setHealth(attackerHealth);
        }
        return cut;
    }

    private float absorptionFor(float damage) {
        return (float) (damage * ExilesFaultyAbsorbHPPercentage.get());
    }

    private void resolveHit(LivingEntity attacker, @Nullable LivingEntity target, float gain, boolean cut) {
        float before = attacker.getAbsorptionAmount();
        if (gain > 0 && before < attacker.getMaxHealth())
            attacker.setAbsorptionAmount(Math.min(before + gain, attacker.getMaxHealth()));
        int feedback = cut ? S2CEntityLink.EXILES_CUT : 0;
        if (attacker.getAbsorptionAmount() > before)
            feedback |= S2CEntityLink.EXILES_RETURN;
        if (target != null && target != attacker && feedback != 0){
            var packet = new S2CEntityLink(S2CEntityLink.Style.EXILES_FAULTY, List.of(S2CEntityLink.Endpoint.of(target)),
                                           S2CEntityLink.Endpoint.of(attacker), feedback);
            DNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> attacker), packet);
        }
    }

    @Override
    public void onMonsterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damage) {
        LivingEntity attacker = context.getAttacker();
        LivingEntity target = ETHelper.getLivingTarget(context.getTarget());
        if (target != null && !attacker.level().isClientSide)
            resolveHit(attacker, target, damage, applyCurse(attacker, target));
    }
}
