package org.brahypno.dreamtinker.tools.modifiers.traits.armors;

import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import org.brahypno.dreamtinker.network.DNetwork;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import org.jetbrains.annotations.NotNull;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.armor.OnAttackedModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import java.util.List;

public class knockBacker extends Modifier implements OnAttackedModifierHook {
    @Override
    protected void registerHooks(ModuleHookMap.@NotNull Builder hookBuilder) {
        hookBuilder.addHook(this, ModifierHooks.ON_ATTACKED);
        super.registerHooks(hookBuilder);
    }

    @Override
    public void onAttacked(IToolStackView tool, ModifierEntry modifier, EquipmentContext context, EquipmentSlot slotType,
                           DamageSource source, float amount, boolean isDirectDamage) {
        LivingEntity wearer = context.getEntity();
        ItemStack mainhand = wearer.getMainHandItem();
        if (wearer.level().isClientSide || !(source.getEntity() instanceof LivingEntity offender) || !(mainhand.getItem() instanceof IModifiable))
            return;

        ToolStack weapon = ToolStack.from(mainhand);
        float base = (float) wearer.getAttributeValue(Attributes.ATTACK_KNOCKBACK) / 2.0F + 0.4F;
        float knockback = base;
        ToolAttackContext attack = ToolAttackContext.attacker(wearer).target(offender).cooldown(1).applyAttributes().build();
        for (ModifierEntry entry : weapon.getModifierList()){
            knockback = entry.getHook(ModifierHooks.MELEE_HIT).beforeMeleeHit(weapon, entry, attack, amount, base, knockback);
        }
        if (!(knockback > 0))
            return;

        Vec3 before = offender.getDeltaMovement();
        float yaw = offender.getYRot() * Mth.DEG_TO_RAD;
        offender.knockback(knockback, -Mth.sin(yaw), Mth.cos(yaw));
        Vec3 after = offender.getDeltaMovement();
        if (after.subtract(before).horizontalDistanceSqr() < 1.0E-10)
            return;

        // Vanilla halves the previous horizontal velocity before adding the knockback impulse.
        Vec3 impulse = after.subtract(before.scale(0.5)).multiply(1, 0, 1).normalize();
        var packet = new S2CEntityLink(S2CEntityLink.Style.SOLAR_AWAY, List.of(S2CEntityLink.Endpoint.of(offender)),
                                       S2CEntityLink.Endpoint.fixed(impulse));
        DNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> offender), packet);
    }
}
