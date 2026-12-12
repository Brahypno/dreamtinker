package org.brahypno.dreamtinker.mixin.compat.legendary_monsters;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo
@Mixin(targets = "net.miauczel.legendary_monsters.item.custom.customArmor.armorItem.AnnihilatorArmorItem", remap = false)
public interface LMannChestplateAccessor {
    @Invoker("Sphereparticle")
    void dreamtinker$spawnShell(ParticleOptions particle, float yOffset, float forwardOffset, float radius, Player player);
}
