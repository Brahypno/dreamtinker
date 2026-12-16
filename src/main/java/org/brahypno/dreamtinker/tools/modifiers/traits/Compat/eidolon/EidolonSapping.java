package org.brahypno.dreamtinker.tools.modifiers.traits.Compat.eidolon;

import elucent.eidolon.network.LifestealEffectPacket;
import elucent.eidolon.network.Networking;
import elucent.eidolon.util.DamageTypeData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import org.brahypno.esotericismtinker.utils.ETHelper;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MonsterMeleeHitModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

public class EidolonSapping extends Modifier implements MeleeHitModifierHook, MonsterMeleeHitModifierHook {
    public boolean isNoLevels() {return false;}

    private final String sap_time = "eidolon_sapping";

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        sapping(context, modifier.getLevel());
    }

    @Override
    public void onMonsterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damage) {
        sapping(context, modifier.getLevel());
    }

    private void sapping(ToolAttackContext context, int level) {
        LivingEntity target = ETHelper.getLivingTarget(context.getTarget());
        if (target == null || target.level().isClientSide || !target.isAlive() || target.invulnerableTime <= 0)
            return;
        long now = target.level().getGameTime();
        CompoundTag data = target.getPersistentData();
        if (data.contains(sap_time) && data.getLong(sap_time) == now)
            return;
        data.putLong(sap_time, now);

        LivingEntity attacker = context.getAttacker();
        float before = target.getHealth();
        int protection = target.invulnerableTime;
        target.invulnerableTime = 0;
        if (!target.hurt(DamageTypeData.source(target.level(), DamageTypes.WITHER, attacker, null), 2.0f * level)){
            target.invulnerableTime = protection;
            return;
        }

        float healing = before - target.getHealth();
        if (healing <= 0)
            return;
        float health = attacker.getHealth();
        attacker.heal(healing);
        if (attacker.getHealth() > health)
            Networking.sendToTracking(attacker.level(), attacker.blockPosition(),
                                      new LifestealEffectPacket(target.blockPosition(), attacker.blockPosition(), 1.0f, 0.125f, 0.1875f));
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT, ModifierHooks.MONSTER_MELEE_HIT);
        super.registerHooks(hookBuilder);
    }
}
