package org.brahypno.dreamtinker.library.client.sigil;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class ObolVfx {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final double[] RIM_START = {0.18, 1.95, 2.91, 4.13, 5.57};
    private static final double[] RIM_SPAN = {1.60, 0.84, 1.06, 1.18, 0.63};
    private static final int[] FROST_FACETS = {0x68766D, 0xBCC6AD, 0x535C53, 0x323B35};

    private ObolVfx() {}

    static void render(VertexConsumer out, Matrix4f matrix, Vec3 center, Vec3 facing, float age) {
        facing = facing.yRot((float) (-0.12 + 0.042 * Math.min(age, 7)));
        Vec3 across = UP.cross(facing);
        double open = Mth.clamp((age + 1) / 4, 0, 1);
        double breakUp = Mth.clamp((age - 5) / 15, 0, 1);
        double size = 0.45 + 0.55 * open;
        int alpha = (int) (247 * (1 - breakUp * breakUp));
        for (int piece = 0; piece < RIM_START.length; piece++){
            double start = RIM_START[piece];
            double span = RIM_SPAN[piece];
            Vec3 drift = across.scale(Math.cos(start + span * 0.5) * breakUp * (0.26 + piece * 0.03))
                               .add(facing.scale((piece % 2 == 0 ? 1 : -1) * breakUp * (0.48 + 0.10 * piece)))
                               .add(0, Math.sin(start + span * 0.5) * breakUp * 0.37 - breakUp * breakUp * 0.33, 0);
            Vec3 hinge = radial(across, start + span * 0.5, size - 0.08);
            Vec3 normal = facing.yRot((float) (breakUp * (piece % 2 == 0 ? 1.2 : -0.95)));
            Vec3 side = UP.cross(normal);
            Vec3 ring = center.add(drift).add(hinge).subtract(radial(side, start + span * 0.5, size - 0.08));
            drawRimPiece(out, matrix, ring, side, normal, start, span, size, open, piece, alpha);
            if (age >= 4){
                Vec3 direction = across.scale(Math.cos(start)).add(facing.scale((piece % 2 == 0 ? 0.58 : -0.48)))
                                       .add(0, Math.sin(start) * 0.84, 0).normalize();
                Vec3 cross = direction.cross(facing).normalize();
                Vec3 chip = center.add(direction.scale(0.48 + breakUp * (0.77 + piece * 0.08))).add(drift.scale(0.62));
                CrossingVfx.crystal(out, matrix, chip, direction, cross, direction.cross(cross),
                                    (0.16 + piece % 3 * 0.067) * (1 - breakUp * 0.53), 0.068 * (1 - breakUp * 0.65), alpha,
                                    FROST_FACETS);
            }
        }
        int slitAlpha = (int) (235 * (1 - Mth.clamp((age - 4) / 5, 0, 1)));
        if (slitAlpha > 0){
            Vec3 tip = center.add(across.scale(0.17)).add(0, 0.83 * size, 0);
            Vec3 root = center.add(across.scale(-0.17)).add(0, -0.83 * size, 0);
            Vec3 wide = across.scale(0.30 * open);
            Vec3 front = center.add(facing.scale(0.28 * open));
            Vec3 back = center.subtract(facing.scale(0.18 * open));
            quad(out, matrix, tip, center.add(wide), root, front, 0x292B24, slitAlpha);
            quad(out, matrix, tip, front, root, center.subtract(wide), 0x45483A, slitAlpha);
            quad(out, matrix, tip, center.subtract(wide), root, back, 0x171A16, slitAlpha);
            quad(out, matrix, tip, back, root, center.add(wide), 0x272622, slitAlpha);
            Vec3 cut = tip.lerp(front, 0.66).add(facing.scale(0.009));
            Vec3 end = root.lerp(front, 0.39).add(facing.scale(0.009));
            quad(out, matrix, cut, front.add(across.scale(0.043)), end, front, 0xAFA789, slitAlpha);
        }
    }

    private static void drawRimPiece(VertexConsumer out, Matrix4f matrix, Vec3 center, Vec3 across, Vec3 normal,
                                     double start, double span, double radius, double open, int piece, int alpha) {
        RimSlice a = slice(center, across, normal, start, radius, 0, open, piece, 0);
        quad(out, matrix, a.outer, a.bevel, a.inner, a.back, 0x777461, alpha);
        for (int step = 1; step <= 6; step++){
            double t = step / 6.0;
            RimSlice b = slice(center, across, normal, start + span * t, radius, t, open, piece, step);
            int bevel = (step + piece * 2) % 4 == 0 ? 0xAA9E7C : 0x7F7D6C;
            quad(out, matrix, a.outer, b.outer, b.bevel, a.bevel, bevel, alpha);
            quad(out, matrix, a.bevel, b.bevel, b.inner, a.inner, 0x625C4A, alpha);
            quad(out, matrix, a.inner, b.inner, b.back, a.back, 0x343B34, alpha);
            quad(out, matrix, a.back, b.back, b.outer, a.outer, 0x53584C, alpha);
            if (step % 3 != 0){
                Vec3 lip = normal.scale(0.014);
                Vec3 left = a.bevel.lerp(b.bevel, 0.36).add(lip);
                Vec3 right = a.bevel.lerp(b.bevel, 0.60).add(lip);
                Vec3 foot = a.inner.lerp(b.inner, 0.48).add(lip);
                quad(out, matrix, left, right, foot.lerp(right, 0.30), foot, 0x2E3228, alpha);
            }
            a = b;
        }
        quad(out, matrix, a.back, a.inner, a.bevel, a.outer, 0x8D8B75, alpha);
    }

    private static RimSlice slice(Vec3 center, Vec3 across, Vec3 normal, double angle, double radius, double t, double open,
                                  int piece, int step) {
        double chip = ((piece * 3 + step * 2) % 5) * 0.012;
        radius -= chip;
        double width = 0.106 + 0.073 * Math.sin(t * Math.PI) - chip * 0.38;
        double twist = (t - 0.5) * 0.18 * open;
        Vec3 outer = center.add(radial(across, angle, radius)).add(normal.scale(twist + 0.036));
        Vec3 bevel = center.add(radial(across, angle, radius - width * 0.31)).add(normal.scale(twist + 0.18 * open));
        Vec3 inner = center.add(radial(across, angle, radius - width)).add(normal.scale(twist + 0.072 * open));
        Vec3 back = center.add(radial(across, angle, radius - width * 0.43)).add(normal.scale(twist - 0.16 * open));
        return new RimSlice(outer, bevel, inner, back);
    }

    private static Vec3 radial(Vec3 across, double angle, double radius) {
        double x = Math.cos(angle) * radius;
        return across.scale(0.66 * x).add(0, Math.sin(angle) * radius * 0.78 + x * 0.13, 0);
    }

    private record RimSlice(Vec3 outer, Vec3 bevel, Vec3 inner, Vec3 back) {}

    private static void quad(VertexConsumer out, Matrix4f matrix, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color, int alpha) {
        for (Vec3 point : new Vec3[]{a, b, c, d}){
            out.vertex(matrix, (float) point.x, (float) point.y, (float) point.z)
               .color(color >> 16 & 255, color >> 8 & 255, color & 255, alpha).endVertex();
        }
    }
}
