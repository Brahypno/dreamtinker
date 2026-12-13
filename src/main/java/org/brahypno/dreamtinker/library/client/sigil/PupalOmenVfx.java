package org.brahypno.dreamtinker.library.client.sigil;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import org.joml.Matrix4f;

final class PupalOmenVfx {
    private static final Palette SHELL = new Palette(0xAC8046, 0xE3BD76, 0x78512E);
    private static final Palette SHELL_RIM = new Palette(0xC99B54, 0xEBCB8B, 0x946233);
    private static final double FEATHER_PIXEL = 1 / 16.0;
    private static final Palette FEATHER_ROOT = new Palette(0x558784, 0x75A39A, 0x3E676A);
    private static final Palette FEATHER_BODY = new Palette(0x81AEA2, 0xA9CAB6, 0x638982);
    private static final Palette FEATHER_TIP = new Palette(0xB5CDB4, 0xCCDCC2, 0x84A296);

    private PupalOmenVfx() {}

    static void render(VertexConsumer out, Matrix4f matrix, Vec3 torso, LivingEntity wearer, float partialTick,
                       float age, S2CEntityLink.Style style, boolean firstPerson) {
        boolean molted = style == S2CEntityLink.Style.OMEN_SCALE_MOLT || style == S2CEntityLink.Style.OMEN_WING_MOLT;
        boolean scale = style == S2CEntityLink.Style.OMEN_SCALE || style == S2CEntityLink.Style.OMEN_SCALE_MOLT;
        float progress = molted ? age : Math.min(age * 1.4f, 1);
        double grow = Mth.clamp(progress / 0.27, 0, 1);
        double fade = 1 - Mth.clamp((progress - 0.53) / 0.47, 0, 1);
        int alpha = (int) ((molted ? 235 : 195) * fade);
        if (alpha == 0)
            return;
        float yaw = Mth.rotLerp(partialTick, wearer.yBodyRotO, wearer.yBodyRot);
        Vec3 forward = Vec3.directionFromRotation(0, yaw);
        Vec3 right = new Vec3(-forward.z, 0, forward.x);
        if (scale && firstPerson){
            drawInnerShell(out, matrix, forward, right, grow, molted, alpha);
            return;
        }
        if (scale)
            drawShell(out, matrix, torso, forward, right, wearer.getBbWidth(), grow, molted, alpha);
        else
            drawWings(out, matrix, torso, forward, right, wearer.getBbWidth(), grow, fade, molted, alpha);
    }

    private static void drawInnerShell(VertexConsumer out, Matrix4f matrix, Vec3 forward, Vec3 right,
                                       double grow, boolean molted, int alpha) {
        // A concave lining with staggered seams. The lip dips at the front of the collar.
        int count = 18;
        for (int row = 0; row < (molted ? 3 : 2); row++){
            double radius = 0.54 - row * 0.045;
            for (int i = 0; i < count; i++){
                double angle = (i + row * 0.5) * Math.PI * 2 / count;
                Vec3 normal = forward.scale(Math.cos(angle)).add(right.scale(Math.sin(angle)));
                Vec3 across = right.scale(Math.cos(angle)).subtract(forward.scale(Math.sin(angle)));
                double lip = -0.19 - 0.17 * Math.cos(angle) - row * 0.21 - 0.22 * (1 - grow);
                double half = radius * Math.tan(Math.PI / count);
                Vec3 rim = normal.scale(radius).add(0, lip, 0);
                Vec3 left = rim.subtract(across.scale(half));
                Vec3 end = rim.add(across.scale(half));
                Vec3 fold = normal.scale(-0.032).add(0, -0.05, 0);
                Vec3 low = normal.scale(-0.045).add(0, -0.28, 0);
                int shade = (i + row) % 2 == 0 ? 0x78502E : 0x70452A;
                quad(out, matrix, left.add(fold), end.add(fold), end.add(low), left.add(low), shade, alpha);
                quad(out, matrix, left, end, end.add(fold), left.add(fold), SHELL.face(), alpha);
                Vec3 bevel = normal.scale(0.018).add(0, 0.012, 0);
                quad(out, matrix, left, end, end.add(bevel), left.add(bevel), SHELL_RIM.top(), alpha);
                Vec3 seam = across.scale(0.012);
                quad(out, matrix, left.add(fold), left.add(fold).add(seam), left.add(low).add(seam), left.add(low), 0x492919, alpha);
            }
        }
    }

    private static void drawShell(VertexConsumer out, Matrix4f matrix, Vec3 torso, Vec3 forward, Vec3 right,
                                  float width, double grow, boolean molted, int alpha) {
        int facets = 8;
        for (int row = 0; row < (molted ? 3 : 2); row++){
            double rowGrowth = Mth.clamp(grow * 1.45 - row * 0.20, 0, 1);
            if (rowGrowth == 0)
                continue;
            double y = 0.16 - row * 0.25 + 0.14 * (1 - rowGrowth);
            double radius = width * 0.5 + (0.14 + rowGrowth * 0.06) * (1 - row * 0.15);
            double plateWidth = 0.29 * rowGrowth;
            for (int plate = 0; plate < facets; plate++){
                double angle = 2 * Math.PI * (plate + row * 0.5) / facets;
                Vec3 normal = forward.scale(Math.cos(angle)).add(right.scale(Math.sin(angle)));
                Vec3 across = forward.scale(-Math.sin(angle)).add(right.scale(Math.cos(angle)));
                Vec3 center = torso.add(normal.scale(radius)).add(0, y, 0);
                box(out, matrix, center, across, normal, -plateWidth * 0.40, plateWidth * 0.40,
                    0.042, 0.11, 0.055, SHELL_RIM, alpha);
                box(out, matrix, center, across, normal, -plateWidth * 0.5, plateWidth * 0.5,
                    -0.072, 0.042, 0.075, SHELL, alpha);
                box(out, matrix, center, across, normal, -plateWidth * 0.26, plateWidth * 0.26,
                    -0.136, -0.072, 0.075, SHELL, alpha);
            }
        }
    }

    private static void drawWings(VertexConsumer out, Matrix4f matrix, Vec3 torso, Vec3 forward, Vec3 right,
                                  float width, double grow, double fade, boolean molted, int alpha) {
        double spread = (0.28 + grow * 0.72) * (0.65 + 0.35 * fade);
        double size = molted ? 1.03 : 0.80;
        double sweep = 0.42 + (1 - spread) * 0.94;
        double cos = Math.cos(sweep);
        double sin = Math.sin(sweep);
        Vec3 back = torso.subtract(forward.scale(width * 0.5 + 0.04));
        for (int side = -1; side <= 1; side += 2){
            Vec3 outward = right.scale(side * cos).subtract(forward.scale(sin));
            Vec3 normal = forward.scale(-cos).subtract(right.scale(side * sin));
            Vec3 hinge = back.add(right.scale(side * 0.18));
            for (int feather = 4; feather >= 0; feather--){
                Vec3 root = hinge.add(outward.scale(feather * 0.038)).add(normal.scale((4 - feather) * 0.017))
                        .add(0, (0.31 - feather * 0.12) * size, 0);
                drawFeather(out, matrix, root, outward, normal, feather, size, spread, alpha);
            }
        }
    }

    private static void drawFeather(VertexConsumer out, Matrix4f matrix, Vec3 root, Vec3 outward, Vec3 normal,
                                    int feather, double size, double spread, int alpha) {
        int segments = 24 - feather * 3;
        double step = FEATHER_PIXEL * size * spread;
        for (int segment = 0; segment < segments; segment++){
            double along = (segment + 0.5) / segments;
            double curve = (0.63 - feather * 0.235) * along * (0.55 + along * 0.45);
            double halfWidth = (0.125 - feather * 0.005) * (1 - 0.82 * along * along * along);
            double bottom = Math.floor((curve - halfWidth) / FEATHER_PIXEL) * FEATHER_PIXEL * size;
            double top = Math.ceil((curve + halfWidth) / FEATHER_PIXEL) * FEATHER_PIXEL * size;
            Palette palette = along < 0.23 ? FEATHER_ROOT : along > 0.81 ? FEATHER_TIP : FEATHER_BODY;
            double depth = (1 - along * 0.42) * FEATHER_PIXEL * size;
            double start = segment * step;
            double end = start + step;
            box(out, matrix, root, outward, normal, start, end, bottom, top, depth, palette, alpha);
            if (along >= 0.23 && along < 0.81 && (feather + segment / 4) % 3 != 0){
                Vec3 ridge = root.add(normal.scale(depth + 0.002));
                double y = top - FEATHER_PIXEL * size * 0.8;
                Vec3 a = ridge.add(outward.scale(start)).add(0, y, 0);
                Vec3 b = ridge.add(outward.scale(end)).add(0, y, 0);
                quad(out, matrix, a, b, b.add(0, FEATHER_PIXEL * size * 0.67, 0),
                     a.add(0, FEATHER_PIXEL * size * 0.67, 0), 0xABC5AB, alpha * 3 / 4);
            }
        }
    }

    private static void box(VertexConsumer out, Matrix4f matrix, Vec3 anchor, Vec3 across, Vec3 normal,
                            double left, double right, double bottom, double top, double depth, Palette palette, int alpha) {
        Vec3 a = anchor.add(across.scale(left)).add(0, bottom, 0);
        Vec3 b = anchor.add(across.scale(right)).add(0, bottom, 0);
        Vec3 c = b.add(0, top - bottom, 0);
        Vec3 d = a.add(0, top - bottom, 0);
        Vec3 thick = normal.scale(depth);
        Vec3 e = a.add(thick);
        Vec3 f = b.add(thick);
        Vec3 g = c.add(thick);
        Vec3 h = d.add(thick);
        quad(out, matrix, e, f, g, h, palette.face(), alpha);
        quad(out, matrix, b, a, d, c, palette.face(), alpha);
        quad(out, matrix, h, g, c, d, palette.top(), alpha);
        quad(out, matrix, a, b, f, e, palette.edge(), alpha);
        quad(out, matrix, a, e, h, d, palette.edge(), alpha);
        quad(out, matrix, f, b, c, g, palette.edge(), alpha);
    }

    private static void quad(VertexConsumer out, Matrix4f matrix, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, int alpha) {
        vertex(out, matrix, a, rgb, alpha);
        vertex(out, matrix, b, rgb, alpha);
        vertex(out, matrix, c, rgb, alpha);
        vertex(out, matrix, d, rgb, alpha);
    }

    private static void vertex(VertexConsumer out, Matrix4f matrix, Vec3 p, int rgb, int alpha) {
        out.vertex(matrix, (float) p.x, (float) p.y, (float) p.z)
                .color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, alpha).endVertex();
    }

    private record Palette(int face, int top, int edge) {}
}
