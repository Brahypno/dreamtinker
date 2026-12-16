package org.brahypno.dreamtinker.tools.modifiers.traits.Compat.ars;

import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import org.brahypno.dreamtinker.network.DNetwork;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import net.minecraft.world.entity.player.Player;
import org.brahypno.dreamtinker.Dreamtinker;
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

import java.util.List;

import static org.brahypno.dreamtinker.config.DreamtinkerConfig.ArtsManaShieldBase;

public class NovaManaShield extends Modifier implements ModifyDamageModifierHook {
    private static final TinkerDataCapability.TinkerDataKey<SlotInChargeModule.SlotInCharge> SLOT_KEY =
            TinkerDataCapability.TinkerDataKey.of(Dreamtinker.getLocation("nova_mana_shield"));

    @Override
    protected void registerHooks(ModuleHookMap.@NotNull Builder hookBuilder) {
        hookBuilder.addHook(this, ModifierHooks.MODIFY_HURT);
        hookBuilder.addModule(new SlotInChargeModule(SLOT_KEY));
        super.registerHooks(hookBuilder);
    }

    @Override
    public float modifyDamageTaken(IToolStackView tool, ModifierEntry modifier, EquipmentContext context, EquipmentSlot slotType, DamageSource source, float amount, boolean isDirectDamage) {
        int level = SlotInChargeModule.getLevel(context.getTinkerData(), SLOT_KEY, slotType);
        if (level <= 0 || amount <= 0 || !(context.getEntity() instanceof Player player) || player.level().isClientSide)
            return amount;

        var pool = CapabilityRegistry.getMana(player).resolve().orElse(null);
        if (pool == null || pool.getMaxMana() <= 0 || pool.getCurrentMana() <= 0)
            return amount;

        double mana = pool.getCurrentMana();
        double strength = Math.sqrt(level / 12.0);
        double curve = Math.pow(mana / pool.getMaxMana(), 3);
        double cost = 0.8 + 0.6 * strength;
        float absorbed = (float) Math.min(mana / cost, amount * ArtsManaShieldBase.get() * strength * curve);
        float remaining = amount - absorbed;
        if (remaining >= amount)
            return amount;

        pool.setMana(Math.max(0, mana - absorbed * cost));
        if (pool.getCurrentMana() < mana){
            Vec3 origin = source.getSourcePosition();
            if (origin == null)
                origin = player.position().add(player.getLookAngle());
            int tier = absorbed < 1 ? 1 : absorbed < 3 ? 2 : 3;
            var packet = new S2CEntityLink(S2CEntityLink.Style.MANA_SHIELD, List.of(S2CEntityLink.Endpoint.fixed(origin)),
                                           S2CEntityLink.Endpoint.of(player), tier);
            DNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), packet);
        }
        return remaining;
    }
}
