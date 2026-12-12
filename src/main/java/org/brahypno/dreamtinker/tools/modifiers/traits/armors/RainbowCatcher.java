package org.brahypno.dreamtinker.tools.modifiers.traits.armors;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.PacketDistributor;
import org.brahypno.dreamtinker.Dreamtinker;
import org.brahypno.dreamtinker.common.DreamtinkerDamageTypes;
import org.brahypno.dreamtinker.network.DNetwork;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import org.brahypno.esotericismtinker.utils.ETModifierCheck;
import org.jetbrains.annotations.NotNull;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.armor.DamageBlockModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.behavior.AttributesModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.display.TooltipModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InventoryTickModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.shared.TinkerAttributes;

import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;

import static net.minecraft.nbt.Tag.TAG_FLOAT;
import static net.minecraft.tags.DamageTypeTags.ALWAYS_HURTS_ENDER_DRAGONS;

public class RainbowCatcher extends Modifier implements InventoryTickModifierHook, AttributesModifierHook, DamageBlockModifierHook, TooltipModifierHook {
    private final ResourceLocation TAG_IN_RAIN = Dreamtinker.getLocation("rainbow_catcher");
    private final ResourceLocation TAG_RAIN_BLOCK = Dreamtinker.getLocation("rainbow_catcher_blocker");

    @Override
    protected void registerHooks(ModuleHookMap.@NotNull Builder hookBuilder) {
        hookBuilder.addHook(this, ModifierHooks.INVENTORY_TICK, ModifierHooks.ATTRIBUTES, ModifierHooks.DAMAGE_BLOCK, ModifierHooks.TOOLTIP);
        super.registerHooks(hookBuilder);
    }

    @Override
    public void onInventoryTick(IToolStackView tool, ModifierEntry modifier, Level world, LivingEntity holder, int itemSlot, boolean isSelected, boolean isCorrectSlot, ItemStack stack) {
        if (world.isClientSide)
            return;
        ModDataNBT stat = tool.getPersistentData();
        boolean cur = holder.isInWaterOrRain() && !holder.isInWater();
        boolean prev = stat.contains(TAG_IN_RAIN) && stat.getBoolean(TAG_IN_RAIN);
        float blocked_dmg = stat.getFloat(TAG_RAIN_BLOCK);
        if (0 < blocked_dmg) {
            // Body/Curios scanning matters only while delayed damage actually exists.
            boolean early_check =
                    (!isSelected && !isCorrectSlot) && ETModifierCheck.ModifierInBody(holder, this.getId());//unequipped but still have ability to block damage.
            if (cur != prev && !cur || (!isSelected && !isCorrectSlot)){
                holder.hurt(DreamtinkerDamageTypes.source(holder.level().registryAccess(), DreamtinkerDamageTypes.rain_bow, null, null),
                            Math.min(Integer.MAX_VALUE, blocked_dmg * (early_check ? 1 : 3)));
                stat.remove(TAG_RAIN_BLOCK);
                playFilm(holder, blocked_dmg, S2CEntityLink.Style.RAINBOW_SETTLE);
            }
        }
        if (cur != prev)
            stat.putBoolean(TAG_IN_RAIN, cur);
    }

    @Override
    public void addAttributes(IToolStackView tool, ModifierEntry modifier, EquipmentSlot slot, BiConsumer<Attribute, AttributeModifier> consumer) {
        if (!tool.isBroken() && tool.getPersistentData().getBoolean(TAG_IN_RAIN)){
            Attribute attribute = TinkerAttributes.JUMP_COUNT.get();
            consumer.accept(attribute,
                            new AttributeModifier(UUID.nameUUIDFromBytes((slot.getName() + "." + getId() + "." + attribute.getDescriptionId()).getBytes()),
                                                  this.getTranslationKey(),
                                                  modifier.getLevel() * 2,
                                                  AttributeModifier.Operation.ADDITION));
        }
    }

    @Override
    public boolean isDamageBlocked(IToolStackView tool, ModifierEntry modifier, EquipmentContext context, EquipmentSlot slotType, DamageSource source, float amount) {
        if (!tool.isBroken() && context.getEntity().isInWaterOrRain() && !context.getEntity().isInWater() && !source.is(ALWAYS_HURTS_ENDER_DRAGONS)){
            float already = tool.getPersistentData().getFloat(TAG_RAIN_BLOCK);
            float debt = Math.min(Integer.MAX_VALUE, already + amount);
            tool.getPersistentData().putFloat(TAG_RAIN_BLOCK, debt);
            if (debt > already)
                playFilm(context.getEntity(), debt, S2CEntityLink.Style.RAINBOW_BLOCK);
            return true;
        }
        return false;
    }

    private static void playFilm(LivingEntity wearer, float debt, S2CEntityLink.Style style) {
        if (!(wearer.level() instanceof ServerLevel level))
            return;
        var anchor = S2CEntityLink.Endpoint.of(wearer);
        var point = anchor.position();
        // Both styles use the endpoint height offset to carry the normalized film load.
        double load = Mth.clamp(Math.sqrt(debt / 18) * 0.85, 0, 1);
        var message = new S2CEntityLink(style, List.of(anchor), S2CEntityLink.Endpoint.fixed(point.add(0, load, 0)));
        DNetwork.CHANNEL.send(PacketDistributor.NEAR.with(
                () -> new PacketDistributor.TargetPoint(point.x, point.y, point.z, 40, level.dimension())), message);
    }

    @Override
    public void addTooltip(IToolStackView tool, @NotNull ModifierEntry modifier, @javax.annotation.Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag) {
        if (tooltipKey.isShiftOrUnknown()){
            ModDataNBT nbt = tool.getPersistentData();
            if (nbt.contains(TAG_RAIN_BLOCK, TAG_FLOAT)){
                int count = nbt.getInt(TAG_RAIN_BLOCK);
                tooltip.add(Component.translatable("modifier.dreamtinker.tooltip.rainbow_catcher").append(String.valueOf(count))
                                     .withStyle(this.getDisplayName().getStyle()));
            }
        }
    }


}
