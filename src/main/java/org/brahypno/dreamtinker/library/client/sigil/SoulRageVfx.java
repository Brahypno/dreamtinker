package org.brahypno.dreamtinker.library.client.sigil;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Matrix4f;

final class SoulRageVfx {
    private static final ResourceLocation GHOSTLY_SOUL = new ResourceLocation("legendary_monsters", "ghostly_soul");

    private SoulRageVfx() {}

    static void spawnWisps(ClientLevel level, Vec3 anchor) {
        ParticleOptions soul = ForgeRegistries.PARTICLE_TYPES.getValue(GHOSTLY_SOUL) instanceof ParticleOptions particle
                               ? particle : ParticleTypes.SOUL_FIRE_FLAME;
        for (int i = 0; i < 7; i++){
            double angle = i * (Math.PI * 2 / 7);
            double x = Math.cos(angle);
            double z = Math.sin(angle);
            level.addParticle(soul, anchor.x + x * 0.49, anchor.y - 0.52 + (i % 4) * 0.18,
                              anchor.z + z * 0.49, x * 0.028, 0.075 + (i % 3) * 0.022, z * 0.028);
        }
    }

    static void render(VertexConsumer out, Matrix4f matrix, Vec3 anchor, LivingEntity wearer, float age) {
        Vec3 feet = anchor.add(0, -wearer.getBbHeight() * 0.65, 0);
        double radius = wearer.getBbWidth() * 0.60 + 0.27;
        for (int flame = 0; flame < 9; flame++){
            double rise = Mth.clamp((age - (flame * 3 % 5) * 0.45 + 0.5) / 7, 0, 1);
            double fade = 1 - Mth.clamp((age - 6 - flame % 3) / 11, 0, 1);
            if (rise == 0 || fade == 0)
                continue;
            double angle = flame * (Math.PI * 2 / 9) + 0.15;
            Vec3 outward = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            Vec3 side = new Vec3(-outward.z, 0, outward.x);
            double y = wearer.getBbHeight() * (0.10 + flame % 3 * 0.17 + rise * 0.48);
            double length = wearer.getBbHeight() * (0.19 + flame % 4 * 0.07) * rise;
            double bend = Math.sin(flame * 1.7 + age * 0.38);
            double width = (0.08 + flame % 3 * 0.035) * Math.min(1, rise * 2);
            int alpha = (int) (240 * fade * Math.min(1, rise * 2));
            Vec3 root = feet.add(outward.scale(radius * 0.77)).add(0, y - length * 0.37, 0);
            Vec3 belly = feet.add(outward.scale(radius)).add(0, y, 0);
            Vec3 shoulder = belly.add(outward.scale(0.095 + rise * 0.07)).add(side.scale(width * bend)).add(0, length * 0.46, 0);
            Vec3 tip = shoulder.add(outward.scale(-0.06 + bend * 0.05)).add(side.scale(-bend * width * 0.80)).add(0, length * 0.54, 0);

            Vec3 heelLeft = belly.subtract(side.scale(width));
            Vec3 heelRight = belly.add(side.scale(width * 0.82));
            Vec3 upperLeft = shoulder.subtract(side.scale(width * 0.42));
            Vec3 upperRight = shoulder.add(side.scale(width * 0.31));
            quad(out, matrix, root, heelLeft, upperLeft, belly, 0x17636A, alpha);
            quad(out, matrix, root, belly, upperRight, heelRight, 0x22434B, alpha);
            quad(out, matrix, belly, upperLeft, tip, shoulder, 0x34999E, alpha);
            quad(out, matrix, belly, shoulder, tip, upperRight, 0x13535F, alpha);
            quad(out, matrix, root.lerp(belly, 0.26), belly.add(outward.scale(0.035)).add(side.scale(width * 0.37)),
                 shoulder.add(outward.scale(0.018)), belly.add(outward.scale(0.033)), 0x9AD5C6, alpha * 4 / 5);
        }
    }

    private static void quad(VertexConsumer out, Matrix4f matrix, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color, int alpha) {
        vertex(out, matrix, a, color, alpha);
        vertex(out, matrix, b, color, alpha);
        vertex(out, matrix, c, color, alpha);
        vertex(out, matrix, d, color, alpha);
    }

    private static void vertex(VertexConsumer out, Matrix4f matrix, Vec3 point, int color, int alpha) {
        out.vertex(matrix, (float) point.x, (float) point.y, (float) point.z)
           .color(color >> 16 & 255, color >> 8 & 255, color & 255, alpha).endVertex();
    }
}
