package org.brahypno.dreamtinker.tools.modifiers.events;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import org.brahypno.dreamtinker.Dreamtinker;
import org.brahypno.dreamtinker.network.DNetwork;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import org.brahypno.dreamtinker.tools.DreamtinkerModifiers;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import java.util.List;

@Mod.EventBusSubscriber(modid = Dreamtinker.MODID)
public final class WildenChargeEvents {
    private WildenChargeEvents() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        var source = event.getSource();
        if (event.getAmount() <= 0 || !source.is(DamageTypes.PLAYER_ATTACK)
            || !(source.getDirectEntity() instanceof ServerPlayer player) || !player.isSprinting() || !player.getMainHandItem().isEmpty())
            return;
        var chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (!chest.is(TinkerTags.Items.UNARMED))
            return;
        var tool = ToolStack.from(chest);
        if (tool.isBroken() || tool.getModifierLevel(DreamtinkerModifiers.Ids.wilden_charge) == 0)
            return;

        Vec3 from = player.getEyePosition();
        var box = event.getEntity().getBoundingBox();
        Vec3 contact = box.clip(from, box.getCenter()).orElse(box.getCenter());
        var packet = new S2CEntityLink(S2CEntityLink.Style.WILDEN_CHARGE, List.of(S2CEntityLink.Endpoint.fixed(from)),
                                       S2CEntityLink.Endpoint.fixed(contact));
        DNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), packet);
    }
}
