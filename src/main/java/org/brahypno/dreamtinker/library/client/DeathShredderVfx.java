package org.brahypno.dreamtinker.library.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.model.data.ModelData;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import org.brahypno.dreamtinker.tools.DreamtinkerModifiers;
import org.brahypno.dreamtinker.tools.DreamtinkerTools;
import org.joml.Matrix4f;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public final class DeathShredderVfx {
    private static final Map<BakedModel, List<BladeFace>> BLADE_FACES = new WeakHashMap<>();
    // Centers of the teeth in the 32px and 16px source sprites, from the root to the tip.
    private static final int[][] LARGE_TEETH = {{12,15},{13,14},{14,13},{15,12},{16,11},{17,10},{18,9},{19,8},{20,7},
                                                 {21,6},{22,5},{23,4},{24,3},{26,3},{28,3},{30,3}};
    private static final int[][] SMALL_TEETH = {{5,6},{6,5},{7,4},{8,3},{9,2},{10,1},{11,1},{12,1},{13,1},{14,1}};

    private DeathShredderVfx() {}

    public static void renderHeld(LivingEntity entity, ItemStack stack, ItemDisplayContext context, boolean leftHand,
                                  PoseStack poses, MultiBufferSource buffers) {
        if (!stack.is(DreamtinkerTools.chain_saw_blade.get()))
            return;
        var tool = ToolStack.from(stack);
        if (tool.isBroken())
            return;
        var modifier = DreamtinkerModifiers.death_shredder.get();
        float heat = Mth.clamp(modifier.visualHeat(tool), 0, 1);
        boolean active = entity.isUsingItem() && entity.getUseItem() == stack;
        float rotation = modifier.visualRotation(tool);
        if (!active && rotation <= 0 && heat < 0.42F)
            return;

        poses.pushPose();
        var mc = Minecraft.getInstance();
        BakedModel model = mc.getItemRenderer().getModel(stack, entity.level(), entity, entity.getId() + context.ordinal());
        model = model.applyTransform(context, poses, leftHand);
        poses.translate(-0.5, -0.5, -0.5);
        List<BladeFace> faces = BLADE_FACES.computeIfAbsent(model, DeathShredderVfx::findBladeFaces);
        if (!faces.isEmpty()){
            VertexConsumer out = buffers.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE);
            double time = entity.level().getGameTime() + mc.getFrameTime();
            for (BladeFace face : faces)
                drawTeeth(out, poses.last().pose(), face, heat, active, rotation, time);
        }
        poses.popPose();
    }

    private static List<BladeFace> findBladeFaces(BakedModel model) {
        List<BladeFace> faces = new ArrayList<>(2);
        for (BakedQuad quad : model.getQuads(null, null, RandomSource.create(42), ModelData.EMPTY, null)){
            if (quad.getDirection().getAxis() != Direction.Axis.Z
                || !quad.getSprite().contents().name().getPath().contains("chain_saw_blade/"))
                continue;
            String sprite = quad.getSprite().contents().name().getPath();
            if (!sprite.contains("/teeth"))
                continue;
            int[] vertices = quad.getVertices();
            float left = Float.POSITIVE_INFINITY;
            float bottom = Float.POSITIVE_INFINITY;
            float right = Float.NEGATIVE_INFINITY;
            float top = Float.NEGATIVE_INFINITY;
            int stride = vertices.length / 4;
            for (int i = 0; i < 4; i++){
                float x = Float.intBitsToFloat(vertices[i * stride]);
                float y = Float.intBitsToFloat(vertices[i * stride + 1]);
                left = Math.min(left, x);
                right = Math.max(right, x);
                bottom = Math.min(bottom, y);
                top = Math.max(top, y);
            }
            if (right - left < 0.7F || top - bottom < 0.7F)
                continue;
            int direction = quad.getDirection().getStepZ();
            float z = Float.intBitsToFloat(vertices[2]) + direction * 0.0025F;
            faces.add(new BladeFace(left, right, bottom, top, z, sprite.contains("/large/")));
        }
        return faces;
    }

    private static void drawTeeth(VertexConsumer out, Matrix4f pose, BladeFace face, float heat, boolean active,
                                  float rotation, double time) {
        int[][] teeth = face.large ? LARGE_TEETH : SMALL_TEETH;
        int size = face.large ? 32 : 16;
        float redHeat = Mth.clamp((heat - 0.40F) / 0.56F, 0, 1);
        int hot = (int) (redHeat * 193);
        double phase = time * (1.05 + 1.25 * rotation);
        for (int i = 0; i < teeth.length; i++){
            float light = active || rotation > 0 ? (float) Math.pow(0.5 + 0.5 * Math.cos((i - phase) * 1.23), 3) : 0;
            int moving = (int) (light * (active ? 225 : 180 * rotation));
            int alpha = Math.max(hot, moving);
            if (alpha < 8)
                continue;
            int color = redHeat < 0.2F ? 0xFFE4A7 : moving > hot ? 0xFFAA51 : 0xE4421E;
            float half = alpha > 120 ? 0.60F : 0.44F;
            float x = teeth[i][0] + 0.5F;
            float y = teeth[i][1] + 0.5F;
            float left = Mth.lerp((x - half) / size, face.left, face.right);
            float right = Mth.lerp((x + half) / size, face.left, face.right);
            float top = Mth.lerp((y - half) / size, face.top, face.bottom);
            float bottom = Mth.lerp((y + half) / size, face.top, face.bottom);
            vertex(out, pose, left, top, face.z, color, alpha);
            vertex(out, pose, left, bottom, face.z, color, alpha);
            vertex(out, pose, right, bottom, face.z, color, alpha);
            vertex(out, pose, right, top, face.z, color, alpha);
        }
    }

    public static void playContact(ClientLevel level, S2CEntityLink message) {
        boolean overheating = message.style() == S2CEntityLink.Style.SAW_OVERHEAT;
        for (var endpoint : message.sources()){
            Vec3 point = endpoint.position();
            Vec3 back = message.recipient().position().subtract(point).normalize();
            for (int i = 0; i < (overheating ? 12 : 7); i++){
                Vec3 speed = back.scale(0.06 + level.random.nextDouble() * 0.12)
                                 .add(level.random.nextGaussian() * 0.047, 0.04 + level.random.nextDouble() * 0.14,
                                      level.random.nextGaussian() * 0.047);
                var particle = overheating && i % 2 == 0 ? ParticleTypes.SMOKE
                               : i % 3 == 0 ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.SMALL_FLAME;
                level.addParticle(particle, point.x, point.y, point.z, speed.x, speed.y, speed.z);
            }
        }
    }

    private static void vertex(VertexConsumer out, Matrix4f pose, float x, float y, float z, int color, int alpha) {
        out.vertex(pose, x, y, z).color(color >> 16 & 255, color >> 8 & 255, color & 255, alpha).endVertex();
    }

    private record BladeFace(float left, float right, float bottom, float top, float z, boolean large) {}
}
