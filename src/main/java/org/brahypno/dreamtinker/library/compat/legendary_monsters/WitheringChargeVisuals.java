package org.brahypno.dreamtinker.library.compat.legendary_monsters;

import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.miauczel.legendary_monsters.Particle.ModParticles;
import net.miauczel.legendary_monsters.Particle.custom.AirTrailParticle;
import org.brahypno.dreamtinker.network.S2CEntityLink;

public final class WitheringChargeVisuals {
    private WitheringChargeVisuals() {}

    public static void trail(Minecraft minecraft, Player player) {
        var previous = player.getPosition(0);
        var current = player.position();
        double speed = previous.distanceTo(current);
        if (speed < 0.12 || speed > 3 || minecraft.options.particles().get() == ParticleStatus.MINIMAL)
            return;
        int samples = Mth.ceil(speed * 3);
        var random = player.getRandom();
        for (int i = 0; i < samples; i++){
            var point = previous.lerp(current, (double) i / samples);
            var smoke = minecraft.particleEngine.createParticle(ModParticles.LM_COSY_SMOKE.get(),
                    point.x, point.y + 0.18 + random.nextDouble() * 0.62, point.z,
                    random.nextGaussian() * 0.055, 0.04, random.nextGaussian() * 0.055);
            if (smoke != null){
                smoke.setColor(0.14F, 0.11F, 0.18F);
                smoke.setLifetime(12 + random.nextInt(5));
                smoke.scale(0.65F);
            }
        }
    }

    public static void play(ClientLevel level, S2CEntityLink message) {
        var minecraft = Minecraft.getInstance();
        boolean full = minecraft.options.particles().get() == ParticleStatus.ALL;
        var player = level.getEntity(message.recipient().entityId());
        if (player != null){
            // Anchor the trails to actual movement, including collisions and changes of elevation.
            for (int i = 0; i < (full ? 3 : 1); i++){
                float height = 0.36F + 0.34F * i;
                var data = new AirTrailParticle.OrbData(0.12F, 0.09F, 0.18F, 0.38F, height, player.getId());
                var trail = minecraft.particleEngine.createParticle(data, player.getX(), player.getY() + height, player.getZ(), 0, 0, 0);
                if (trail != null)
                    trail.setLifetime(16);
            }
        }

        // Damage and Wither resolve at release, before the player travels.
        for (var hit : message.sources()){
            var point = hit.position();
            int count = full ? 10 : 4;
            for (int i = 0; i < count; i++){
                double angle = Mth.TWO_PI * i / count;
                double x = Math.cos(angle);
                double z = Math.sin(angle);
                var particle = minecraft.particleEngine.createParticle(ModParticles.GHOSTLY_SOUL.get(),
                        point.x + 0.32 * x, point.y + level.random.nextDouble() * 0.5 - 0.25, point.z + 0.32 * z,
                        x * 0.12, 0.04 + level.random.nextDouble() * 0.1, z * 0.12);
                if (particle != null){
                    particle.setColor(0.36F, 0.22F, 0.50F);
                    particle.setLifetime(10 + i % 4);
                }
            }
        }
    }
}
