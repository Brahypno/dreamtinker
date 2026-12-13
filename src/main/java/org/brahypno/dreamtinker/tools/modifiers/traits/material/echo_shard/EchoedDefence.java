package org.brahypno.dreamtinker.tools.modifiers.traits.material.echo_shard;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import org.brahypno.dreamtinker.network.DNetwork;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.armor.DamageBlockModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import java.util.List;

import static org.brahypno.dreamtinker.config.DreamtinkerCachedConfig.EchoDefenceRange;
import static org.brahypno.dreamtinker.config.DreamtinkerCachedConfig.EchoDefenceSpeed;

public class EchoedDefence extends Modifier implements DamageBlockModifierHook {
    public static final String BOUNCE_TAG = "redirect_bounce_count";

    @Override
    public boolean isDamageBlocked(IToolStackView tool, ModifierEntry modifier, EquipmentContext context, EquipmentSlot slotType, DamageSource source, float amount) {

        // 检查是否是弹射物
        if (!(source.getDirectEntity() instanceof Projectile projectile))
            return false;
        CompoundTag tag = projectile.getPersistentData();
        int currentBounce = tag.getInt(BOUNCE_TAG);
        int maxBounce = modifier.getLevel();

        if (currentBounce >= maxBounce)
            return false;

        // 增加反弹次数
        tag.putInt(BOUNCE_TAG, currentBounce + 1);

        List<LivingEntity> nearby = context.getEntity().level()
                                           .getEntitiesOfClass(LivingEntity.class, projectile.getBoundingBox().inflate(EchoDefenceRange.get()),
                                                               LivingEntity::isAlive);

        if (!nearby.isEmpty()){
            LivingEntity newTarget = nearby.get(context.getEntity().level().getRandom().nextInt(nearby.size()));

            final double ARROW_SPEED = EchoDefenceSpeed.get();
            Vec3 dest;
            if (newTarget == context.getEntity()){
                double maxOffset = Math.min(currentBounce * 0.5, 3.0);
                double xOffset = (projectile.level().random.nextDouble() - 0.5) * 4 * maxOffset;
                double zOffset = (projectile.level().random.nextDouble() - 0.5) * 4 * maxOffset;

                dest = new Vec3(newTarget.getEyePosition().x + xOffset, newTarget.getEyePosition().y + 10, newTarget.getEyePosition().z + zOffset);
                projectile.setNoGravity(false);
            }else {
                dest = newTarget.getEyePosition();
                projectile.setNoGravity(true);
            }
            Vec3 newMotion = projectile.position().subtract(dest).normalize().scale(ARROW_SPEED);
            if (projectile instanceof AbstractArrow arrow && arrow.level() instanceof ServerLevel level)
                showRebound(level, arrow);
            projectile.setDeltaMovement(newMotion);

            projectile.lookAt(EntityAnchorArgument.Anchor.EYES, newTarget.getEyePosition());
        }

        context.getEntity().level().playSound(null, context.getEntity().blockPosition(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 1f, 1f);

        return true;
    }


    private static void showRebound(ServerLevel level, AbstractArrow arrow) {
        var server = level.getServer();
        Vec3 origin = arrow.position();
        Vec3 incoming = arrow.getDeltaMovement().normalize();
        // Vanilla reverses and damps the arrow after a blocked hit. Read its settled velocity.
        server.tell(new TickTask(server.getTickCount(), () -> {
            if (!arrow.isAlive() || arrow.level() != level)
                return;
            Vec3 outgoing = arrow.getDeltaMovement().normalize();
            if (outgoing.lengthSqr() == 0 || outgoing.dot(incoming) > 0.9999)
                return;
            var packet = new S2CEntityLink(S2CEntityLink.Style.ECHO_DEFENCE, List.of(S2CEntityLink.Endpoint.fixed(origin)),
                                           S2CEntityLink.Endpoint.fixed(origin.add(outgoing)));
            DNetwork.CHANNEL.send(PacketDistributor.NEAR.with(() ->
                    new PacketDistributor.TargetPoint(origin.x, origin.y, origin.z, 32, level.dimension())), packet);
        }));
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        hookBuilder.addHook(this, ModifierHooks.DAMAGE_BLOCK);
        super.registerHooks(hookBuilder);
    }
}
