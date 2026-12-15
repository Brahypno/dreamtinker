package org.brahypno.dreamtinker.library.compat.legendary_monsters;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.miauczel.legendary_monsters.Particle.ModParticles;
import net.miauczel.legendary_monsters.Particle.custom.Circle;

public final class MonstrousShockVisuals {
    private MonstrousShockVisuals() {}

    public static void play(ClientLevel level, Vec3 landing) {
        play(level, landing, 4F);
    }

    public static void play(ClientLevel level, Vec3 landing, float radius) {
        // Legendary Monsters' anchor ring uses ten size units per block of radius.
        var ring = new Circle.RingData(0, Mth.HALF_PI, 22, 1F, 1F, 1F, 1F, radius * 10F, false, Circle.EnumRingBehavior.GROW);
        level.addParticle(ring, landing.x, landing.y + 0.08, landing.z, 0, 0, 0);

        var dust = ModParticles.LM_COSY_SMOKE.get();
        var random = level.random;
        double rotation = random.nextDouble() * Mth.TWO_PI;
        for (int i = 0; i < 24; i++){
            double angle = rotation + (i + random.nextDouble()) * Mth.TWO_PI / 24;
            double x = Math.cos(angle);
            double z = Math.sin(angle);
            double offset = 0.6 + random.nextDouble() * 0.9;
            double speed = 0.07 + random.nextDouble() * 0.09;
            level.addParticle(dust, landing.x + x * offset, landing.y + 0.08 + random.nextDouble() * 0.24,
                              landing.z + z * offset, x * speed, 0.015 + random.nextDouble() * 0.03, z * speed);
        }
    }
}
