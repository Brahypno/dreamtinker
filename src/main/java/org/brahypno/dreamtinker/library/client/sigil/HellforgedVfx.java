package org.brahypno.dreamtinker.library.client.sigil;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.brahypno.dreamtinker.network.S2CEntityLink.Style;
import org.joml.Matrix4f;

final class HellforgedVfx {
    private static final RenderType EDGE = array("mobsacrifice");
    private static final RenderType WARD = array("bindingarray");
    private static final RenderType UPGRADE = array("bindinglightningarray");
    private static final RenderType MINING = array("fastminersigil");

    private HellforgedVfx() {}

    private static RenderType array(String name) {
        return RenderType.entityTranslucentEmissive(new ResourceLocation("bloodmagic", "textures/models/alchemyarrays/" + name + ".png"));
    }

    static void draw(MultiBufferSource.BufferSource buffer, Matrix4f matrix, Vec3 camera, Style style, Vec3 origin, Vec3 facing, float progress) {
        boolean ward = style == Style.HELLFORGED_WARD;
        boolean mining = style == Style.HELLFORGED_MINING;
        RenderType type = ward ? WARD : mining ? MINING : EDGE;
        Vec3 normal = facing.subtract(origin).multiply(1, mining ? 1 : 0, 1).normalize();
        if (normal.lengthSqr() < 0.001)
            normal = new Vec3(0, 0, 1);
        Vec3 right = new Vec3(normal.z, 0, -normal.x).normalize();
        if (right.lengthSqr() < 0.001)
            right = new Vec3(1, 0, 0);
        Vec3 up = normal.cross(right);
        float ease = 1 - (1 - progress) * (1 - progress);
        double radius = mining ? 0.48 - 0.24 * ease : ward ? 0.31 + 0.22 * ease : 0.68 - 0.34 * ease;
        Vec3 center = origin.subtract(camera).add(normal.scale(ward ? 1.04 : mining ? 0.12 : 0.87));
        double angle = (ward ? -0.38 : 0.55) * (1 - ease);
        Vec3 x = right.scale(Math.cos(angle)).add(up.scale(Math.sin(angle))).scale(radius);
        Vec3 y = normal.cross(x);
        int alpha = (int) (255 * Math.min(1, (1 - progress) * 1.65));
        drawArray(buffer, matrix, type, center, x, y, alpha);
    }

    static void drawUpgrade(MultiBufferSource.BufferSource buffer, Matrix4f matrix, Vec3 feet, float progress) {
        double radius = 1.12 - 0.64 * progress * progress;
        double angle = progress * 0.65;
        Vec3 x = new Vec3(Math.cos(angle), 0, Math.sin(angle)).scale(radius);
        Vec3 y = new Vec3(x.z, 0, -x.x);
        Vec3 center = feet.add(0, 0.06 + progress * 1.13, 0);
        int alpha = (int) (255 * Math.min(1, Math.min(progress * 6, (1 - progress) * 3)));
        drawArray(buffer, matrix, UPGRADE, center, x, y, alpha);
    }

    private static void drawArray(MultiBufferSource.BufferSource buffer, Matrix4f matrix, RenderType type,
                                  Vec3 center, Vec3 x, Vec3 y, int alpha) {
        VertexConsumer out = buffer.getBuffer(type);
        vertex(out, matrix, center.subtract(x).add(y), 0, 0, alpha);
        vertex(out, matrix, center.subtract(x).subtract(y), 0, 1, alpha);
        vertex(out, matrix, center.add(x).subtract(y), 1, 1, alpha);
        vertex(out, matrix, center.add(x).add(y), 1, 0, alpha);
        buffer.endBatch(type);
    }

    private static void vertex(VertexConsumer out, Matrix4f matrix, Vec3 pos, int u, int v, int alpha) {
        out.vertex(matrix, (float) pos.x, (float) pos.y, (float) pos.z).color(255, 26, 39, alpha).uv(u, v)
           .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
    }
}
