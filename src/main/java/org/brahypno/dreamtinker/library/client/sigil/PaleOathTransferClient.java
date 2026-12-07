package org.brahypno.dreamtinker.library.client.sigil;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.brahypno.dreamtinker.Dreamtinker;
import org.brahypno.dreamtinker.library.client.DTRenderTypes;
import org.brahypno.dreamtinker.network.S2CPaleOathTransfer;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

@Mod.EventBusSubscriber(modid = Dreamtinker.MODID, value = Dist.CLIENT)
public final class PaleOathTransferClient {
    private static final int DURATION = 22;
    private static final List<Link> ACTIVE = new ArrayList<>();
    private static ClientLevel activeLevel;

    private PaleOathTransferClient() {}

    public static void play(S2CPaleOathTransfer message) {
        ClientLevel level = Minecraft.getInstance().level;
        updateLevel(level);
        if (level == null)
            return;
        long now = level.getGameTime();
        for (Link link : ACTIVE){
            if (link.start == now && link.from.entityId() == message.from().entityId() && link.to.entityId() == message.to().entityId())
                return;
        }
        ACTIVE.add(new Link(message.from(), message.to(), now));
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
            ACTIVE.removeIf(link -> level.getGameTime() - link.start >= DURATION);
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
        var buffer = minecraft.renderBuffers().bufferSource();
        Matrix4f matrix = event.getPoseStack().last().pose();
        boolean reduced = minecraft.options.particles().get() != ParticleStatus.ALL;
        for (Link link : ACTIVE){
            float partialTick = event.getPartialTick();
            float age = level.getGameTime() - link.start + partialTick;
            if (age < 0 || age >= DURATION)
                continue;
            Vec3 from = position(level, link.from, partialTick).subtract(camera);
            Vec3 to = position(level, link.to, partialTick).subtract(camera);
            Vec3 midpoint = from.lerp(to, 0.5);
            if (midpoint.lengthSqr() > 40 * 40 || from.distanceToSqr(to) < 0.01)
                continue;
            Vec3 direction = to.subtract(from).normalize();
            Vec3 across = direction.cross(midpoint.normalize()).normalize();
            if (across.lengthSqr() == 0)
                across = direction.cross(new Vec3(0, 1, 0)).normalize();
            if (across.lengthSqr() == 0)
                across = new Vec3(1, 0, 0);
            boolean simple = reduced || midpoint.lengthSqr() > 20 * 20;
            var core = buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE);
            draw(core, matrix, from, to, across, age, 0, 0.055, 0xC5D2FF, 0.32, simple ? 12 : 24);
            draw(core, matrix, from, to, across, age, 0, 0.024, 0xFFF5DB, 1, simple ? 12 : 24);
            if (!simple){
                draw(core, matrix, from, to, across, age, -1, 0.013, 0xE6E9FF, 0.65, 24);
                draw(core, matrix, from, to, across, age, 1, 0.013, 0xE6E9FF, 0.65, 24);
            }
        }
        buffer.endBatch(DTRenderTypes.NARCISSUS_SIGIL_CORE);
    }

    private static Vec3 position(ClientLevel level, S2CPaleOathTransfer.Endpoint endpoint, float partialTick) {
        Entity entity = level.getEntity(endpoint.entityId());
        return entity == null || !entity.isAlive() ? endpoint.position() : entity.getPosition(partialTick).add(0, entity.getBbHeight() * 0.65, 0);
    }

    private static void draw(VertexConsumer consumer, Matrix4f matrix, Vec3 from, Vec3 to, Vec3 across,
                             float age, int strand, double width, int color, double opacity, int segments) {
        double front = Mth.clamp(age / 9, 0, 1);
        double fade = 1 - Mth.clamp((age - 12) / (DURATION - 12), 0, 1);
        Vec3 edge = across.scale(width);
        Vec3 previous = from;
        for (int step = 1; step <= segments; step++){
            double fraction = front * step / segments;
            double envelope = Math.sin(fraction * Math.PI);
            double twist = Math.cos(fraction * 9 - age * 0.45) * strand * 0.18;
            Vec3 point = from.lerp(to, fraction).add(across.scale(envelope * twist)).add(0, 0.24 * envelope, 0);
            double pulse = Math.max(0, 1 - Math.abs(fraction - age / 10) * 7);
            int alpha = (int) (255 * fade * opacity * (0.32 + 0.68 * pulse));
            vertex(consumer, matrix, previous.add(edge), color, alpha);
            vertex(consumer, matrix, previous.subtract(edge), color, alpha);
            vertex(consumer, matrix, point.subtract(edge), color, alpha);
            vertex(consumer, matrix, point.add(edge), color, alpha);
            previous = point;
        }
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix, Vec3 point, int color, int alpha) {
        consumer.vertex(matrix, (float) point.x, (float) point.y, (float) point.z)
                .color(color >> 16 & 255, color >> 8 & 255, color & 255, alpha).endVertex();
    }

    private record Link(S2CPaleOathTransfer.Endpoint from, S2CPaleOathTransfer.Endpoint to, long start) {}
}
