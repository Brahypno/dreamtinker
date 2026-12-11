package org.brahypno.dreamtinker.library.client.sigil;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class MetamorphosisVfx {
    private MetamorphosisVfx() {}

    static void renderBody(VertexConsumer out, Matrix4f matrix, Vec3 torso, LivingEntity wearer,
                           float partialTick, float age, boolean entering) {
        double progress = Mth.clamp(age / 19, 0, 1);
        double spread = entering ? (1 - progress) * (1 - progress) : progress * progress;
        int alpha = (int) (238 * (1 - progress) * Math.min(1, (age + 1) / 2));
        float yaw = Mth.rotLerp(partialTick, wearer.yBodyRotO, wearer.yBodyRot);
        double rotation = Math.toRadians(yaw) + (entering ? -1 : 1) * spread * 0.65;
        double radius = wearer.getBbWidth() * 0.55 + 0.18;
        double height = wearer.getBbHeight();
        Vec3 root = torso.add(0, -height * 0.46 - (entering ? 0.38 : -0.28) * spread, 0);
        for (int rib = 0; rib < 9; rib++){
            double angle = rotation + rib * (Math.PI * 2 / 9);
            double distance = radius + spread * (0.21 + (rib % 3) * 0.13);
            double bias = (rib % 3 - 1) * 0.09;
            Vec3 bottom = bodyPoint(root, angle - 0.25, distance * 0.71, height * (0.05 + bias));
            Vec3 waist = bodyPoint(root, angle, distance, height * (0.23 - bias));
            Vec3 shoulder = bodyPoint(root, angle + 0.15, distance * 1.21, height * (0.54 + bias));
            Vec3 crown = bodyPoint(root, angle + 0.28, distance * 0.69, height * (0.74 + bias));
            Vec3 tangent = new Vec3(-Math.sin(angle), 0, Math.cos(angle));
            Vec3 shadowShoulder = shoulder.add(tangent.scale(0.15 + spread * 0.09));
            Vec3 shadowWaist = waist.add(tangent.scale(0.09 + spread * 0.07));
            quad(out, matrix, bottom, waist, shadowWaist, bottom, 0x493044, alpha * 3 / 4);
            quad(out, matrix, waist, shoulder, shadowShoulder, shadowWaist, 0x382236, alpha * 4 / 5);
            quad(out, matrix, shoulder, crown, crown, shadowShoulder, 0x715064, alpha * 3 / 4);
            Vec3 edge = tangent.scale(0.018);
            quad(out, matrix, bottom, waist, waist.add(edge), bottom, 0xA57D71, alpha * 3 / 4);
            quad(out, matrix, waist, shoulder, shoulder.add(edge), waist.add(edge), entering ? 0xE7C8A1 : 0xC7AFB6, alpha);
            quad(out, matrix, shoulder, crown, crown, shoulder.add(edge), 0xE7D6C1, alpha * 5 / 6);
        }
    }

    static void renderField(VertexConsumer out, Matrix4f matrix, Vec3 origin, Vec3 extent, float age, boolean frost) {
        double progress = Mth.clamp(age / (frost ? 21 : 17), 0, 1);
        double reach = frost ? 1 - 0.87 * (1 - progress) * (1 - progress) : Mth.clamp(age / 5, 0.17, 1);
        int alpha = (int) (240 * (1 - progress * progress));
        double x = extent.x * reach;
        double z = extent.z * reach;
        for (int side = 0; side < 4; side++){
            boolean alongX = side % 2 == 0;
            Vec3 edge = alongX ? new Vec3(x, 0, 0) : new Vec3(0, 0, z);
            Vec3 normal = alongX ? new Vec3(0, 0, z) : new Vec3(x, 0, 0);
            if (side >= 2)
                normal = normal.scale(-1);
            Vec3 middle = origin.add(normal);
            if (frost){
                drawRimeSide(out, matrix, middle, edge, normal, alpha);
            } else {
                drawEmberSide(out, matrix, middle, edge, normal, progress, alpha, side);
            }
        }
    }

    private static void drawRimeSide(VertexConsumer out, Matrix4f matrix, Vec3 middle, Vec3 edge, Vec3 normal, int alpha) {
        Vec3 inward = normal.normalize().scale(-0.065);
        for (int sign = -1; sign <= 1; sign += 2){
            Vec3 corner = middle.add(edge.scale(sign));
            Vec3 start = corner.subtract(edge.scale(sign * 0.31));
            quad(out, matrix, start, corner, corner.add(inward), start.add(inward), 0xAAD1D6, alpha);
            quad(out, matrix, start.add(inward), corner.add(inward), corner.add(inward.scale(3)), start.add(inward.scale(3)),
                 0x334D67, alpha * 3 / 4);
            for (int i = 0; i < 4; i++){
                double position = sign * (0.13 + i * 0.13);
                Vec3 tip = middle.add(edge.scale(position)).add(inward.scale(2));
                Vec3 root = tip.add(inward.scale(2 + i));
                Vec3 across = edge.normalize().scale(0.025 + i * 0.009);
                quad(out, matrix, root, tip.subtract(across), tip, tip.add(across), 0x7CABB9, alpha * 3 / 4);
            }
        }
    }

    private static void drawEmberSide(VertexConsumer out, Matrix4f matrix, Vec3 middle, Vec3 edge, Vec3 normal,
                                      double progress, int alpha, int side) {
        Vec3 inward = normal.normalize().scale(-0.085);
        Vec3 along = edge.normalize();
        for (int i = 0; i < 5; i++){
            double offset = -0.8 + i * 0.4 + 0.06 * Math.sin(i * 3.0 + side);
            Vec3 base = middle.add(edge.scale(offset)).add(inward.scale(2 + i % 3));
            Vec3 left = base.subtract(along.scale(0.32));
            Vec3 right = base.add(along.scale(0.28));
            double height = Math.sin(progress * Math.PI) * (0.38 + (i + side) % 3 * 0.24);
            Vec3 ridge = base.add(inward.scale(2)).add(0, height * 0.58, 0);
            Vec3 tip = ridge.add(along.scale(0.17)).add(0, height * 0.42, 0);
            quad(out, matrix, left, right, ridge.add(along.scale(0.15)), ridge, 0x39172D, alpha * 3 / 4);
            quad(out, matrix, ridge, ridge.add(along.scale(0.15)), tip, tip, 0xA94443, alpha);
            quad(out, matrix, right, right.add(inward.scale(0.35)), tip.add(along.scale(0.028)), tip,
                 0xF4AD71, alpha * 4 / 5);
        }
    }

    private static Vec3 bodyPoint(Vec3 root, double angle, double distance, double height) {
        return root.add(Math.cos(angle) * distance, height, Math.sin(angle) * distance);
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
