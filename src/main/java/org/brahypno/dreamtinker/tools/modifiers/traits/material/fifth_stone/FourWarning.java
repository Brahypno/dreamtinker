package org.brahypno.dreamtinker.tools.modifiers.traits.material.fifth_stone;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import org.brahypno.dreamtinker.common.DreamtinkerCommon;
import org.brahypno.esotericismtinker.library.modifiers.EsotericismTinkerHook;
import org.brahypno.esotericismtinker.library.modifiers.hook.ProjectileHurtHook;
import org.jetbrains.annotations.NotNull;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

import static org.brahypno.dreamtinker.config.DreamtinkerCachedConfig.FirthMark;

public class FourWarning extends NoLevelsModifier implements ProjectileHurtHook {
    private static final String MARK_TAG = "dt_fifth_mark";
    private final Map<DamageSource, PendingHit> pending = new WeakHashMap<>();

    private record PendingHit(int targetId, float absorption) {}

    public FourWarning() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, this::confirmHit);
    }

    @Override
    protected void registerHooks(ModuleHookMap.@NotNull Builder hookBuilder) {
        hookBuilder.addHook(this, EsotericismTinkerHook.PROJECTILE_HURT);
        super.registerHooks(hookBuilder);
    }

    @Override
    public float modifyProjectileHurt(
            ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier, Projectile projectile,
            DamageSource source, @Nullable LivingEntity attacker, LivingEntity target, float amount) {
        if (target.level().isClientSide)
            return amount;
        int times = (target.getPersistentData().getInt(MARK_TAG) + 1) % 5;
        float ratio = FirthMark.get().floatValue();
        // Warnings advance on contact. Only the fifth shot waits for confirmed damage.
        if (times != 0){
            target.getPersistentData().putInt(MARK_TAG, times);
            return amount * (1 - ratio);
        }
        pending.put(source, new PendingHit(target.getId(), target.getAbsorptionAmount()));
        return amount * (1 + ratio * 5);
    }

    private void confirmHit(LivingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (!(target.level() instanceof ServerLevel level) || pending.isEmpty())
            return;
        PendingHit hit = pending.remove(event.getSource());
        if (hit == null || hit.targetId() != target.getId() || event.isCanceled() ||
            (event.getAmount() <= 0 && target.getAbsorptionAmount() >= hit.absorption()))
            return;
        target.getPersistentData().remove(MARK_TAG);
        if (!(event.getSource().getDirectEntity() instanceof Projectile projectile))
            return;

        Vec3 start = projectile.position();
        Vec3 motion = projectile.getDeltaMovement();
        var box = target.getBoundingBox();
        Vec3 contact = box.clip(start, start.add(motion)).orElseGet(() ->
                box.getCenter().subtract(motion.normalize().scale(target.getBbWidth() * 0.5)));
        var chips = new ItemParticleOption(ParticleTypes.ITEM, DreamtinkerCommon.fifth_stone.get().getDefaultInstance());
        level.sendParticles(chips, contact.x, contact.y, contact.z, 26, 0.11, 0.11, 0.11, 0.18);
    }
}
