package org.brahypno.dreamtinker.library.compat.legendary_monsters;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.miauczel.legendary_monsters.Particle.ModParticles;
import net.miauczel.legendary_monsters.Particle.custom.Circle;
import org.brahypno.dreamtinker.network.S2CEntityLink;

public final class AnnihilationBurstVisuals {
    private AnnihilationBurstVisuals() {}

    public static void play(ClientLevel level, S2CEntityLink message) {
        Vec3 impact = message.sources().get(0).position();
        Vec3 normal = message.recipient().position().subtract(impact);
        Vec3 center = impact.add(normal.scale(0.08));
        var flash = ModParticles.ANNIHILATION_EXPLOSION.get();
        level.addParticle(flash, center.x, center.y, center.z, 0, 0, 0);

        boolean wall = Math.abs(normal.x) + Math.abs(normal.z) > 0;
        float yaw = wall && normal.x != 0 ? Mth.HALF_PI : 0;
        float pitch = wall ? 0 : Mth.HALF_PI;
        var ring = new Circle.RingData(yaw, pitch, 17, 0.24F, 0.91F, 0.42F, 0.86F, 24F, false,
                                       Circle.EnumRingBehavior.SHRINK);
        level.addParticle(ring, center.x, center.y, center.z, 0, 0, 0);

        var flame = ModParticles.SMALL_ANNIHILATION_FLAME.get();
        for (int i = 0; i < 16; i++){
            double angle = i * Math.PI * 2 / 16;
            Vec3 radial = wall ? new Vec3(-normal.z * Math.cos(angle), Math.sin(angle), normal.x * Math.cos(angle))
                               : new Vec3(Math.cos(angle), 0, Math.sin(angle));
            Vec3 offset = radial.scale(1.3 + (i % 4) * 0.27);
            Vec3 point = center.add(offset).add(normal.scale(wall ? 0.10 : 0.04)).add(0, wall ? 0 : (i % 3 - 1) * 0.16, 0);
            Vec3 velocity = offset.scale(-0.085);
            level.addParticle(flame, point.x, point.y, point.z,
                              velocity.x, velocity.y, velocity.z);
        }
    }
}
