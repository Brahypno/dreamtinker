package org.brahypno.dreamtinker.tools.modifiers.traits.Compat.goety;

import com.Polarice3.Goety.client.particles.AbsorbTrailParticleOption;
import com.Polarice3.Goety.common.effects.GoetyEffects;
import com.Polarice3.Goety.config.ItemConfig;
import com.Polarice3.Goety.config.MainConfig;
import com.Polarice3.Goety.utils.SEHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Dark-metal behavior for melee and harvest tools.
 */
public class GoetyDarkMetalAttackModifier extends Modifier implements MeleeHitModifierHook {
    @Override
    protected void registerHooks(ModuleHookMap.@NotNull Builder hookBuilder) {
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT);
        super.registerHooks(hookBuilder);
    }

    @Override
    public void afterMeleeHit(
            IToolStackView tool, ModifierEntry modifier, ToolAttackContext context,
            float damageDealt) {
        LivingEntity target = context.getLivingTarget();
        Player player = context.getPlayerAttacker();
        if (target == null || player == null || player.level().isClientSide){
            return;
        }

        target.addEffect(new MobEffectInstance(GoetyEffects.WANE.get(), 40 + player.getRandom().nextInt(21)));

        int soulMultiplier = SEHelper.SoulMultiply(player, context.makeDamageSource());
        if (tool.hasTag(TinkerTags.Items.SCYTHES)){
            if (SEHelper.getSoulGiven(target) > 0){
                returnSouls(player, target, ItemConfig.DarkScytheSouls.get() * soulMultiplier);
            }
            return;
        }

        if (tool.hasTag(TinkerTags.Items.SMALL_TOOLS) && tool.hasTag(ItemTags.SWORDS)){
            float before = player.getHealth();
            player.heal(damageDealt * 0.05f * soulMultiplier);
            if (player.getHealth() > before)
                absorb(player, target, 0xAA0000);
            return;
        }

        // Goety has already granted the normal kill reward; add only the difference needed to reach 1.5x.
        if (target.isDeadOrDying()){
            int baseSouls = SEHelper.getSoulGiven(target);
            int normal = Mth.floor(baseSouls * (float) soulMultiplier);
            int boosted = Mth.floor(baseSouls * soulMultiplier * 1.5f);
            int configMultiplier = Mth.clamp(MainConfig.SoulTakenMultiplier.get(), 1, Integer.MAX_VALUE);
            int extra = (boosted - normal) * configMultiplier;
            if (extra > 0){
                returnSouls(player, target, extra);
            }
        }
    }

    private static void returnSouls(Player player, LivingEntity target, int amount) {
        // Compare only the modifier reward, excluding any normal Goety kill payout.
        int before = SEHelper.getSoulAmountInt(player);
        SEHelper.increaseSouls(player, amount);
        if (SEHelper.getSoulAmountInt(player) > before)
            absorb(player, target, 0x45DCCF);
    }

    private static void absorb(Player player, LivingEntity target, int color) {
        if (player.level() instanceof ServerLevel level){
            var destination = player.position().add(0, player.getBbHeight() * 0.6, 0);
            var trail = new AbsorbTrailParticleOption(destination, color, 10);
            double spread = Math.min(0.45, target.getBbWidth() * 0.42);
            level.sendParticles(trail, target.getX(), target.getY(0.55), target.getZ(), 18,
                                spread, Math.min(0.5, target.getBbHeight() * 0.22), spread, 0);
        }
    }
}
