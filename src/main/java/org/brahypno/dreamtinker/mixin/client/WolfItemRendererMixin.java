package org.brahypno.dreamtinker.mixin.client;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.brahypno.dreamtinker.library.client.SignalAxeVisuals;
import org.brahypno.dreamtinker.library.client.WolfMaterialChangeVisuals;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ItemRenderer.class)
public class WolfItemRendererMixin {
    @ModifyVariable(method = "render", at = @At("HEAD"), argsOnly = true)
    private MultiBufferSource dreamtinker$tintMaterialChange(MultiBufferSource buffer, ItemStack stack, ItemDisplayContext context) {
        return SignalAxeVisuals.flash(WolfMaterialChangeVisuals.tintTool(buffer, stack, context), stack, context);
    }
}
