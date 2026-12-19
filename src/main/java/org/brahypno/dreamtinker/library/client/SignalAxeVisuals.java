package org.brahypno.dreamtinker.library.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.model.pipeline.VertexConsumerWrapper;
import org.brahypno.dreamtinker.tools.modifiers.traits.Combat.SignalAxe;
import org.brahypno.dreamtinker.tools.modifiers.tools.narcissus_wing.SplendourHeart;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

public final class SignalAxeVisuals {
    private static final String START = SignalAxe.SIGNAL_START.toString();
    private static final String SPLENDOUR = SplendourHeart.FLASH_START.toString();

    private SignalAxeVisuals() {}

    public static MultiBufferSource flash(MultiBufferSource buffer, ItemStack stack, ItemDisplayContext context) {
        boolean held = context.firstPerson() || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        if (!held && context != ItemDisplayContext.GUI)
            return buffer;
        var data = stack.getTagElement(ToolStack.TAG_PERSISTENT_MOD_DATA);
        if (data == null || (!data.contains(SPLENDOUR) && !(held && data.contains(START))))
            return buffer;
        var mc = Minecraft.getInstance();
        if (mc.level == null)
            return buffer;
        long now = mc.level.getGameTime();
        if (data.contains(SPLENDOUR)){
            float age = now - data.getLong(SPLENDOUR) + mc.getFrameTime();
            if (age >= 0 && age < 20){
                float strength = Math.min(1, age / 3) * Math.min(1, (20 - age) / 13);
                return tint(buffer, strength, 255, Math.round(235 - age * 4), Math.round(156 - age * 7));
            }
        }
        if (!held || !data.contains(START))
            return buffer;
        float age = now - data.getLong(START) + mc.getFrameTime();
        if (age < 0 || age >= SignalAxe.WINDOW)
            return buffer;
        float strength = Mth.clamp(1 - age / 9, 0.48F, 1) * Math.min(1, (SignalAxe.WINDOW - age) / 3);
        return tint(buffer, strength, 125, 255, 198);
    }

    private static MultiBufferSource tint(MultiBufferSource buffer, float strength, int r, int g, int b) {
        return type -> new VertexConsumerWrapper(buffer.getBuffer(type)) {
            @Override
            public VertexConsumer uv2(int block, int sky) {
                return super.uv2(Math.max(block, Math.round(240 * strength)), sky);
            }

            @Override
            public VertexConsumer color(int red, int green, int blue, int alpha) {
                super.color(Math.round(Mth.lerp(strength, red, r)), Math.round(Mth.lerp(strength, green, g)),
                            Math.round(Mth.lerp(strength, blue, b)), alpha);
                return this;
            }
        };
    }
}
