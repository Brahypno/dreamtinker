package org.brahypno.dreamtinker.library.client.sigil;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.brahypno.dreamtinker.library.client.DTRenderTypes;
import org.joml.Matrix4f;

final class DewVfx {
    private static final RenderType ECHO = RenderType.entityTranslucentEmissive(new ResourceLocation("minecraft", "textures/misc/white.png"));
    private static final HumanoidModel<LivingEntity> ARMOR =
            new HumanoidModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR));

    private DewVfx() {}

    static void render(MultiBufferSource.BufferSource buffer, PoseStack pose, Vec3 center, LivingEntity wearer,
                       float partialTick, float age, boolean burst, boolean reduced) {
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vec3 side = new Vec3(camera.getLeftVector());
        Vec3 up = new Vec3(camera.getUpVector());
        boolean firstPerson = camera.getEntity() == wearer && !camera.isDetached();
        float t = age / (burst ? 14f : 22f);
        float opacity = Math.min(1, t * 8) * (1 - t);
        double drift = burst ? 1 - (1 - t) * (1 - t) : (1 - t) * (1 - t);
        if (!firstPerson && !wearer.isInvisible() && center.lengthSqr() > 0.7){
            float yaw = Mth.rotLerp(partialTick, wearer.yBodyRotO, wearer.yBodyRot);
            ARMOR.crouching = wearer.isCrouching();
            ARMOR.hat.visible = false;
            ARMOR.setupAnim(wearer, wearer.walkAnimation.position(partialTick), wearer.walkAnimation.speed(partialTick),
                            wearer.tickCount + partialTick, Mth.wrapDegrees(wearer.getViewYRot(partialTick) - yaw), wearer.getViewXRot(partialTick));
            Vec3 feet = center.add(0, -wearer.getBbHeight() * 0.65, 0);
            for (int sign = -1; sign <= 1; sign += 2){
                Vec3 echo = feet.add(side.scale(sign * (0.035 + drift * (burst ? 0.47 : 0.18)))).add(0, drift * 0.12, 0);
                pose.pushPose();
                pose.translate(echo.x, echo.y, echo.z);
                pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
                float scale = wearer.getBbHeight() / (wearer.isCrouching() ? 1.5f : 1.8f);
                pose.scale(-scale, -scale, scale);
                pose.translate(0, -1.501, 0);
                ARMOR.renderToBuffer(pose, buffer.getBuffer(ECHO), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                                     0.83f, sign < 0 ? 0.78f : 0.95f, 1, opacity * 0.28f);
                pose.popPose();
            }
            buffer.endBatch(ECHO);
        }

        // Let the glints pass the wearer's peripheral vision without drawing armor around the camera.
        Vec3 origin = firstPerson ? new Vec3(camera.getLookVector()).scale(0.92) : center;
        VertexConsumer out = buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE);
        for (int i = 0; i < (reduced ? 8 : 18); i++){
            double phase = i * 2.4;
            double u = Mth.clamp(t * 1.25 - (i % 4) * 0.08, 0, 1);
            double x = (firstPerson ? 0.61 : wearer.getBbWidth() * 0.58) + drift * (burst ? 0.49 : 0.18);
            double y = ((i * 7 % 19) / 18.0 - 0.63) * (firstPerson ? 0.93 : wearer.getBbHeight());
            double size = (firstPerson ? 0.009 : 0.024) * (1 + i % 3 * 0.35);
            Vec3 p = origin.add(side.scale((i % 2 == 0 ? -1 : 1) * (x + 0.13 * Math.sin(phase + u * 2))))
                           .add(up.scale(y + u * (burst ? 0.26 : 0.48)));
            int alpha = (int) (205 * Math.sin(u * Math.PI));
            Vec3 edge = side.scale(size * 0.5);
            Vec3 tail = p.subtract(up.scale(size * (burst ? 3 : 5)));
            Matrix4f matrix = pose.last().pose();
            vertex(out, matrix, tail.subtract(edge), 0);
            vertex(out, matrix, tail.add(edge), 0);
            vertex(out, matrix, p.add(edge), alpha);
            vertex(out, matrix, p.subtract(edge), alpha);
        }
    }

    private static void vertex(VertexConsumer out, Matrix4f matrix, Vec3 p, int alpha) {
        out.vertex(matrix, (float) p.x, (float) p.y, (float) p.z).color(226, 222, 255, alpha).endVertex();
    }
}
