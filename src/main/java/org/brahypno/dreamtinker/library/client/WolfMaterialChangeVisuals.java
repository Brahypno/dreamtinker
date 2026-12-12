package org.brahypno.dreamtinker.library.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.model.pipeline.VertexConsumerWrapper;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.brahypno.dreamtinker.Dreamtinker;

import java.util.HashMap;
import java.util.Map;

@Mod.EventBusSubscriber(modid = Dreamtinker.MODID, value = Dist.CLIENT)
public final class WolfMaterialChangeVisuals {
    private static final int DURATION = 26;
    private static final int DARK_TICKS = 7;
    private static final Map<Integer, MaterialChange> ACTIVE = new HashMap<>();
    private static LocalPlayer owner;

    private WolfMaterialChangeVisuals() {}

    public static void play(int entityId, int slot) {
        LocalPlayer player = Minecraft.getInstance().player;
        updateOwner(player);
        if (player == null || player.getId() != entityId || slot < 0 || slot >= player.getInventory().getContainerSize())
            return;
        var stack = player.getInventory().getItem(slot);
        if (!stack.isEmpty())
            ACTIVE.put(slot, new MaterialChange(stack.getItem(), player.level().getGameTime()));
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END)
            return;
        LocalPlayer player = Minecraft.getInstance().player;
        updateOwner(player);
        if (player != null && !ACTIVE.isEmpty()){
            long now = player.level().getGameTime();
            ACTIVE.entrySet().removeIf(entry -> now - entry.getValue().start() >= DURATION
                                                || !player.getInventory().getItem(entry.getKey()).is(entry.getValue().item()));
        }
    }

    public static MultiBufferSource tintTool(MultiBufferSource buffer, ItemStack stack, ItemDisplayContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (ACTIVE.isEmpty() || mc.player != owner || context == ItemDisplayContext.GROUND || context == ItemDisplayContext.FIXED)
            return buffer;
        for (var entry : ACTIVE.entrySet()){
            MaterialChange change = entry.getValue();
            if (owner.getInventory().getItem(entry.getKey()) == stack && stack.is(change.item())){
                float age = owner.level().getGameTime() - change.start() + mc.getFrameTime();
                if (age >= 0 && age < DURATION)
                    return tintBuffer(buffer, age);
                break;
            }
        }
        return buffer;
    }

    private static void updateOwner(LocalPlayer player) {
        if (owner != player){
            ACTIVE.clear();
            owner = player;
        }
    }

    private static MultiBufferSource tintBuffer(MultiBufferSource buffer, float age) {
        float reveal = Mth.clamp((age - DARK_TICKS) / (DURATION - DARK_TICKS), 0, 1);
        float tint = Mth.lerp(reveal * reveal, 0.025F, 1F);
        return type -> new VertexConsumerWrapper(buffer.getBuffer(type)) {
            @Override
            public VertexConsumer color(int red, int green, int blue, int alpha) {
                return super.color(Math.round(red * tint), Math.round(green * tint), Math.round(blue * tint), alpha);
            }
        };
    }

    private record MaterialChange(Item item, long start) {}
}
