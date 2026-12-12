package org.brahypno.dreamtinker.library.compat.legendary_monsters;

import net.minecraft.world.entity.player.Player;
import net.miauczel.legendary_monsters.Particle.ModParticles;
import net.miauczel.legendary_monsters.item.ModItems;
import org.brahypno.dreamtinker.mixin.compat.legendary_monsters.LMannChestplateAccessor;

public final class AnnihilatorArmorVisuals {
    private AnnihilatorArmorVisuals() {}

    public static void spawnShell(Player player) {
        if (ModItems.ANNIHILATOR_CHESTPLATE.get() instanceof LMannChestplateAccessor armor)
            armor.dreamtinker$spawnShell(ModParticles.SMALL_ANNIHILATION_FLAME.get(), 0.35F, 0, 2, player);
    }
}
