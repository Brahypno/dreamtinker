package org.brahypno.dreamtinker.tools.modifiers.traits.material.nigrescence_antimony;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraftforge.network.PacketDistributor;
import org.brahypno.dreamtinker.Dreamtinker;
import org.brahypno.dreamtinker.network.DNetwork;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import org.jetbrains.annotations.NotNull;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.armor.ModifyDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.modules.technical.SlotInChargeModule;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.capability.TinkerDataCapability;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import java.util.Arrays;
import java.util.List;

import static org.brahypno.dreamtinker.config.DreamtinkerConfig.OuroboricHourglassMultiply;

public class ouroboric_hourglass extends Modifier implements ModifyDamageModifierHook {
    private static final TinkerDataCapability.TinkerDataKey<SlotInChargeModule.SlotInCharge> SLOT_KEY =
            TinkerDataCapability.TinkerDataKey.of(Dreamtinker.getLocation("ouroboric_hourglass"));

    @Override
    protected void registerHooks(ModuleHookMap.@NotNull Builder hookBuilder) {
        hookBuilder.addHook(this, ModifierHooks.MODIFY_HURT);
        hookBuilder.addModule(new SlotInChargeModule(SLOT_KEY));
        super.registerHooks(hookBuilder);
    }

    @Override
    public float modifyDamageTaken(IToolStackView tool, ModifierEntry modifier, EquipmentContext context, EquipmentSlot slotType, DamageSource source, float amount, boolean isDirectDamage) {
        int level = SlotInChargeModule.getLevel(context.getTinkerData(), SLOT_KEY, slotType);
        var wearer = context.getEntity();
        float maxHealth = wearer.getMaxHealth();
        if (level <= 0 || amount <= 0 || !Float.isFinite(amount) || maxHealth <= 0 || !Float.isFinite(maxHealth))
            return amount;

        // The configured threshold can be zero. The log branch must start at or above max health.
        double threshold = Math.max(1.0, OuroboricHourglassMultiply.get());
        float damage = amount;
        for (int i = 0; i < level; i++){
            // Each level selects its branch from the previous level's result.
            float next = applyLevel(damage, maxHealth, threshold);
            if (next == damage)
                break;
            damage = next;
        }
        if (!wearer.level().isClientSide && damage != amount){
            var style = damage > amount ? S2CEntityLink.Style.HOURGLASS_AMPLIFY
                        : amount > threshold * maxHealth ? S2CEntityLink.Style.HOURGLASS_LOG : S2CEntityLink.Style.HOURGLASS_REDUCE;
            var center = S2CEntityLink.Endpoint.of(wearer);
            DNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> wearer),
                                  new S2CEntityLink(style, List.of(center), center));
        }
        return damage;
    }

    private static float applyLevel(float damage, float maxHealth, double threshold) {
        double ratio = (double) damage / maxHealth;
        if (damage <= maxHealth)
            return (float) (maxHealth * Math.pow(ratio, 0.8f));
        if (damage <= threshold * maxHealth)
            return (float) (maxHealth + (damage - maxHealth) * Math.log(ratio) / (threshold - 1));
        return (float) Math.log(damage / (threshold * maxHealth));
    }

    public boolean isNoLevels() {return false;}

    @Override
    public @NotNull List<Component> getDescriptionList(int level) {
        return Arrays.asList(Component.translatable(this.getTranslationKey() + ".flavor").withStyle(ChatFormatting.ITALIC),
                             Component.translatable(this.getTranslationKey() + ".description", OuroboricHourglassMultiply.get().floatValue() * 100)
                                      .withStyle(ChatFormatting.GRAY));
    }

    public int getPriority() {
        return 10 * DEFAULT_PRIORITY;
    }
}
