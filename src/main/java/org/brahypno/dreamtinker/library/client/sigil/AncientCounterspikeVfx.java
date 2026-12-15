package org.brahypno.dreamtinker.library.client.sigil;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.registries.BuiltInRegistries;

final class AncientCounterspikeVfx {
    private static final MultiBufferSource.BufferSource BUFFER = MultiBufferSource.immediate(new BufferBuilder(16384));
    private static final ItemStack SPIKE = BuiltInRegistries.ITEM.getOptional(new ResourceLocation("legendary_monsters", "ancient_spike"))
                                                               .map(ItemStack::new).orElse(ItemStack.EMPTY);

    private AncientCounterspikeVfx() {}

    static void impact(ClientLevel level, Vec3 holder, Vec3 point) {
        Vec3 normal = point.subtract(holder).normalize();
        Vec3 face = holder.add(normal.scale(0.98));
        var chips = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState());
        for (int i = 0; i < 16; i++){
            Vec3 origin = face.offsetRandom(level.random, 0.52F);
            Vec3 velocity = normal.scale(0.3 + level.random.nextFloat() * 0.45).offsetRandom(level.random, 0.7F);
            level.addParticle(chips, origin.x, origin.y, origin.z, velocity.x, velocity.y, velocity.z);
        }
        point = point.subtract(normal.scale(0.34));
        for (int i = 0; i < 10; i++){
            var speed = Vec3.ZERO.offsetRandom(level.random, 0.65F);
            level.addParticle(ParticleTypes.CRIT, point.x, point.y, point.z, speed.x, speed.y, speed.z);
        }
    }

    static void render(PoseStack pose, Vec3 camera, LivingEntity holder, float partial, float age) {
        if (SPIKE.isEmpty() || !holder.isBlocking())
            return;
        var mc = Minecraft.getInstance();
        boolean first = mc.getCameraEntity() == holder && mc.options.getCameraType().isFirstPerson();
        boolean right = (holder.getMainArm() == HumanoidArm.RIGHT) == (holder.getUsedItemHand() == InteractionHand.MAIN_HAND);
        float thrust = Math.min(1, age / 1.5F);
        float yaw = holder.getViewYRot(partial);
        Vec3 origin = holder.getPosition(partial).subtract(camera);
        int light = LevelRenderer.getLightColor(holder.level(), holder.blockPosition());
        pose.pushPose();
        pose.translate(origin.x, origin.y + holder.getEyeHeight(), origin.z);
        pose.mulPose(Axis.YP.rotationDegrees(-yaw - 90));
        pose.mulPose(Axis.ZP.rotationDegrees(-holder.getViewXRot(partial)));
        // A single rigid shard strikes outwards and breaks away with the stone chips.
        pose.translate(first ? 0.79 : 0.86, first ? -0.10 : -0.38, (right ? 1 : -1) * 0.26);
        pose.mulPose(Axis.YP.rotationDegrees(right ? 15 : -15));
        pose.mulPose(Axis.ZP.rotationDegrees(first ? 16 : 8));
        pose.translate(0.23 + thrust * 0.25, 0, 0);
        pose.scale(1.06F, 0.55F, 0.76F);
        pose.mulPose(Axis.ZP.rotationDegrees(-51));
        mc.getItemRenderer().renderStatic(SPIKE, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose, BUFFER, holder.level(), 0);
        BUFFER.endBatch();
        pose.popPose();
    }
}
