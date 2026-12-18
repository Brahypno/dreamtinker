package org.brahypno.dreamtinker.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;
import org.brahypno.dreamtinker.network.DNetwork;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import org.brahypno.dreamtinker.tools.DreamtinkerModifiers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.modules.combat.MobEffectModule;

import java.util.List;

@Mixin(value = MobEffectModule.ModifierMobEffect.class, remap = false)
public abstract class CrystalShatterMixin {
    @Shadow public abstract MobEffect effect();

    @WrapMethod(method = "applyEffect(Lnet/minecraft/world/entity/LivingEntity;Lslimeknights/tconstruct/library/modifiers/ModifierEntry;Lnet/minecraft/world/entity/Entity;)V")
    private void dreamtinker$showShatter(LivingEntity target, ModifierEntry modifier, Entity source, Operation<Void> original) {
        if (target == null || target.level().isClientSide || !DreamtinkerModifiers.Ids.crystal_shatter.equals(modifier.getId())){
            original.call(target, modifier, source);
            return;
        }
        // The effect instance may be updated in place. A duration refresh alone is not a new fracture.
        var previous = target.getEffect(effect());
        int amplifier = previous == null ? -1 : previous.getAmplifier();
        original.call(target, modifier, source);
        var current = target.getEffect(effect());
        if (current == null || current.getAmplifier() <= amplifier)
            return;

        var id = ForgeRegistries.MOB_EFFECTS.getKey(effect());
        if (id == null || !id.getNamespace().equals("aquamirae"))
            return;
        var style = switch (id.getPath()) {
            case "armor_shatter" -> S2CEntityLink.Style.ARMOR_SHATTER;
            case "health_shatter" -> S2CEntityLink.Style.HEALTH_SHATTER;
            default -> null;
        };
        if (style == null)
            return;
        var point = S2CEntityLink.Endpoint.of(target);
        var facing = source == null ? point : S2CEntityLink.Endpoint.fixed(source.getEyePosition());
        DNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> target),
                              new S2CEntityLink(style, List.of(point), facing));
    }
}
