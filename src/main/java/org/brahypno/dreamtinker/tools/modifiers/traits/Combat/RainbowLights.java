package org.brahypno.dreamtinker.tools.modifiers.traits.Combat;

import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import org.brahypno.changelib.DamageHelper.DamageProbe;
import org.brahypno.dreamtinker.common.DreamtinkerDamageTypes;
import org.brahypno.dreamtinker.library.client.utils.model.RainbowTextUtil;
import org.brahypno.dreamtinker.network.DNetwork;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import org.brahypno.esotericismtinker.utils.ETModifierCheck;
import org.jetbrains.annotations.NotNull;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MonsterMeleeHitModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import java.util.List;

public class RainbowLights extends Modifier implements MeleeDamageModifierHook, MeleeHitModifierHook, MonsterMeleeHitModifierHook {
    Component myName = null;

    @Override
    protected void registerHooks(ModuleHookMap.@NotNull Builder hookBuilder) {
        hookBuilder.addHook(this, ModifierHooks.MELEE_DAMAGE, ModifierHooks.MONSTER_MELEE_DAMAGE, ModifierHooks.MELEE_HIT, ModifierHooks.MONSTER_MELEE_HIT);
        super.registerHooks(hookBuilder);
    }

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float baseDamage, float damage) {
        return damage / (7.0f + modifier.getLevel());
    }

    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        float Theoretical_damage = Math.max(0.5f, ETModifierCheck.getMeleeDamage(context.getAttacker(), context.getTarget(), tool, false));
        Theoretical_damage = Math.max(Theoretical_damage, damageDealt);
        Entity victim = context.getTarget();
        if (!victim.level().isClientSide){
            int inv = victim.invulnerableTime;
            Vec3 impact = victim.getBoundingBox().getCenter();
            boolean hit = false;
            for (int i = 0; i < 9 + modifier.getLevel() && victim.isAlive(); i++) {
                DamageSource source =
                        DreamtinkerDamageTypes.randomSourceNotSame(victim.level().registryAccess(), context.makeDamageSource(), victim.level().random);
                DamageProbe.clearDamageGuards(victim);
                // Evaluate every strike, even after the first successful hit.
                hit |= DamageProbe.damageHandler(victim, source, Theoretical_damage);
            }
            victim.invulnerableTime = inv;
            if (hit){
                var target = new S2CEntityLink.Endpoint(victim.getId(), impact);
                var packet = new S2CEntityLink(S2CEntityLink.Style.RAINBOW_LIGHTS, List.of(target),
                                               S2CEntityLink.Endpoint.of(context.getAttacker()));
                DNetwork.CHANNEL.send(PacketDistributor.NEAR.with(() ->
                        new PacketDistributor.TargetPoint(impact.x, impact.y, impact.z, 32, victim.level().dimension())), packet);
            }
        }
    }

    @Override
    public void onMonsterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damage) {
        afterMeleeHit(tool, modifier, context, damage);
    }

    @Override
    public @NotNull Component getDisplayName(int level) {
        if (myName == null){
            myName = RainbowTextUtil.rainbowKeyBand(getTranslationKey(), 0.05f, 0.70f);
        }
        return myName;
    }
}
