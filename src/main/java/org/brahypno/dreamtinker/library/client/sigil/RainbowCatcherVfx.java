package org.brahypno.dreamtinker.library.client.sigil;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class RainbowCatcherVfx {
    private static final int[] PEARL = {0xE6A6BC, 0xF0CD9A, 0xE1D7A3, 0x99DFC3, 0xADCCE2, 0xD4B5E2};
    private static final int PANELS = 14;
    private static final double STEP = Math.PI * 2 / PANELS;

    private RainbowCatcherVfx() {}

    static void render(VertexConsumer out, Matrix4f matrix, Vec3 anchor, Entity wearer, float partialTick, float age,
                       double load, boolean breaking) {
        double height = wearer == null ? 1.8 : wearer.getBbHeight();
        double width = wearer == null ? 0.6 : wearer.getBbWidth();
        Vec3 center = anchor.add(0, -height * 0.18, 0);
        double progress = Mth.clamp(age / (breaking ? 22 : 19), 0, 1);
        double yaw = wearer == null ? 0 : Math.toRadians(Mth.rotLerp(partialTick, wearer.yRotO, wearer.getYRot()));
        double radius = width * 0.68 + 0.23 + load * 0.22;
        double halfHeight = height * 0.52;
        double spread = breaking ? progress : 0;
        double arrival = breaking ? 1 : Mth.clamp((age + 1) / 4, 0, 1);
        int strength = (int) ((166 + 86 * load) * (1 - progress * progress) * arrival);
        double front = 0.65 - 1.5 * progress;
        for (int panel = 0; panel < PANELS; panel++){
            double a = yaw + panel * STEP;
            for (int band = 0; band < 5; band++){
                double wave = Math.sin(panel * 0.93 + band * 1.4 - age * 0.14);
                double t = band / 5.0;
                double bottom = -0.91 + t * 1.82;
                double top = bottom + 1.82 / 5;
                double coverage = breaking ? 1 : Mth.clamp(1.1 - Math.abs((bottom + top) * 0.5 - front)
                                                         / (0.35 + 0.43 * load), 0, 1);
                int alpha = (int) (strength * coverage * (0.80 + wave * 0.16));
                if (alpha < 5)
                    continue;

                double gap = spread * (0.05 + 0.07 * (1 + wave));
                double angle = a + gap;
                double end = a + STEP - gap;
                double growth = 1 + spread * (0.49 + 0.20 * wave);
                double roll = spread * ((panel + band) % 2 == 0 ? -0.70 : 0.64);
                Vec3 tile = center.add(Math.cos(a) * radius * spread * 0.45, -spread * spread * (0.42 + 0.32 * t),
                                       Math.sin(a) * radius * spread * 0.45);
                Vec3 p = filmPoint(tile, angle - roll, bottom + spread * 0.13, radius * growth, halfHeight);
                Vec3 q = filmPoint(tile, end - roll, bottom + spread * 0.13, radius * growth, halfHeight);
                Vec3 r = filmPoint(tile, end + roll, top - spread * 0.13, radius * growth, halfHeight);
                Vec3 s = filmPoint(tile, angle + roll, top - spread * 0.13, radius * growth, halfHeight);
                int color = PEARL[Math.floorMod(panel / 2 + band, PEARL.length)];
                if (breaking && (panel + band) % 3 == 0){
                    quad(out, matrix, p, q, r, r, color, alpha * 3 / 4);
                    quad(out, matrix, p, p.lerp(q, 0.17), r.lerp(q, 0.10), r, 0xE5D8C5, alpha);
                } else {
                    quad(out, matrix, p, q, r, s, color, alpha / (breaking ? 3 : 4));
                    quad(out, matrix, r, s, s.lerp(p, 0.26), r.lerp(q, 0.26), color, alpha);
                }
            }
        }
    }

    private static Vec3 filmPoint(Vec3 center, double angle, double h, double radius, double halfHeight) {
        double profile = Math.sqrt(Math.max(0.12, 1 - h * h));
        double ripple = 1 + 0.045 * Math.sin(angle * 3 + h * 3);
        return center.add(Math.cos(angle) * radius * profile * ripple, h * halfHeight,
                          Math.sin(angle) * radius * profile * ripple);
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
