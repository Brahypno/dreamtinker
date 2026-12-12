package org.brahypno.dreamtinker.mixin.compat.legendary_monsters;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.miauczel.legendary_monsters.item.custom.customArmor.armorItem.AnnihilatorArmorItem;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "net.miauczel.legendary_monsters.item.custom.customArmor.armorItem.AnnihilatorArmorItem", remap = false)
public abstract class LMannChestplateMixin {
    @Redirect(method = "onArmorTick",
              at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V",
                       remap = true))
    private void dreamtinker$syncSupernovaRing(Level world, ParticleOptions particle, double x, double y, double z,
                                               double dx, double dy, double dz, ItemStack stack, Level level, Player player) {
        if (world instanceof ServerLevel server && stack.getItem() != (Object) this)
            server.sendParticles(particle, x, y, z, 1, 0, 0, 0, 0);
        else
            world.addParticle(particle, x, y, z, dx, dy, dz);
    }

    @Redirect(method = "onArmorTick",
              at = @At(value = "FIELD", target = "Lnet/miauczel/legendary_monsters/item/custom/customArmor/armorItem/AnnihilatorArmorItem;chestplateTicks:I",
                       opcode = Opcodes.PUTFIELD))
    private void dreamtinker$keepNativeCounter(AnnihilatorArmorItem item, int ticks, ItemStack stack, Level level, Player player) {
        if (stack.is(item))
            item.chestplateTicks = ticks;
    }
}
