package org.brahypno.dreamtinker.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.network.PacketDistributor;
import org.brahypno.dreamtinker.network.DNetwork;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import org.brahypno.dreamtinker.tools.DreamtinkerModifiers;
import org.brahypno.esotericismtinker.library.modifiers.modules.combat.SelfMobEffectModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.ModifierManager;

import java.util.List;

@Mixin(value = SelfMobEffectModule.class, remap = false)
public abstract class SelfMobEffectModuleMixin {
    // The shared module returns true once per transfer, even when several effects were copied.
    @Inject(method = "transferEffects", at = @At("RETURN"))
    private void dreamtinker$showDeepSleep(LivingEntity owner, LivingEntity recipient, CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValueZ() || !(recipient.level() instanceof ServerLevel level))
            return;
        var modifier = ModifierManager.getValue(DreamtinkerModifiers.Ids.deep_sleep_with_roar);
        if (modifier.getHook(ModifierHooks.MELEE_HIT) != (Object) this)
            return;
        var target = S2CEntityLink.Endpoint.of(recipient);
        var pos = target.position();
        DNetwork.CHANNEL.send(PacketDistributor.NEAR.with(() ->
                new PacketDistributor.TargetPoint(pos.x, pos.y, pos.z, 40, level.dimension())),
                new S2CEntityLink(S2CEntityLink.Style.DEEP_SLEEP, List.of(S2CEntityLink.Endpoint.of(owner)), target));
    }
}
