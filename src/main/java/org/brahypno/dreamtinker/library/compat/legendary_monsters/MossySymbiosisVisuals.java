package org.brahypno.dreamtinker.library.compat.legendary_monsters;

import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.miauczel.legendary_monsters.Particle.custom.Circle;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import org.brahypno.dreamtinker.tools.modifiers.traits.Compat.legendary_monsters.LegendaryMonstersCompatModifiers.MossySymbiosis;

public final class MossySymbiosisVisuals {
    private MossySymbiosisVisuals() {}

    public static void play(ClientLevel level, S2CEntityLink.Endpoint holder) {
        var center = holder.position();
        // Use the Mossy Hammer's expanding ring at the modifier's actual radius.
        float radius = MossySymbiosis.RADIUS;
        var ring = new Circle.RingData(0, Mth.HALF_PI, 30, 0.25F, 0.85F, 0.25F, 1F, radius * 10F, false, Circle.EnumRingBehavior.GROW);
        level.addParticle(ring, center.x, center.y + 0.08, center.z, 0, 0, 0);

        var minecraft = Minecraft.getInstance();
        var random = level.random;
        int count = switch (minecraft.options.particles().get()){
            case ALL -> 44;
            case DECREASED -> 22;
            case MINIMAL -> 8;
        };
        double phase = random.nextDouble() * Mth.TWO_PI;
        for (int i = 0; i < count; i++){
            double angle = phase + i * 2.399963;
            double distance = 0.65 + (radius - 0.9) * Math.sqrt(random.nextDouble());
            double x = Math.cos(angle);
            double z = Math.sin(angle);
            var point = center.add(x * distance, 0.12 + random.nextDouble() * 0.45, z * distance);
            double speed = (radius - distance) * 0.085;
            var fog = minecraft.particleEngine.createParticle(ParticleTypes.CLOUD, point.x, point.y, point.z,
                                                               x * speed, 0.02 + random.nextDouble() * 0.04, z * speed);
            if (fog != null){
                float tint = random.nextFloat();
                fog.setColor(0.21F + 0.29F * tint, 0.54F + 0.24F * tint, 0.13F + 0.07F * tint);
                fog.scale(1.4F);
                fog.setLifetime(13 + random.nextInt(10));
            }
            level.addParticle(ParticleTypes.ENTITY_EFFECT, point.x, point.y + random.nextDouble() * 0.7, point.z, 0.48, 0.78, 0.12);
        }
    }
}
