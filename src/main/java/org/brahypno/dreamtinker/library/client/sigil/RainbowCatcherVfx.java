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

    static void splitLight(VertexConsumer out, Matrix4f matrix, Vec3 impact, Vec3 attacker, Entity target,
                           float age, boolean reduced, boolean first) {
        // Observers see the same swing plane, fixed to the attack at impact.
        Vec3 facing = first ? impact.normalize().reverse() : attacker.normalize();
        if (facing.lengthSqr() == 0)
            facing = new Vec3(0, 0, 1);
        Vec3 right = new Vec3(-facing.z, 0, facing.x).normalize();
        if (right.lengthSqr() == 0)
            right = new Vec3(1, 0, 0);
        Vec3 up = right.cross(facing);
        double width = target == null ? 0.6 : target.getBbWidth();
        double reach = Mth.clamp(width * 0.55 + 0.64, 0.8, 1.6);
        double distance = first ? impact.length() : attacker.length();
        double offset = first ? width * 0.62 + 0.08 : width * 0.5 + 0.04;
        Vec3 center = impact.add(facing.scale(Math.min(distance * 0.45, offset)));
        double turn = first && attacker.dot(right) > 0 ? -1 : 1;
        Vec3 along = right.scale(0.83 * turn).add(up.scale(0.56));
        Vec3 across = up.scale(0.83).subtract(right.scale(0.56 * turn));
        double t = age / 13.0;
        double head = Math.min(1, 0.08 + 3.1 * t);
        double tail = 2 * t * t - 1;
        int segments = reduced ? 10 : 22;
        int alpha = (int) (255 * (1 - t * t));
        // A single tapered arc. The hue shifts across its thickness as the highlight passes.
        Vec3 previous = null;
        Vec3 lastEdge = Vec3.ZERO;
        float lastHue = 0;
        for (int i = 0; i <= segments; i++){
            double u = (double) i / segments;
            double x = Mth.lerp(u, tail, head);
            double curve = 0.23 - 0.34 * x * x + 0.18 * (t - 0.5);
            Vec3 point = center.add(along.scale(x * reach)).add(across.scale(curve * reach));
            double taper = 4 * u * (1 - u);
            if (!first)
                point = point.add(facing.scale(reach * (0.08 * x * x + 0.16 * x)));
            Vec3 edge = across.scale(reach * taper * (0.24 - 0.16 * t));
            float hue = (float) (0.77 - x * 0.44 - 0.36 * t + 0.06 * Math.sin(x * 5 + t * 7));
            if (previous != null){
                lightStrip(out, matrix, previous, point, lastEdge, edge, lastHue, hue, alpha);
            }
            previous = point;
            lastEdge = edge;
            lastHue = hue;
        }
    }

    private static void lightStrip(VertexConsumer out, Matrix4f matrix, Vec3 a, Vec3 b, Vec3 da, Vec3 db,
                                   float ha, float hb, int alpha) {
        Vec3 backA = a.subtract(da);
        Vec3 backB = b.subtract(db);
        Vec3 midA = a.subtract(da.scale(0.32));
        Vec3 midB = b.subtract(db.scale(0.32));
        Vec3 lipA = a.add(da.scale(0.15));
        Vec3 lipB = b.add(db.scale(0.15));
        int ca = Mth.hsvToRgb(Mth.frac(ha), 0.77f, 1);
        int cb = Mth.hsvToRgb(Mth.frac(hb), 0.77f, 1);
        vertex(out, matrix, backA, Mth.hsvToRgb(Mth.frac(ha + 0.22f), 0.86f, 1), 0);
        vertex(out, matrix, backB, Mth.hsvToRgb(Mth.frac(hb + 0.22f), 0.86f, 1), 0);
        vertex(out, matrix, midB, cb, alpha);
        vertex(out, matrix, midA, ca, alpha);
        vertex(out, matrix, midA, ca, alpha);
        vertex(out, matrix, midB, cb, alpha);
        vertex(out, matrix, b, 0xFFFBEB, alpha);
        vertex(out, matrix, a, 0xFFFBEB, alpha);
        vertex(out, matrix, a, 0xFFFBEB, alpha);
        vertex(out, matrix, b, 0xFFFBEB, alpha);
        vertex(out, matrix, lipB, Mth.hsvToRgb(Mth.frac(hb - 0.14f), 0.52f, 1), alpha);
        vertex(out, matrix, lipA, Mth.hsvToRgb(Mth.frac(ha - 0.14f), 0.52f, 1), alpha);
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
