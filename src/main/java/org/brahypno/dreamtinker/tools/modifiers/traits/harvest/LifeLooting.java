package org.brahypno.dreamtinker.tools.modifiers.traits.harvest;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import org.jetbrains.annotations.NotNull;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.ArmorLootingModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.LootingModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.mining.HarvestEnchantmentsModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.context.LootingContext;
import slimeknights.tconstruct.library.tools.context.ToolHarvestContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.brahypno.dreamtinker.config.DreamtinkerConfig.LifeLootingBonus;

public class LifeLooting extends Modifier implements LootingModifierHook, ArmorLootingModifierHook, HarvestEnchantmentsModifierHook {
    @Override
    protected void registerHooks(ModuleHookMap.@NotNull Builder hookBuilder) {
        hookBuilder.addHook(this, ModifierHooks.WEAPON_LOOTING, ModifierHooks.ARMOR_LOOTING, ModifierHooks.HARVEST_ENCHANTMENTS);
    }

    @Override
    public void updateHarvestEnchantments(IToolStackView tool, ModifierEntry modifier, ToolHarvestContext context, EquipmentContext equipment, EquipmentSlot slot, Map<Enchantment, Integer> map) {
        int cur = map.getOrDefault(Enchantments.BLOCK_FORTUNE, 0);
        int next = life_looting_bonus(context.getLiving(), cur);
        if (next > 0)
            map.put(Enchantments.BLOCK_FORTUNE, next);
        else
            map.remove(Enchantments.BLOCK_FORTUNE);
    }

    @Override
    public int updateLooting(IToolStackView iToolStackView, ModifierEntry modifierEntry, LootingContext lootingContext, int i) {
        return life_looting_bonus(lootingContext.getHolder(), i);
    }

    @Override
    public int updateArmorLooting(IToolStackView iToolStackView, ModifierEntry modifierEntry, LootingContext lootingContext, EquipmentContext equipmentContext, EquipmentSlot equipmentSlot, int i) {
        return life_looting_bonus(lootingContext.getHolder(), i);
    }

    private int life_looting_bonus(LivingEntity entity, int i) {
        i += (int) ((20 - entity.getMaxHealth()) * LifeLootingBonus.get());
        return Math.max(0, i);
    }

    @Override
    public @NotNull List<Component> getDescriptionList(int level) {
        return Arrays.asList(Component.translatable(this.getTranslationKey() + ".flavor").withStyle(ChatFormatting.ITALIC),
                             Component.translatable(this.getTranslationKey() + ".description", LifeLootingBonus.get().floatValue())
                                      .withStyle(ChatFormatting.GRAY));
    }

    public @NotNull Component getDisplayName(int level) {
        return this.isNoLevels() ? super.getDisplayName() : super.getDisplayName(level);
    }

    public boolean isNoLevels() {return true;}
}
