package org.brahypno.dreamtinker.mixin.compat.enigmaticlegacy;

import com.aizistral.enigmaticlegacy.helpers.AOEMiningHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.brahypno.dreamtinker.tools.modifiers.traits.Compat.enigmaticLegacy.material.etherium.ELAstralBreak;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

@Mixin(value = AOEMiningHelper.class, remap = false)
public abstract class AOEMiningHelperMixin {
    // Keep EL's selection, but let Tinkers handle protection, drops and durability for our tools.
    @Inject(method = "attemptBreak", cancellable = true, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;destroyBlock(Lnet/minecraft/core/BlockPos;Z)Z", remap = true))
    private static void dreamtinker$harvestAstralBlock(Level level, BlockPos pos, Player player, Set<Block> blocks,
                                                       Predicate<BlockState> filter, int fortune, int silk, boolean checkTool,
                                                       ItemStack stack, BiConsumer<BlockPos, BlockState> callback, CallbackInfo ci) {
        if (callback instanceof ELAstralBreak.AstralHarvest harvest){
            ci.cancel();
            harvest.accept(pos, level.getBlockState(pos));
        }
    }
}
