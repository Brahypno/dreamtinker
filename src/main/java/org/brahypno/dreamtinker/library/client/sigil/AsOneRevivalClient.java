package org.brahypno.dreamtinker.library.client.sigil;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.brahypno.dreamtinker.Dreamtinker;
import org.brahypno.dreamtinker.library.client.DTRenderTypes;
import org.brahypno.dreamtinker.network.S2CAsOneRevival;

import java.util.ArrayList;
import java.util.List;

import static org.brahypno.dreamtinker.library.client.sigil.NarcissusSigilGeometry.ellipse;
import static org.brahypno.dreamtinker.library.client.sigil.NarcissusSigilGeometry.polygon;

@Mod.EventBusSubscriber(modid = Dreamtinker.MODID, value = Dist.CLIENT)
public final class AsOneRevivalClient {
    private static final int DURATION = 28;
    private static final int RANGE_SQUARED = 32 * 32;
    private static final int DETAIL_RANGE_SQUARED = 16 * 16;
    private static final int FADE_START_SQUARED = 24 * 24;
    private static final NarcissusSigilRenderer.Palette PALETTE = new NarcissusSigilRenderer.Palette(0xDF4141, 0xFFE7BA);
    private static final List<NarcissusSigilGeometry.Path> SIMPLE_SIGIL = List.of(
            ellipse(1, 1, 0, 24, 0, 0.65f, false),
            polygon(4, 0.95f, 0, 0.15f, 0.85f, false),
            polygon(3, 0.27f, Math.PI / 4, 0.45f, 1, true));
    private static final List<NarcissusSigilGeometry.Path> SIGIL = List.of(
            ellipse(1, 1, 0, 40, 0, 0.65f, false),
            polygon(4, 0.95f, 0, 0.15f, 0.85f, false),
            polygon(4, 0.95f, Math.PI / 4, 0.15f, 0.85f, false),
            ellipse(0.52f, 0.52f, 0, 24, 0.25f, 0.85f, false),
            polygon(3, 0.27f, Math.PI / 4, 0.45f, 1, true));
    private static final List<Revival> ACTIVE = new ArrayList<>();
    private static ClientLevel activeLevel;

    private AsOneRevivalClient() {}

    public static void play(S2CAsOneRevival message) {
        ClientLevel level = Minecraft.getInstance().level;
        updateLevel(level);
        if (level != null){
            float halfHeight = Mth.clamp(message.height() * 0.5f, 0.2f, 3f);
            Vec3 center = message.origin().add(0, halfHeight, 0);
            float radius = Mth.clamp(message.width() * 0.85f + 0.8f, 1f, 3f);
            ACTIVE.add(new Revival(center, halfHeight, radius, message.upperOffset(), level.getGameTime()));
        }
    }

    private static void updateLevel(ClientLevel level) {
        if (activeLevel != level){
            ACTIVE.clear();
            activeLevel = level;
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END)
            return;
        ClientLevel level = Minecraft.getInstance().level;
        updateLevel(level);
        if (level != null)
            ACTIVE.removeIf(revival -> level.getGameTime() - revival.start >= DURATION);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || ACTIVE.isEmpty())
            return;
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || level != activeLevel)
            return;

        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffer = minecraft.renderBuffers().bufferSource();
        boolean reduced = minecraft.options.particles().get() != ParticleStatus.ALL;
        for (Revival revival : ACTIVE){
            float age = level.getGameTime() - revival.start + event.getPartialTick();
            double distanceSquared = revival.center.distanceToSqr(camera);
            if (age < 0 || age >= DURATION || distanceSquared >= RANGE_SQUARED)
                continue;
            float open = Mth.clamp(age / 8f, 0f, 1f);
            float close = Mth.clamp((age - 14f) / (DURATION - 14f), 0f, 1f);
            float radius = revival.radius * Mth.lerp(open, 0.24f, 1f) * (1f - 0.82f * close);
            float gap = (revival.halfHeight - 0.05f) * (0.58f + 0.42f * open) * (1f - close);
            float distanceFade = Math.min(1f, (float) ((RANGE_SQUARED - distanceSquared) / (RANGE_SQUARED - FADE_START_SQUARED)));
            float alpha = Math.min(1f, age / 2f) * (1f - close) * distanceFade;
            List<NarcissusSigilGeometry.Path> paths = reduced || distanceSquared > DETAIL_RANGE_SQUARED ? SIMPLE_SIGIL : SIGIL;

            for (int side = -1; side <= 1; side += 2){
                pose.pushPose();
                pose.translate(revival.center.x - camera.x, revival.center.y - camera.y + side * gap, revival.center.z - camera.z);
                float yaw = 22.5f + side * age * 3f + (side > 0 ? revival.upperOffset : 0);
                pose.mulPose(Axis.YP.rotationDegrees(yaw));
                pose.mulPose(Axis.XP.rotationDegrees(90f));
                pose.scale(radius, radius, radius);
                NarcissusSigilRenderer.render(pose, buffer, paths, PALETTE, open, alpha, 1f - open);
                pose.popPose();
            }
        }
        buffer.endBatch(DTRenderTypes.NARCISSUS_SIGIL_GLOW);
        buffer.endBatch(DTRenderTypes.NARCISSUS_SIGIL_CORE);
    }

    private record Revival(Vec3 center, float halfHeight, float radius, int upperOffset, long start) {}
}
