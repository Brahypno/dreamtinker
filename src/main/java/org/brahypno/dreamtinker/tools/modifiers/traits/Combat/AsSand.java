package org.brahypno.dreamtinker.tools.modifiers.traits.Combat;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.PacketDistributor;
import org.brahypno.dreamtinker.network.DNetwork;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import org.brahypno.esotericismtinker.library.modifiers.EsotericismTinkerHook;
import org.brahypno.esotericismtinker.library.modifiers.hook.ProjectileHurtHook;
import org.brahypno.esotericismtinker.utils.CompatUtils.CuriosCompat;
import org.brahypno.esotericismtinker.utils.ETHelper;
import org.jetbrains.annotations.NotNull;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MonsterMeleeHitModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

public class AsSand extends Modifier implements MeleeHitModifierHook, MonsterMeleeHitModifierHook, ProjectileHurtHook {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
                                                   EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};

    private record WearCheck(ItemStack stack, int damage) {
        boolean worn() {
            return stack.isEmpty() || stack.getDamageValue() > damage;
        }
    }

    private static void applyWearToTarget(LivingEntity target, int amount) {
        if (target.isDeadOrDying() || amount <= 0 || !(target.level() instanceof ServerLevel level)){
            return;
        }
        boolean worn = false;
        for (EquipmentSlot slot : SLOTS) {
            ItemStack stack = target.getItemBySlot(slot);
            if (!stack.isEmpty() && stack.isDamageableItem()){
                int before = stack.getDamageValue();
                stack.hurtAndBreak(amount, target, entity -> entity.broadcastBreakEvent(slot));
                worn |= stack.isEmpty() || stack.getDamageValue() > before;
            }
        }
        // Curios invokes the filter immediately before damaging each eligible stack.
        if (worn){
            CuriosCompat.damageAllCurios(target, amount, stack -> true);
        }else {
            var checks = new ArrayList<WearCheck>();
            CuriosCompat.damageAllCurios(target, amount, stack -> {
                checks.add(new WearCheck(stack, stack.getDamageValue()));
                return true;
            });
            if (checks.stream().noneMatch(WearCheck::worn))
                return;
        }
        var endpoint = S2CEntityLink.Endpoint.of(target);
        DNetwork.CHANNEL.send(PacketDistributor.NEAR.with(() ->
                new PacketDistributor.TargetPoint(target.getX(), target.getY(), target.getZ(), 32, level.dimension())),
                new S2CEntityLink(S2CEntityLink.Style.AS_SAND, List.of(), endpoint));
    }

    @Override
    protected void registerHooks(ModuleHookMap.@NotNull Builder hookBuilder) {
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT, ModifierHooks.MONSTER_MELEE_HIT, EsotericismTinkerHook.PROJECTILE_HURT);
        super.registerHooks(hookBuilder);
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        LivingEntity target = ETHelper.getLivingTarget(context.getTarget());
        if (target != null && !target.level().isClientSide){
            applyWearToTarget(target, (int) (damageDealt / 10 * modifier.getLevel()));
        }
    }

    @Override
    public void onMonsterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damage) {
        afterMeleeHit(tool, modifier, context, damage);
    }

    @Override
    public float modifyProjectileHurt(
            ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier, Projectile projectile,
            DamageSource source, @Nullable LivingEntity attacker, LivingEntity target, float amount) {
        if (!target.level().isClientSide){
            applyWearToTarget(target, (int) (amount / 10 * modifier.getLevel()));
        }
        return amount;
    }
}
