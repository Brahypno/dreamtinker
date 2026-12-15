package org.brahypno.dreamtinker.library.client.sigil;

import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

final class VoidEchoVfx {
    private static final ParticleOptions GHOST = particle("ghost", ParticleTypes.SCULK_SOUL);
    private static final ParticleOptions SHINE = particle("ghost_shine", ParticleTypes.SOUL);

    private VoidEchoVfx() {}

    private static ParticleOptions particle(String name, ParticleOptions fallback) {
        var type = BuiltInRegistries.PARTICLE_TYPE.get(new ResourceLocation("aquamirae", name));
        return type instanceof ParticleOptions options ? options : fallback;
    }

    static void emit(Minecraft mc, Vec3 center, int age) {
        var camera = mc.gameRenderer.getMainCamera();
        Vec3 toward = camera.getPosition().subtract(center);
        if (toward.lengthSqr() > 40 * 40 || toward.lengthSqr() < 0.1)
            return;
        Vec3 front = toward.normalize();
        Vec3 right = new Vec3(camera.getLeftVector()).reverse();
        Vec3 up = new Vec3(camera.getUpVector());
        var random = mc.level.random;
        int count = switch (mc.options.particles().get()){
            case ALL -> 7;
            case DECREASED -> 4;
            case MINIMAL -> 1;
        };
        // Sweep across the near side of the impact, letting Cornelia's wisps drift up behind the leading glints.
        for (int i = 0; i < count; i++){
            double t = (age + (i + random.nextDouble()) / count) / 5;
            double angle = (t - 0.5) * 2.8;
            double arc = Math.cos(angle);
            double x = Math.sin(angle) * 0.88;
            Vec3 point = center.add(right.scale(x)).add(up.scale(-x * 0.72 + 0.24 * arc - 0.12))
                               .add(front.scale(0.18 + 0.39 * arc)).offsetRandom(random, 0.08F);
            boolean shine = i == 0 || (count == 7 && i == 4);
            var p = mc.particleEngine.createParticle(shine ? SHINE : GHOST, point.x, point.y, point.z,
                                                     right.x * x * 0.25, -0.38 + random.nextDouble() * 0.45, right.z * x * 0.25);
            if (p != null){
                p.setLifetime((shine ? 10 : 6) + random.nextInt(5));
                p.scale((float) ((shine ? 1.3 : 0.62) * (0.6 + arc)));
            }
        }
    }
}
