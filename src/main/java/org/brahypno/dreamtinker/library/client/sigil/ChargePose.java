package org.brahypno.dreamtinker.library.client.sigil;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.brahypno.dreamtinker.library.compat.legendary_monsters.WitheringChargeVisuals;

import java.util.IdentityHashMap;
import java.util.Map;

public final class ChargePose {
    private static final Map<Player, ChargePose> ACTIVE = new IdentityHashMap<>();
    private static final int DURATION = 10;
    private final InteractionHand hand;
    private final Item weapon;
    private final int slot;
    private final long start;

    private ChargePose(Player player, int slot) {
        hand = slot == Inventory.SLOT_OFFHAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        this.slot = slot;
        weapon = player.getItemInHand(hand).getItem();
        start = player.level().getGameTime();
    }

    static void start(Player player, int slot) {
        ACTIVE.put(player, new ChargePose(player, slot));
    }

    static void clear() {
        ACTIVE.clear();
    }

    static void tick(Minecraft minecraft, long now) {
        if (ACTIVE.isEmpty())
            return;
        ACTIVE.forEach((player, pose) -> {
            if (player.isAlive() && now - pose.start < DURATION)
                WitheringChargeVisuals.trail(minecraft, player);
        });
        ACTIVE.entrySet().removeIf(entry -> !entry.getKey().isAlive() || now - entry.getValue().start >= DURATION);
    }

    private float amount(Player player) {
        if (!player.getItemInHand(hand).is(weapon) || (player == Minecraft.getInstance().player
                && hand == InteractionHand.MAIN_HAND && player.getInventory().selected != slot))
            return 0;
        float age = player.level().getGameTime() - start + Minecraft.getInstance().getFrameTime();
        float t = Mth.clamp(Math.min(age, (DURATION - age) / 3F), 0, 1);
        return t * t * (3 - 2 * t);
    }

    private boolean left(Player player) {
        return (player.getMainArm() == HumanoidArm.LEFT) != (hand == InteractionHand.OFF_HAND);
    }

    public static void extendArm(LivingEntity entity, ModelPart left, ModelPart right) {
        if (!(entity instanceof Player player))
            return;
        var pose = ACTIVE.get(player);
        if (pose == null)
            return;
        float t = pose.amount(player);
        ModelPart arm = pose.left(player) ? left : right;
        arm.xRot = Mth.lerp(t, arm.xRot, -1.22F + player.getXRot() * Mth.DEG_TO_RAD);
        arm.yRot *= 1 - t;
        arm.zRot *= 1 - t;
    }

    public static void transform(LivingEntity entity, ItemStack stack, ItemDisplayContext context, boolean left, PoseStack poses) {
        if (!(entity instanceof Player player))
            return;
        var pose = ACTIVE.get(player);
        if (pose == null || pose.left(player) != left || !stack.is(pose.weapon))
            return;
        float t = pose.amount(player);
        if (context.firstPerson()){
            float side = left ? -1 : 1;
            poses.translate(-side * 0.17F * t, 0.20F * t, 0.23F * t);
            poses.mulPose(Axis.YP.rotationDegrees(side * 16 * t));
            poses.mulPose(Axis.XP.rotationDegrees(-100 * t));
        }else if (context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND){
            // Pivot around the grip so extending the arm keeps the blade level.
            poses.translate(0, -0.08, 0.08);
            poses.mulPose(Axis.XP.rotationDegrees(-60 * t));
            poses.translate(0, 0.08, -0.08);
        }
    }
}
