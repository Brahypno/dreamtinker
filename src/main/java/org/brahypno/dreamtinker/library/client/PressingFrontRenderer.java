package org.brahypno.dreamtinker.library.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.brahypno.dreamtinker.Dreamtinker;
import org.brahypno.dreamtinker.common.effect.PressingFrontEffect;
import org.joml.Matrix4f;

@Mod.EventBusSubscriber(modid = Dreamtinker.MODID, value = Dist.CLIENT)
public final class PressingFrontRenderer {
    private PressingFrontRenderer() {}

    @SubscribeEvent
    public static void render(RenderLivingEvent.Post<?, ?> event) {
        var entity = event.getEntity();
        if (!entity.isAlive() || entity.isInvisible() || !PressingFrontEffect.hasPressure(entity)
            || entity.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) > 32 * 32)
            return;

        float phase = (entity.tickCount % 28 + event.getPartialTick()) / 28F;
        float fade = Mth.clamp(Math.min(phase * 6, (1 - phase) * 5), 0, 1);
        float height = entity.getBbHeight() * 0.87F * (1 - phase * phase) + 0.04F;
        float radius = entity.getBbWidth() * 0.65F + 0.18F + phase * phase * 0.08F;
        float pixel = Mth.clamp(entity.getBbHeight() / 54, 0.018F, 0.06F);
        var out = event.getMultiBufferSource().getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE);
        Matrix4f matrix = event.getPoseStack().last().pose();
        for (int i = 0; i < 16; i++){
            float angle = i * Mth.TWO_PI / 16;
            float x = Mth.cos(angle), z = Mth.sin(angle);
            float width = radius * 0.185F;
            band(out, matrix, x, z, radius, width, height, pixel, 0xFFD575, (int) (215 * fade));
            band(out, matrix, x, z, radius, width, height - pixel, pixel, 0xA2501D, (int) (180 * fade));
            if (i % 2 == 0){
                band(out, matrix, x, z, radius, width * 0.65F, height - 2 * pixel, pixel, 0xE69932, (int) (215 * fade));
                band(out, matrix, x, z, radius, width * 0.28F, height - 3 * pixel, pixel, 0xFFE799, (int) (240 * fade));
            }
        }
    }

    private static void band(VertexConsumer out, Matrix4f matrix, float x, float z, float radius, float width,
                             float y, float thickness, int color, int alpha) {
        float leftX = x * radius - z * width, leftZ = z * radius + x * width;
        float rightX = x * radius + z * width, rightZ = z * radius - x * width;
        int r = color >> 16, g = color >> 8 & 255, b = color & 255;
        out.vertex(matrix, leftX, y, leftZ).color(r, g, b, alpha).endVertex();
        out.vertex(matrix, rightX, y, rightZ).color(r, g, b, alpha).endVertex();
        out.vertex(matrix, rightX, y + thickness, rightZ).color(r, g, b, alpha).endVertex();
        out.vertex(matrix, leftX, y + thickness, leftZ).color(r, g, b, alpha).endVertex();
    }
}
