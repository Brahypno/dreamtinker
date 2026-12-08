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
import org.brahypno.dreamtinker.Entity.WingSlashProjectile;
import org.brahypno.dreamtinker.library.client.DTRenderTypes;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;

@OnlyIn(Dist.CLIENT)
public class WingSlashProjectileRenderer extends AbstractSlashProjectileRenderer<WingSlashProjectile> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(
            Dreamtinker.MODID,
            "textures/entity/wing_slash_projectile.png"
    );

    private static final float TEX_W = 96.0F;
    private static final float TEX_H = 32.0F;

    private static final float TAIL_X0 = 0.0F;
    private static final float TAIL_X1 = 24.0F;

    private static final float BODY_X0 = 24.0F;
    private static final float BODY_X1 = 56.0F;

    private static final float HEAD_X0 = 56.0F;
    private static final float HEAD_X1 = 96.0F;

    private static final float CORE_Y0 = 0.0F;
    private static final float CORE_Y1 = 16.0F;

    private static final float HALO_Y0 = 16.0F;
    private static final float HALO_Y1 = 32.0F;

    public WingSlashProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected RenderType getRenderType(WingSlashProjectile entity) {
        return entity.isBrokenOath() ? DTRenderTypes.NARCISSUS_SIGIL_CORE : super.getRenderType(entity);
    }

    @Override
    protected float getForwardRotationDegrees(WingSlashProjectile entity) {
        return entity.isBrokenOath() ? -90.0F : super.getForwardRotationDegrees(entity);
    }

    @Override
    protected void beforeRenderSlash(WingSlashProjectile entity, float partialTick, PoseStack poseStack) {
        if (entity.isBrokenOath()){
            poseStack.mulPose(Axis.XP.rotationDegrees(45.0F));
            return;
        }
        float spinSpeed = entity.getSpinSpeed();

        if (spinSpeed != 0.0F){
            poseStack.mulPose(Axis.XP.rotationDegrees((entity.tickCount + partialTick) * spinSpeed));
        }
    }

    @Override
    protected void renderSlash(WingSlashProjectile entity, float partialTick, PoseStack poseStack, VertexConsumer consumer, int light, int r, int g, int b, int a) {
        float powerScale = Mth.clamp(entity.getPower() / 8.0F, 0.75F, 1.35F);
        float tailLength = 0.34F * entity.getLengthScale() * Mth.lerp(powerScale - 0.75F, 0.95F, 1.08F);
        float bodyLength = 0.72F * entity.getLengthScale() * powerScale;
        float headLength = 0.54F * Mth.clamp(entity.getLengthScale(), 0.85F, 1.18F);
        float coreWidth = 0.30F * entity.getWidthScale() * Mth.clamp(powerScale, 0.85F, 1.20F);
        float haloWidth = coreWidth * 1.75F;
        float depth = 0.105F * entity.getWidthScale() * Mth.clamp(powerScale, 0.85F, 1.25F);
        float x0 = -(tailLength + bodyLength + headLength) * 0.5F;

        if (entity.isBrokenOath()){
            drawBrokenBlade(consumer, poseStack.last().pose(), entity.tickCount + partialTick, a);
            return;
        }

        this.renderSwordQiLayer(consumer, poseStack, x0, tailLength, bodyLength, headLength, haloWidth, depth * 0.65F, light, r, g, b, alpha(a, 0.48F), 0.16F,
                                HALO_Y0, HALO_Y1);
        this.renderSwordQiLayer(consumer, poseStack, x0, tailLength, bodyLength, headLength, coreWidth, depth, light, r, g, b, a, 0.35F, CORE_Y0, CORE_Y1);
    }

    private static void drawBrokenBlade(VertexConsumer out, Matrix4f pose, float age, int alpha) {
        float darken = Mth.clamp(age / 5f, 0, 1);
        int core = Mth.color(Mth.lerp(darken, 0.81f, 0.12f), Mth.lerp(darken, 0.78f, 0.07f),
                             Mth.lerp(darken, 0.87f, 0.18f));
        for (int row = -8; row <= 8; row++){
            int end = Math.round(5 - row * row / 7.4f);
            int band = 1 + (8 - Math.abs(row)) / 2;
            int start = end - band;
            bladeRow(out, pose, row, start - 3, start - 1, 0x8757AF, alpha / 3);
            bladeRow(out, pose, row, start - 1, start, 0x4E3068, alpha);
            if (band > 1)
                bladeRow(out, pose, row, start, end - 1, core, alpha);
            bladeRow(out, pose, row, end - 1, end + 1, Math.abs(row) < 5 ? 0xF1DBFF : 0xB28CD5, alpha);
        }
    }

    private static void bladeRow(VertexConsumer out, Matrix4f pose, int row, int start, int end, int rgb, int alpha) {
        float pixel = WingSlashProjectile.BROKEN_OATH_BLADE_PIXEL;
        float x0 = start * pixel;
        float x1 = end * pixel;
        float y0 = row * pixel;
        float y1 = y0 + pixel;
        bladeVertex(out, pose, x0, y0, rgb, alpha);
        bladeVertex(out, pose, x1, y0, rgb, alpha);
        bladeVertex(out, pose, x1, y1, rgb, alpha);
        bladeVertex(out, pose, x0, y1, rgb, alpha);
    }

    private static void bladeVertex(VertexConsumer out, Matrix4f pose, float x, float y, int rgb, int alpha) {
        out.vertex(pose, x, y, 0).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, alpha).endVertex();
    }

    private void renderSwordQiLayer(VertexConsumer consumer, PoseStack poseStack, float startX, float tailLength, float bodyLength, float headLength, float width, float depth, int light, int r, int g, int b, int a, float sideAlpha, float texY0, float texY1) {
        float x = startX;

        renderExtrudedHorizontalSegment(consumer, poseStack.last(), x, x + tailLength, width * 1.10F, depth * 0.72F, TEX_W, TEX_H, TAIL_X0, texY0, TAIL_X1,
                                        texY1, light, r, g, b, a, sideAlpha);
        x += tailLength;

        renderExtrudedHorizontalSegment(consumer, poseStack.last(), x, x + bodyLength, width, depth, TEX_W, TEX_H, BODY_X0, texY0, BODY_X1, texY1, light, r, g,
                                        b, a, sideAlpha);
        x += bodyLength;

        renderExtrudedHorizontalSegment(consumer, poseStack.last(), x, x + headLength, width * 0.95F, depth * 0.82F, TEX_W, TEX_H, HEAD_X0, texY0, HEAD_X1,
                                        texY1, light, r, g, b, a, sideAlpha);
    }

    @Override
    protected float getThicknessAlpha(WingSlashProjectile entity) {
        return entity.isBrokenOath() ? 0F : 0.08F;
    }

    @Override
    protected float getThicknessAngle(WingSlashProjectile entity) {
        return 24.0F;
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull WingSlashProjectile entity) {
        return TEXTURE;
    }
}
