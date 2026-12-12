package org.brahypno.dreamtinker.mixin.compat.legendary_monsters;


import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

import static org.brahypno.dreamtinker.tools.DreamtinkerModifiers.annihilator_armor_power;

@Pseudo
@Mixin(targets = "net.miauczel.legendary_monsters.event.ForgeEvents", remap = false)
public class LMannLeggingsMixin {
    @Redirect(
            method = "onLivingHurt(Lnet/minecraftforge/event/entity/living/LivingAttackEvent;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z",
                    ordinal = 1,
                    remap = true
            ),
            remap = false
    )
    private static boolean dreamtinker$bypassAnnihilatorLeggings(ItemStack stack, Item p_150931_) {
        return stack.is(p_150931_) || (stack.is(TinkerTags.Items.LEGGINGS) || stack.is(TinkerTags.Items.HELMETS)) &&
                                      0 < ModifierUtil.getModifierLevel(stack, annihilator_armor_power.getId());
    }

    @Redirect(method = "onLivingHurt(Lnet/minecraftforge/event/entity/living/LivingAttackEvent;)V",
              at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V",
                       ordinal = 0, remap = true), remap = false)
    private static void dreamtinker$syncLeggingsRing(Level level, ParticleOptions particle, double x, double y, double z,
                                                     double dx, double dy, double dz, LivingAttackEvent event) {
        if (level instanceof ServerLevel server && event.getSource().getDirectEntity() instanceof Player attacker
            && ModifierUtil.getModifierLevel(attacker.getItemBySlot(EquipmentSlot.LEGS), annihilator_armor_power.getId()) > 0){
            server.sendParticles(particle, x, y, z, 1, 0, 0, 0, 0);
        } else {
            level.addParticle(particle, x, y, z, dx, dy, dz);
        }
    }
}
