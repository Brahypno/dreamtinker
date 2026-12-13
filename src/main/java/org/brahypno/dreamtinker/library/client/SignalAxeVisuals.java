package org.brahypno.dreamtinker.library.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.model.pipeline.VertexConsumerWrapper;
import org.brahypno.dreamtinker.tools.modifiers.traits.Combat.SignalAxe;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

public final class SignalAxeVisuals {
    private static final String START = SignalAxe.SIGNAL_START.toString();

    private SignalAxeVisuals() {}

    public static MultiBufferSource flash(MultiBufferSource buffer, ItemStack stack, ItemDisplayContext context) {
        if (!context.firstPerson() && context != ItemDisplayContext.THIRD_PERSON_LEFT_HAND && context != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)
            return buffer;
        var data = stack.getTagElement(ToolStack.TAG_PERSISTENT_MOD_DATA);
        if (data == null || !data.contains(START))
            return buffer;
        var mc = Minecraft.getInstance();
        if (mc.level == null)
            return buffer;
        float age = mc.level.getGameTime() - data.getLong(START) + mc.getFrameTime();
        if (age < 0 || age >= SignalAxe.WINDOW)
            return buffer;
        float strength = Mth.clamp(1 - age / 9, 0.48F, 1) * Math.min(1, (SignalAxe.WINDOW - age) / 3);
        return type -> new VertexConsumerWrapper(buffer.getBuffer(type)) {
            @Override
            public VertexConsumer uv2(int block, int sky) {
                return super.uv2(Math.max(block, Math.round(240 * strength)), sky);
            }

            @Override
            public VertexConsumer color(int red, int green, int blue, int alpha) {
                super.color(Math.round(Mth.lerp(strength, red, 125)), Math.round(Mth.lerp(strength, green, 255)),
                                   Math.round(Mth.lerp(strength, blue, 198)), alpha);
                return this;
            }
        };
    }
}
