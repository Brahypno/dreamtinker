package org.brahypno.dreamtinker.library.client.sigil;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import org.joml.Matrix4f;
import org.joml.Vector3f;

final class SignetVfx {
    private static final DustParticleOptions RUIN_GOLD_DUST =
            new DustParticleOptions(new Vector3f(0.95F, 0.58F, 0.16F), 0.85F);
    private static final DustParticleOptions RUIN_RED_DUST =
            new DustParticleOptions(new Vector3f(0.72F, 0.16F, 0.05F), 0.75F);
    private static final String[] RUIN_CLOUD = {
            ".....rrr...r...",
            "...rrhgr.rrgr..",
            "..rghghgrghhgr.",
            ".rgggrhhgghhhgr",
            "rghgrrgggrghgrr",
            "rrggrhgggrrgrrr",
            ".rrgggghhgrrrr.",
            "...rrgghggrr...",
            ".....rgggr.....",
            "......hgr......",
            "......ghr......",
            ".....rgg.......",
            ".....rghr......",
            "..rr..gr..rr...",
            ".rrgrghgrgrrr.."
    };
    private static final AngleSpan[] FROST_ARCS = {
            new AngleSpan(-2.96, -1.53), new AngleSpan(-1.41, -0.79),
            new AngleSpan(-0.63, 0.34), new AngleSpan(0.73, 1.61), new AngleSpan(1.79, 2.82)
    };

    private static final String[] OATH_CREST = {
            "    111    ",
            " 111242111 ",
            "12233333221",
            "12333433321",
            "12324442321",
            "12333433321",
            " 123343321 ",
            " 123343321 ",
            "  1234321  ",
            "   12321   ",
            "    121    ",
            "     1     "
    };
    private static final int[] OATH_COLORS = {0, 0x414568, 0xE4F7FF, 0x8087A6, 0x891F3F};
    private static final int[] OATH_CRACK = {6, 6, 5, 5, 4, 5, 6, 5, 5, 6, 6, 5};

    private SignetVfx() {}

    static void drawOathMark(VertexConsumer out, Matrix4f matrix, Vec3 center, Entity offender, float age, boolean fracture) {
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vec3 left = new Vec3(camera.getLeftVector());
        Vec3 up = new Vec3(camera.getUpVector());
        double width = offender == null ? 0.6 : offender.getBbWidth();
        double height = offender == null ? 1.8 : offender.getBbHeight();
        double split = fracture ? Mth.clamp((age - 2) / 12, 0, 1) : 0;
        double reveal = fracture ? 1 : Mth.clamp(age / 4, 0, 1);
        double fade = fracture ? 1 - split * split : Mth.clamp((22 - age) / 6, 0, 1);
        Vec3 anchor = center.subtract(left.scale(width * 0.5 + 0.43)).add(up.scale(height * 0.23 + 0.08 * reveal));
        var plane = new SigilPlane(anchor, left, Vec3.ZERO, up, 0.047 * (0.75 + 0.25 * reveal));
        for (int row = 0; row < OATH_CREST.length; row++){
            String line = OATH_CREST[row];
            for (int col = 0; col < line.length(); col++){
                if (line.charAt(col) == ' ')
                    continue;
                int start = col;
                int side = col < OATH_CRACK[row] ? -1 : 1;
                while (col + 1 < line.length() && line.charAt(col + 1) == line.charAt(start)
                       && (!fracture || (col != OATH_CRACK[row] && col + 1 != OATH_CRACK[row])))
                    col++;
                double x = start - 5.5 + side * split * (2.5 + row * 0.16);
                double end = x + col - start + 1;
                double y = 6 - row - split * split * (6 + side * 2);
                int color = fracture && col == OATH_CRACK[row] ? 0xFFCB78 : OATH_COLORS[line.charAt(col) - '0'];
                quad(out, matrix, plane.at(x, y, 0), plane.at(end, y, 0),
                     plane.at(end, y - 1, 0), plane.at(x, y - 1, 0), color, (int) (245 * fade));
            }
        }
    }

    static void render(VertexConsumer out, Matrix4f matrix, Vec3 center, Vec3 facing, Entity target, float age,
                       S2CEntityLink.Style style) {
        if (facing.lengthSqr() < 1e-5)
            facing = new Vec3(0, 0, 1);
        Vec3 across = new Vec3(-facing.z, 0, facing.x);
        double radius = target == null ? 0.32 : target.getBbWidth() * 0.5;
        double scale = Mth.clamp(target == null ? 1 : target.getBbHeight() / 1.9, 0.65, 1.55);
        SigilPlane plane = new SigilPlane(center.add(facing.scale(radius + 0.17)), across, facing, new Vec3(0, 1, 0), scale);
        switch (style) {
            case SIGNET_FROST -> drawFrost(out, matrix, plane, age);
            case SIGNET_SOLAR -> drawEclipse(out, matrix, plane, age);
            case DOOM_TRACK -> {
                var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
                Vec3 left = new Vec3(camera.getLeftVector());
                Vec3 up = new Vec3(camera.getUpVector());
                // Keep the cloud outside the hitbox even when the attacker is directly overhead.
                double vertical = target == null ? radius : target.getBbHeight() * (facing.y > 0 ? 0.35 : 0.65);
                double offset = Mth.lerp(facing.y * facing.y, radius, vertical) + 0.17;
                var billboard = new SigilPlane(center.add(facing.scale(offset)), left, facing, up, Math.min(scale, 1.15));
                drawRuin(out, matrix, billboard, age);
            }
            default -> {}
        }
    }

    static void spawnRuinDust(ClientLevel level, Vec3 center, Entity target) {
        double width = target == null ? 0.6 : target.getBbWidth();
        double height = target == null ? 1.8 : target.getBbHeight();
        var random = level.random;
        for (int i = 0; i < 20; i++){
            double x = random.nextGaussian() * width * 0.28;
            double y = random.nextGaussian() * height * 0.18;
            double z = random.nextGaussian() * width * 0.28;
            var particle = i < 6 ? RUIN_GOLD_DUST : i < 13 ? RUIN_RED_DUST : ParticleTypes.SMOKE;
            level.addParticle(particle, center.x + x, center.y + y, center.z + z, x * 0.08, 0.036, z * 0.08);
        }
    }

    private static void drawRuin(VertexConsumer out, Matrix4f matrix, SigilPlane plane, float age) {
        float bloom = Mth.clamp((age - 1) / 6, 0, 1);
        float dissipate = Mth.clamp((age - 8) / 8, 0, 1);
        float heat = 1 - Mth.clamp((age - 4) / 11, 0, 1);
        int shadow = Mth.color(0.27F + heat * 0.31F, 0.07F + heat * 0.08F, 0.06F + heat * 0.02F);
        int fire = Mth.color(0.48F + heat * 0.44F, 0.12F + heat * 0.26F, 0.075F + heat * 0.045F);
        int gold = Mth.color(0.73F + heat * 0.27F, 0.23F + heat * 0.49F, 0.09F + heat * 0.18F);
        double capHeight = 0.034 + 0.029 * bloom;
        double columnHeight = 0.014 + 0.080 * bloom;
        double base = -0.10 + 0.13 * bloom + 0.12 * dissipate;
        for (int row = 0; row < RUIN_CLOUD.length; row++){
            String pattern = RUIN_CLOUD[row];
            boolean cap = row < 8;
            boolean skirt = row >= 13;
            double pixelWidth = cap ? 0.024 + 0.054 * bloom + 0.019 * dissipate : skirt ? 0.032 + 0.055 * bloom : 0.044;
            double height = cap ? capHeight : columnHeight;
            double y = cap ? base + columnHeight * 7 + (8 - row) * capHeight : base + (15 - row) * columnHeight;
            float fade = cap ? 1 - dissipate : 1 - Math.min(1, dissipate * 1.32F);
            int opacity = (int) (238 * fade * (skirt ? 0.65 : 1));
            for (int col = 0; col < pattern.length(); col++){
                char cell = pattern.charAt(col);
                if (cell == '.')
                    continue;
                if (dissipate > 0.32F && (row * 17 + col) % 5 < dissipate * 3)
                    continue;
                int color = switch (cell) {
                    case 'h' -> gold;
                    case 'g' -> fire;
                    default -> shadow;
                };
                double x = (col - 7.5) * pixelWidth;
                quad(out, matrix, plane.at(x, y, 0), plane.at(x + pixelWidth, y, 0),
                     plane.at(x + pixelWidth, y - height, 0), plane.at(x, y - height, 0), color, opacity);
            }
        }
    }

    private static void drawFrost(VertexConsumer out, Matrix4f matrix, SigilPlane plane, float age) {
        float seal = Mth.clamp(age / 3, 0, 1);
        float release = Mth.clamp((age - 7) / 9, 0, 1);
        int alpha = (int) (255 * (1 - release * release));
        double size = 1.24 - 0.24 * seal;
        for (int i = 0; i < FROST_ARCS.length; i++){
            AngleSpan span = FROST_ARCS[i];
            double end = Mth.lerp(Math.min(1, 0.20 + seal * 1.15), span.start, span.end);
            for (int step = 0; step < 5; step++){
                double start = Mth.lerp(step / 5.0, span.start, end);
                double next = Mth.lerp((step + 1) / 5.0, span.start, end);
                double radius = size + release * (0.18 + 0.11 * i);
                Vec3 a = frostPoint(plane, start, radius, release, i);
                Vec3 b = frostPoint(plane, next, radius, release, i);
                stroke(out, matrix, plane, a, b, 0.055, 0x254867, alpha * 2 / 3);
                stroke(out, matrix, plane, a, b, 0.015, 0xCEEFF5, alpha);
            }
        }
        Vec3 lower = plane.at(0, -0.76 * size, 0.04);
        Vec3 upper = plane.at(0, 0.76 * size, 0.04);
        Vec3 left = plane.at(-0.35 * size, 0, 0.04);
        Vec3 right = plane.at(0.35 * size, 0, 0.04);
        int centerAlpha = (int) (alpha * (0.55 + 0.45 * seal) * (1 - release));
        stroke(out, matrix, plane, lower, left, 0.022, 0xB2DDE6, centerAlpha);
        stroke(out, matrix, plane, left, upper, 0.022, 0xF2F9F6, centerAlpha);
        stroke(out, matrix, plane, upper, right, 0.022, 0xF2F9F6, centerAlpha);
        stroke(out, matrix, plane, right, lower, 0.022, 0xB2DDE6, centerAlpha);
        for (int i = 0; i < 7; i++){
            double x = (i % 2 == 0 ? 1 : -1) * (0.18 + 0.08 * i + release * 0.22);
            double y = -0.58 + i * 0.18 - release * (0.18 + i * 0.06);
            fleck(out, matrix, plane, x, y, 0.075 + release * 0.19, 0.015 + i % 3 * 0.005,
                  0xCCECF2, alpha * (i % 3 + 2) / 4);
        }
    }

    private static Vec3 frostPoint(SigilPlane plane, double angle, double radius, double release, int piece) {
        return plane.at(Math.cos(angle) * 0.71 * radius + Math.sin(angle) * 0.15,
                        Math.sin(angle) * 0.88 * radius - release * (piece % 3) * 0.17,
                        Math.cos(angle) * 0.12 + release * piece * 0.06);
    }

    private static void drawEclipse(VertexConsumer out, Matrix4f matrix, SigilPlane plane, float age) {
        float opening = Mth.clamp(age / 3, 0, 1);
        float close = Mth.clamp((age - 6) / 10, 0, 1);
        double shift = 0.16 + 0.36 * opening - 0.29 * close;
        double outer = 0.71 + 0.07 * opening;
        int alpha = (int) (244 * (1 - close * close));
        for (int i = 0; i < 30; i++){
            double start = -2.78 + i * 0.148;
            double end = start + 0.148;
            double phase = i / 30.0;
            Vec3 a = eclipsePoint(plane, start, outer, 0, 0.02);
            Vec3 b = eclipsePoint(plane, end, outer, 0, 0.02);
            Vec3 innerA = eclipsePoint(plane, start, outer - shift, 0.11, 0);
            Vec3 innerB = eclipsePoint(plane, end, outer - shift, 0.11, 0);
            double taperA = Math.sin(phase * Math.PI);
            double taperB = Math.sin((i + 1) / 30.0 * Math.PI);
            quad(out, matrix, a, b, b.lerp(innerB, taperB), a.lerp(innerA, taperA),
                 i % 4 == 0 ? 0x401627 : 0x230F23, alpha);
            int rimAlpha = (int) (alpha * Math.sin(phase * Math.PI));
            stroke(out, matrix, plane, a, b, 0.055, 0x8D2146, rimAlpha / 2);
            stroke(out, matrix, plane, a, b, 0.013, i > 16 && i < 24 ? 0xF2B887 : 0xC25465, rimAlpha);
            if (i > 7 && i < 24){
                a = eclipsePoint(plane, start, outer + 0.13 + close * 0.12, 0, -0.03);
                b = eclipsePoint(plane, end, outer + 0.13 + close * 0.12, 0, -0.03);
                stroke(out, matrix, plane, a, b, 0.010, 0xB45269, rimAlpha * 2 / 3);
            }
        }
        for (int i = 0; i < 5; i++){
            double angle = -2.25 + i * 0.81;
            double reach = outer + 0.21 + close * (0.15 + i * 0.07);
            fleck(out, matrix, plane, Math.cos(angle) * reach, Math.sin(angle) * reach * 0.81, 0.08,
                  i == 3 ? 0.028 : 0.013, 0xE39288, alpha * 3 / 4);
        }
    }

    private static Vec3 eclipsePoint(SigilPlane plane, double angle, double radius, double offset, double depth) {
        double x = Math.cos(angle) * radius + offset;
        return plane.at(x, Math.sin(angle) * radius * 0.86 + x * 0.28, depth + x * 0.22);
    }

    private static void fleck(VertexConsumer out, Matrix4f matrix, SigilPlane plane, double x, double y, double z,
                              double size, int color, int alpha) {
        quad(out, matrix, plane.at(x, y + size * 2, z), plane.at(x + size, y, z),
             plane.at(x, y - size * 2, z), plane.at(x - size, y, z), color, alpha);
    }

    private static void stroke(VertexConsumer out, Matrix4f matrix, SigilPlane plane, Vec3 from, Vec3 to,
                               double width, int color, int alpha) {
        Vec3 edge = plane.facing.cross(to.subtract(from)).normalize().scale(width);
        quad(out, matrix, from.add(edge), from.subtract(edge), to.subtract(edge), to.add(edge), color, alpha);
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

    private record AngleSpan(double start, double end) {}

    private record SigilPlane(Vec3 center, Vec3 across, Vec3 facing, Vec3 up, double scale) {
        Vec3 at(double x, double y, double depth) {
            return center.add(across.scale(x * scale)).add(facing.scale(depth * scale)).add(up.scale(y * scale));
        }
    }
}
