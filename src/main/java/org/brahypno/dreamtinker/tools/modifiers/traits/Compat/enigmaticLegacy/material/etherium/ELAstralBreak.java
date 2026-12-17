package org.brahypno.dreamtinker.tools.modifiers.traits.Compat.enigmaticLegacy.material.etherium;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.brahypno.dreamtinker.utils.CompatUtils.EnigmaticLegacyCompat;
import org.jetbrains.annotations.NotNull;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.mining.BlockBreakModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolHarvestContext;
import slimeknights.tconstruct.library.tools.helper.ToolHarvestLogic;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import java.util.function.BiConsumer;

public class ELAstralBreak extends Modifier implements BlockBreakModifierHook {
    @Override
    protected void registerHooks(ModuleHookMap.@NotNull Builder hookBuilder) {
        hookBuilder.addHook(this, ModifierHooks.BLOCK_BREAK);
        super.registerHooks(hookBuilder);
    }

    @Override
    public void afterBlockBreak(IToolStackView tool, ModifierEntry modifier, ToolHarvestContext context) {
        var player = context.getPlayer();
        if (context.isAOE() || context.isProjectile() || player == null)
            return;

        var level = context.getWorld();
        BlockPos origin = context.getPos();
        EnigmaticLegacyCompat.spawnFlameParticles(level, origin);
        if (!context.canHarvest() || !EnigmaticLegacyCompat.astralAreaEnabled(player))
            return;
        ItemStack stack = player.getMainHandItem();
        int width = EnigmaticLegacyCompat.astralBreakerMiningRadius();
        if (width < 0 || stack.isEmpty())
            return;
        EnigmaticLegacyCompat.harvestAstralArea(player, stack, context.getState(), origin, context.getSideHit(),
                                               width + EnigmaticLegacyCompat.etheriumAOEBoost(player),
                                               EnigmaticLegacyCompat.astralBreakerMiningDepth(), new AstralHarvest(tool, stack, context));
    }

    public record AstralHarvest(IToolStackView tool, ItemStack stack, ToolHarvestContext context) implements BiConsumer<BlockPos, BlockState> {
        @Override
        public void accept(BlockPos pos, BlockState state) {
            if (tool.isBroken() || context.getLiving().getMainHandItem() != stack)
                return;
            var extra = context.forPosition(pos, state);
            var level = context.getWorld();
            if (extra.canHarvest() && ToolHarvestLogic.breakExtraBlock(tool, stack, extra) && !level.getBlockState(pos).equals(state))
                EnigmaticLegacyCompat.spawnFlameParticles(level, pos);
        }
    }
}
