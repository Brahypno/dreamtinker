package org.brahypno.dreamtinker.library.client.sigil;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class CrossingVfx {
    private static final int[] ICE_FACETS = {0x819ED9, 0xD8F7FC, 0x7466B8, 0x405287};
    private CrossingVfx() {}

    static void drawGather(VertexConsumer out, Matrix4f matrix, Vec3 hand, Vec3 forward, float age) {
        double progress = Mth.clamp(age / 15, 0, 1);
        double radius = 0.14 + 1.30 * (1 - progress * progress);
        int alpha = (int) (238 * (1 - Mth.clamp((age - 14) / 6, 0, 1)));
        if (alpha == 0)
            return;
        Vec3 right = new Vec3(-forward.z, 0, forward.x);
        double open = (0.19 + 0.28 * Math.sin(progress * Math.PI)) * (1 - progress * 0.75);
        Vec3 top = hand.add(0, open, 0);
        Vec3 bottom = hand.add(0, -open, 0);
        for (int side = -1; side <= 1; side += 2){
            Vec3 offset = right.scale(open * 0.53 * side);
            Vec3 edge = hand.add(offset).add(forward.scale(0.055));
            Vec3 rim = hand.add(offset.scale(1.20)).add(forward.scale(0.065));
            quad(out, matrix, top, edge, bottom, hand, 0x1A1035, alpha);
            quad(out, matrix, top, rim, bottom, edge, 0xB1DFFF, alpha);
        }
        for (int shard = 0; shard < 9; shard++){
            double angle = shard * Math.PI * 2 / 9 - progress * 1.4;
            Vec3 outward = right.scale(Math.cos(angle)).add(forward.scale(Math.sin(angle) * 0.65));
            double height = Math.sin(angle) * radius * 0.54;
            Vec3 near = hand.add(outward.scale(radius * 0.72)).add(0, height * 0.72, 0);
            Vec3 far = hand.add(outward.scale(radius)).add(0, height, 0);
            Vec3 mid = near.lerp(far, 0.62);
            double width = 0.045 + (shard % 3) * 0.022;
            quad(out, matrix, near, mid.add(0, width, 0), far, mid.add(0, -width, 0), 0x6354C4, alpha);
            quad(out, matrix, near, mid.add(0, width * 0.36, 0), far, mid, 0xD3F4FF, alpha);
        }
    }

    static void spawnBurstSnow(ClientLevel level, Vec3 center) {
        for (int i = 0; i < 12; i++){
            double angle = i * Math.PI / 6;
            double speed = 0.07 + i % 3 * 0.036;
            level.addParticle(ParticleTypes.SNOWFLAKE, center.x, center.y, center.z,
                              Math.cos(angle) * speed, (i % 4 - 1.5) * 0.047, Math.sin(angle) * speed);
        }
    }

    static void drawBurst(VertexConsumer out, Matrix4f matrix, Vec3 center, Vec3 forward, float age) {
        Vec3 right = new Vec3(-forward.z, 0, forward.x);
        double flash = 1 - Mth.clamp(age / 5.5, 0, 1);
        if (flash > 0){
            double scale = 0.23 + 0.72 * Math.sin(Mth.clamp(age / 5.5, 0, 1) * Math.PI);
            Vec3 vertical = new Vec3(0, 1, 0);
            crystal(out, matrix, center, vertical, right, forward, scale * 1.20, scale * 0.47, (int) (248 * flash));
            crystal(out, matrix, center, forward, right, vertical, scale, scale * 0.22, (int) (205 * flash));
        }
        double elapsed = age - 1;
        if (elapsed < 0 || elapsed >= 18)
            return;
        double travel = elapsed / 18;
        double scatter = 1 - (1 - travel) * (1 - travel);
        int alpha = (int) (248 * (1 - Mth.clamp((elapsed - 7) / 11, 0, 1)));
        for (int cluster = 0; cluster < 5; cluster++){
            for (int shard = 0; shard < 3; shard++){
                double angle = cluster * Math.PI * 2 / 5 + (shard - 1) * 0.19;
                double y = (cluster % 3 - 1) * 0.46 + (shard - 1) * 0.21;
                Vec3 axis = right.scale(Math.cos(angle)).add(forward.scale(Math.sin(angle))).add(0, y, 0).normalize();
                Vec3 side = axis.cross(new Vec3(0, 1, 0)).normalize();
                Vec3 facet = axis.cross(side);
                double reach = (shard == 1 ? 1.53 : 0.91) + (cluster * 3 % 4) * 0.14;
                Vec3 point = center.add(axis.scale(0.26 + reach * scatter)).add(0, -0.29 * travel * travel, 0);
                double size = (shard == 1 ? 0.48 : 0.24) * (1 - travel * 0.42);
                crystal(out, matrix, point, axis, side, facet, size, size * 0.32, alpha);
            }
        }
    }

    private static void crystal(VertexConsumer out, Matrix4f matrix, Vec3 center, Vec3 axis, Vec3 across, Vec3 depth,
                                double length, double width, int alpha) {
        crystal(out, matrix, center, axis, across, depth, length, width, alpha, ICE_FACETS);
    }

    static void crystal(VertexConsumer out, Matrix4f matrix, Vec3 center, Vec3 axis, Vec3 across, Vec3 depth,
                        double length, double width, int alpha, int[] facets) {
        Vec3 tip = center.add(axis.scale(length));
        Vec3 heel = center.subtract(axis.scale(length * 0.48));
        Vec3 left = center.add(across.scale(width));
        Vec3 right = center.subtract(across.scale(width));
        Vec3 ridge = center.add(depth.scale(width * 0.71));
        Vec3 back = center.subtract(depth.scale(width * 0.71));
        quad(out, matrix, heel, left, tip, ridge, facets[0], alpha);
        quad(out, matrix, heel, ridge, tip, right, facets[1], alpha);
        quad(out, matrix, heel, right, tip, back, facets[2], alpha);
        quad(out, matrix, heel, back, tip, left, facets[3], alpha);
    }

    private static void quad(VertexConsumer out, Matrix4f matrix, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, int alpha) {
        vertex(out, matrix, a, rgb, alpha);
        vertex(out, matrix, b, rgb, alpha);
        vertex(out, matrix, c, rgb, alpha);
        vertex(out, matrix, d, rgb, alpha);
    }

    private static void vertex(VertexConsumer out, Matrix4f matrix, Vec3 point, int rgb, int alpha) {
        out.vertex(matrix, (float) point.x, (float) point.y, (float) point.z)
                .color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, alpha).endVertex();
    }
}
