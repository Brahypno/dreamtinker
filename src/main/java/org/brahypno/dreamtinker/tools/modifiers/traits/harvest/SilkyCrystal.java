package org.brahypno.dreamtinker.tools.modifiers.traits.harvest;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.brahypno.dreamtinker.library.LootModifier.BlockLootEmptiness;
import org.jetbrains.annotations.NotNull;
import slimeknights.mantle.data.predicate.IJsonPredicate;
import slimeknights.mantle.data.predicate.item.ItemPredicate;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.behavior.ProcessLootModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.modifiers.modules.build.EnchantmentModule;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import java.util.List;

import static slimeknights.tconstruct.common.TinkerTags.Items.HARVEST;
import static slimeknights.tconstruct.common.TinkerTags.Items.WORN_ARMOR;
import static slimeknights.tconstruct.library.tools.definition.ModifiableArmorMaterial.ARMOR_SLOTS;

public class SilkyCrystal extends NoLevelsModifier implements ProcessLootModifierHook {
    private static final IJsonPredicate<Item> harvest = ItemPredicate.tag(HARVEST);
    private static final IJsonPredicate<Item> armor = ItemPredicate.tag(WORN_ARMOR);

    @Override
    protected void registerHooks(ModuleHookMap.@NotNull Builder hookBuilder) {
        hookBuilder.addModule(EnchantmentModule.builder(Enchantments.SILK_TOUCH).toolItem(harvest).constant());
        hookBuilder.addModule(EnchantmentModule.builder(Enchantments.SILK_TOUCH).toolItem(armor).armorHarvest(ARMOR_SLOTS));
        hookBuilder.addHook(this, ModifierHooks.PROCESS_LOOT);
        super.registerHooks(hookBuilder);
    }

    @Override
    public int getPriority() {
        return Integer.MAX_VALUE;
    }

    @Override
    public void processLoot(IToolStackView tool, ModifierEntry modifier, List<ItemStack> drops, LootContext context) {
        BlockState state = context.getParamOrNull(LootContextParams.BLOCK_STATE);
        if (state == null || state.hasBlockEntity() || context.hasParam(LootContextParams.BLOCK_ENTITY)
            || context.hasParam(LootContextParams.EXPLOSION_RADIUS) || !context.hasParam(LootContextParams.TOOL)) {
            return;
        }

        ResourceLocation lootTable = state.getBlock().getLootTable();
        if (!lootTable.equals(context.getQueriedLootTableId())) {
            return;
        }

        Item blockItem = state.getBlock().asItem();
        if (blockItem == Items.AIR || drops.stream().anyMatch(drop -> drop.is(blockItem))) {
            return;
        }

        // A collector may have emptied the list or shrunk every stack to zero.
        // Only provide a fallback if the original table could not have produced any stacks.
        if (drops.stream().allMatch(ItemStack::isEmpty)
            && !BlockLootEmptiness.isGuaranteedEmpty(context.getResolver().getLootTable(lootTable), context)) {
            return;
        }

        drops.clear();
        drops.add(new ItemStack(blockItem));
    }
}
