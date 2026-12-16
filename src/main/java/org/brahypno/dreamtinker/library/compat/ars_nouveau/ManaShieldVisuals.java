package org.brahypno.dreamtinker.library.compat.ars_nouveau;

import com.hollingsworth.arsnouveau.client.particle.ColorParticleTypeData;
import com.hollingsworth.arsnouveau.client.particle.ParticleColor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.brahypno.dreamtinker.network.S2CEntityLink;

public final class ManaShieldVisuals {
    private ManaShieldVisuals() {}

    public static void play(ClientLevel level, S2CEntityLink message) {
        if (message.sources().isEmpty())
            return;
        Vec3 center = message.recipient().position();
        Vec3 toward = message.sources().get(0).position().subtract(center).multiply(1, 0, 1).normalize();
        if (toward.lengthSqr() < 0.001){
            var wearer = level.getEntity(message.recipient().entityId());
            toward = Vec3.directionFromRotation(0, wearer == null ? 0 : wearer.getYRot());
        }
        Vec3 side = new Vec3(-toward.z, 0, toward.x);
        int tier = Mth.clamp(message.extraData(), 1, 3);
        var veil = new ColorParticleTypeData(new ParticleColor(143, 83, 255), false, 0.25f, 0.95f, 14 + tier * 2);
        var rim = new ColorParticleTypeData(new ParticleColor(98, 220, 255), false, 0.16f, 0.9f, 11 + tier * 2);
        var spark = new ColorParticleTypeData(new ParticleColor(255, 209, 99), false, 0.11f, 1, 17);
        int steps = 16 + tier * 4;
        double width = 0.37 + tier * 0.065;
        for (int i = -steps; i < steps; i++){
            double angle = Math.PI * i / steps;
            double y = Math.cos(angle);
            double x = Math.sin(angle) * (1 + 0.32 * y);
            Vec3 offset = side.scale(x * width).add(0, y * (width + 0.11), 0);
            Vec3 edge = center.add(toward.scale(0.85 - 0.27 * x * x)).add(offset);
            Vec3 drift = offset.scale(0.012);
            level.addParticle(veil, edge.x, edge.y, edge.z, drift.x, drift.y, drift.z);
            Vec3 inner = edge.subtract(offset.scale(0.16));
            level.addParticle(rim, inner.x, inner.y, inner.z, 0, 0.003, 0);
            if (i % 4 == 0)
                level.addParticle(spark, edge.x, edge.y, edge.z, 0, 0.015 + level.random.nextDouble() * 0.017, 0);
        }
    }
}
