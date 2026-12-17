package org.brahypno.dreamtinker.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import org.brahypno.dreamtinker.network.DNetwork;
import org.brahypno.dreamtinker.network.S2CDinosaurShockwavePacket;
import org.brahypno.dreamtinker.tools.DreamtinkerModifiers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.tools.modules.armor.KnockbackCounterModule;

@Mixin(value = KnockbackCounterModule.class, remap = false)
public abstract class KnockbackCounterModuleMixin {
    @WrapOperation(method = "onAttacked", remap = false,
                   at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;knockback(DDD)V", remap = true))
    private void dreamtinker$rexRibsImpact(LivingEntity attacker, double strength, double x, double z,
                                           Operation<Void> original, @Local(argsOnly = true) ModifierEntry modifier) {
        Vec3 before = attacker.getDeltaMovement();
        original.call(attacker, strength, x, z);
        if (!DreamtinkerModifiers.Ids.rex_ribs.equals(modifier.getId()) || !(attacker.level() instanceof ServerLevel level)
            || before.equals(attacker.getDeltaMovement()))
            return;

        if (attacker.onGround()){
            DNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> attacker),
                                  new S2CDinosaurShockwavePacket(attacker.getX(), attacker.getY() + 0.06, attacker.getZ(),
                                                                 level.getBlockState(attacker.getOnPos()), 1, 0.7F));
        } else {
            level.sendParticles(ParticleTypes.CLOUD, attacker.getX(), attacker.getY(), attacker.getZ(), 6, 0.25, 0.1, 0.25, 0.04);
        }
    }
}
