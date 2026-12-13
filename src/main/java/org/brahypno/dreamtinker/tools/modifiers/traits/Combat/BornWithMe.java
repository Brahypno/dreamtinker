package org.brahypno.dreamtinker.tools.modifiers.traits.Combat;

import net.minecraft.network.chat.Component;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.network.PacketDistributor;
import org.brahypno.dreamtinker.network.DNetwork;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import org.brahypno.esotericismtinker.utils.ETHelper;
import org.jetbrains.annotations.NotNull;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MonsterMeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.display.TooltipModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.helper.ToolAttackUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public class BornWithMe extends Modifier implements MeleeDamageModifierHook, MeleeHitModifierHook, MonsterMeleeHitModifierHook, TooltipModifierHook {
    private float buff(int level) {
        return .5f + .2f * level;
    }

    @Override
    protected void registerHooks(ModuleHookMap.@NotNull Builder hookBuilder) {
        hookBuilder.addHook(this, ModifierHooks.MELEE_DAMAGE, ModifierHooks.MONSTER_MELEE_DAMAGE, ModifierHooks.MELEE_HIT, ModifierHooks.MONSTER_MELEE_HIT,
                            ModifierHooks.TOOLTIP);
        super.registerHooks(hookBuilder);
    }

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float baseDamage, float damage) {
        if (context.isExtraAttack()){
            damage *= (1 + buff(modifier.getLevel()));
        }
        return damage;
    }

    @Override
    public void addTooltip(IToolStackView tool, @NotNull ModifierEntry modifier, @javax.annotation.Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag) {
        Component statName = TooltipModifierHook.statName(modifier.getModifier(), ToolStats.ATTACK_DAMAGE);
        if (ToolStats.ATTACK_DAMAGE.supports(tool.getItem()))
            TooltipModifierHook.addPercentBoost(modifier.getModifier(), statName, buff(modifier.getLevel()), tooltip);
    }

    private static final double MIN_HEALTH_RATIO_GAP = 0.25;
    private static final int MAX_CINDERS = 4;
    private final Map<LivingEntity, List<S2CEntityLink.Endpoint>> pending = new WeakHashMap<>();

    // Extra attacks may re-enter this hook. Batch confirmed contacts once per attacker.
    private void queueCinder(ServerLevel level, LivingEntity attacker, S2CEntityLink.Endpoint contact) {
        var contacts = pending.computeIfAbsent(attacker, owner -> {
            var server = level.getServer();
            var anchor = S2CEntityLink.Endpoint.of(owner);
            server.tell(new TickTask(server.getTickCount(), () -> {
                var hits = pending.remove(owner);
                if (hits == null || hits.isEmpty())
                    return;
                Vec3 pos = anchor.position();
                DNetwork.CHANNEL.send(PacketDistributor.NEAR.with(() ->
                        new PacketDistributor.TargetPoint(pos.x, pos.y, pos.z, 40, level.dimension())),
                        new S2CEntityLink(S2CEntityLink.Style.CINDER_CASCADE, hits, anchor));
            }));
            return new ArrayList<>();
        });
        if (contacts.size() < MAX_CINDERS && contacts.stream().noneMatch(hit -> hit.entityId() == contact.entityId()))
            contacts.add(contact);
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        Level level = context.getLevel();
        LivingEntity victim = ETHelper.getLivingTarget(context.getTarget());

        if (null != victim && !level.isClientSide){
            LivingEntity attacker = context.getAttacker();
            double attackerRatio = (double) attacker.getHealth() / attacker.getMaxHealth();
            double victimRatio = (double) victim.getHealth() / victim.getMaxHealth();
            if (victim.isDeadOrDying() || victimRatio >= attackerRatio + MIN_HEALTH_RATIO_GAP){
                AttributeInstance reach = attacker.getAttribute(ForgeMod.ENTITY_REACH.get());
                double range = null != reach ? reach.getValue() + 0.5 : 1.5;
                if (range > 0){
                    AABB attackerBox = attacker.getBoundingBox();
                    AABB searchBox = attackerBox.inflate(range, 0.75D, range);
                    Entity rootVehicle = attacker.getRootVehicle();
                    for (LivingEntity aoeTarget : level.getEntitiesOfClass(LivingEntity.class, searchBox,
                                                                           aoeTarget -> aoeTarget != attacker
                                                                                        && aoeTarget != victim
                                                                                        && aoeTarget != rootVehicle
                                                                                        && !aoeTarget.isDeadOrDying()
                                                                                        && !attacker.isAlliedTo(aoeTarget)
                                                                                        && (!(aoeTarget instanceof ArmorStand stand) || !stand.isMarker())
                    )) {
                        if (aoeTarget.isAlive() && !aoeTarget.isRemoved()){
                            float health = aoeTarget.getHealth();
                            float absorption = aoeTarget.getAbsorptionAmount();
                            Vec3 center = aoeTarget.getBoundingBox().getCenter();
                            Vec3 contact = aoeTarget.getBoundingBox().clip(attacker.getEyePosition(), center).orElse(center);
                            ToolAttackUtil.performAttack(tool,
                                                         ToolAttackContext.attacker(attacker).target(aoeTarget).cooldown(1).applyAttributes().extraAttack()
                                                                          .build());
                            if (level instanceof ServerLevel server && (aoeTarget.getHealth() < health || aoeTarget.getAbsorptionAmount() < absorption))
                                queueCinder(server, attacker, new S2CEntityLink.Endpoint(aoeTarget.getId(), contact));
                        }
                        break;
                    }
                }
            }
        }
        if (context.isExtraAttack()){
            float expected = damageDealt * 0.05f * modifier.getLevel();
            context.getAttacker().setSecondsOnFire(5);
            context.getTarget().setSecondsOnFire(5);
            context.getAttacker().hurt(context.makeDamageSource(), expected);
        }
    }

    @Override
    public void onMonsterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damage) {
        afterMeleeHit(tool, modifier, context, damage);
    }
}
