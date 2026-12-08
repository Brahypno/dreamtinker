package org.brahypno.dreamtinker.library.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.brahypno.dreamtinker.Dreamtinker;
import org.brahypno.dreamtinker.Entity.CrescentSlashProjectile;
import org.brahypno.dreamtinker.library.client.DTRenderTypes;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;

@OnlyIn(Dist.CLIENT)
public class CrescentSlashProjectileRenderer extends AbstractSlashProjectileRenderer<CrescentSlashProjectile> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(
            Dreamtinker.MODID,
            "textures/entity/crescent_slash_projectile.png"
    );

    private static final float TEX_W = 64.0F;
    private static final float TEX_H = 32.0F;

    private static final float CORE_Y0 = 0.0F;
    private static final float CORE_Y1 = 16.0F;

    private static final float HALO_Y0 = 16.0F;
    private static final float HALO_Y1 = 32.0F;

    public CrescentSlashProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected RenderType getRenderType(CrescentSlashProjectile entity) {
        return entity.isOverrideDamageAndPierce() ? DTRenderTypes.NARCISSUS_SIGIL_CORE : super.getRenderType(entity);
    }

    @Override
    protected float getForwardRotationDegrees(CrescentSlashProjectile entity) {
        return entity.isOverrideDamageAndPierce() ? -90 : super.getForwardRotationDegrees(entity);
    }

    @Override
    protected void beforeRenderSlash(CrescentSlashProjectile entity, float partialTick, PoseStack poseStack) {
        if (entity.isOverrideDamageAndPierce())
            poseStack.mulPose(Axis.XP.rotationDegrees(-16));
    }

    @Override
    protected void renderSlash(
            CrescentSlashProjectile entity,
            float partialTick,
            PoseStack poseStack,
            VertexConsumer consumer,
            int light,
            int r,
            int g,
            int b,
            int a
    ) {
        if (entity.isOverrideDamageAndPierce()){
            drawMoonBlade(consumer, poseStack.last().pose(), a);
            return;
        }
        float powerScale = Mth.clamp(entity.getPower() / 8.0F, 0.80F, 1.45F);

        float coreLength = 1.85F * entity.getLengthScale() * powerScale;
        float coreWidth = 1.15F * entity.getWidthScale() * Mth.clamp(powerScale, 0.90F, 1.25F);

        float haloLength = coreLength * 1.10F;
        float haloWidth = coreWidth * 1.28F;

        float depth = 0.18F * entity.getWidthScale() * Mth.clamp(powerScale, 0.90F, 1.20F);

        renderCenteredExtrudedTexturedQuad(
                consumer, poseStack.last(),
                coreLength, coreWidth, depth,
                TEX_W, TEX_H,
                0.0F, CORE_Y0, TEX_W, CORE_Y1,
                light, r, g, b, a,
                0.32F
        );

        renderCenteredHorizontalTexturedQuad(
                consumer, poseStack.last(),
                haloLength, haloWidth, 0.0F,
                TEX_W, TEX_H,
                0.0F, HALO_Y0, TEX_W, HALO_Y1,
                light, r, g, b, alpha(a, 0.42F)
        );
    }

    private static void drawMoonBlade(VertexConsumer out, Matrix4f pose, int alpha) {
        for (int i = -11; i <= 11; i++){
            float across = i / 11f;
            float arc = 1 - across * across;
            float front = Math.round((-0.93f + arc * 1.6f) * 10) / 10f;
            float body = 0.10f + arc * 0.61f;
            float width = 0.20f;
            float z = (i - 0.5f) * width;
            bladeStrip(out, pose, front - body - 0.21f, front - 0.10f, z, width, 0x7A50C6, alpha / 3);
            bladeStrip(out, pose, front - body, front - 0.09f, z, width, 0xA996ED, alpha * 3 / 4);
            bladeStrip(out, pose, front - 0.09f, front + 0.07f, z, width, 0xF1F2FF, alpha);
        }
    }

    private static void bladeStrip(VertexConsumer out, Matrix4f pose, float start, float end, float z, float width, int rgb, int alpha) {
        bladeVertex(out, pose, start, z, rgb, alpha);
        bladeVertex(out, pose, end, z, rgb, alpha);
        bladeVertex(out, pose, end, z + width, rgb, alpha);
        bladeVertex(out, pose, start, z + width, rgb, alpha);
    }

    private static void bladeVertex(VertexConsumer out, Matrix4f pose, float x, float z, int rgb, int alpha) {
        out.vertex(pose, x, 0, z).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, alpha).endVertex();
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull CrescentSlashProjectile entity) {
        return TEXTURE;
    }

    @Override
    protected float getThicknessAlpha(CrescentSlashProjectile entity) {
        return entity.isOverrideDamageAndPierce() ? 0 : 0.10F;
    }

    @Override
    protected float getThicknessAngle(CrescentSlashProjectile entity) {
        return 22.0F;
    }
}
