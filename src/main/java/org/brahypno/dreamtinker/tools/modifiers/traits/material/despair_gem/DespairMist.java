package org.brahypno.dreamtinker.tools.modifiers.traits.material.despair_gem;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import org.brahypno.dreamtinker.Dreamtinker;
import org.brahypno.dreamtinker.DreamtinkerModule;
import org.brahypno.esotericismtinker.library.modifiers.EsotericismTinkerHook;
import org.brahypno.esotericismtinker.library.modifiers.hook.LeftClickHook;
import org.jetbrains.annotations.NotNull;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.modules.build.RarityModule;
import slimeknights.tconstruct.library.modifiers.modules.build.VolatileFlagModule;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.IndestructibleItemEntity;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.helper.ToolAttackUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.brahypno.dreamtinker.tools.modifiers.traits.material.lupus_antimony.TheWolfWonder.filterMobEffects;

public class DespairMist extends Modifier implements LeftClickHook {
    private final ResourceLocation TAG_MIST = Dreamtinker.getLocation("despair_mist");

    @Override
    protected void registerHooks(ModuleHookMap.@NotNull Builder hookBuilder) {
        hookBuilder.addHook(this, EsotericismTinkerHook.LEFT_CLICK);
        hookBuilder.addModule(new VolatileFlagModule(IndestructibleItemEntity.INDESTRUCTIBLE_ENTITY));
        hookBuilder.addModule(new RarityModule(Rarity.EPIC));
        super.registerHooks(hookBuilder);
    }

    @Override
    public int getPriority() {
        return 1000;
    }

    public boolean isNoLevels() {return false;}

    public void onLeftClickEmpty(IToolStackView tool, ModifierEntry entry, Player player, Level level, EquipmentSlot equipmentSlot) {
        if (!level.isClientSide)
            InfectDespair(tool, player, entry.getLevel());
    }

    public void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event, IToolStackView tool, ModifierEntry entry, Player player, Level level, EquipmentSlot equipmentSlot, BlockState state, BlockPos pos) {
        if (!level.isClientSide)
            InfectDespair(tool, player, entry.getLevel());
    }

    public void onLeftClickEntity(AttackEntityEvent event, IToolStackView tool, ModifierEntry entry, Player player, Level level, EquipmentSlot equipmentSlot, Entity target) {
        if (!level.isClientSide)
            InfectDespair(tool, player, entry.getLevel());
    }

    private void InfectDespair(IToolStackView tool, Player player, int level) {
        int mist = tool.getPersistentData().getInt(TAG_MIST);
        AttributeInstance reach = player.getAttribute(ForgeMod.ENTITY_REACH.get());
        double range = null != reach ? reach.getValue() : 1;
        range += level;
        AABB box = player.getBoundingBox().inflate(range);
        List<LivingEntity> nearby = player.level().getEntitiesOfClass(
                LivingEntity.class, box, LivingEntity::isAlive);
        Map<MobEffect, MobEffectInstance> best = collectBestNegatives(nearby, level);
        Map<LivingEntity, Boolean> fog = new LinkedHashMap<>();
        for (LivingEntity livingEntity : nearby) {
            if (player.isAlliedTo(livingEntity) || livingEntity instanceof ArmorStand || livingEntity.is(player) ||
                null != livingEntity.getTeam() && player.isAlliedTo(livingEntity.getTeam()))
                continue;
            List<MobEffectInstance> snapshot = new ArrayList<>(livingEntity.getActiveEffects());
            for (MobEffectInstance inst : snapshot)
                if (inst.getEffect().isBeneficial()){
                    if (livingEntity.removeEffect(inst.getEffect()))
                        fog.putIfAbsent(livingEntity, false);
                    mist++;
                }

            for (MobEffectInstance inst : best.values()) {
                MobEffectInstance previous = livingEntity.getEffect(inst.getEffect());
                int previousAmplifier = previous == null ? -1 : previous.getAmplifier();
                if (previous == null)
                    mist++;
                livingEntity.forceAddEffect(inst, player);
                MobEffectInstance applied = livingEntity.getEffect(inst.getEffect());
                if (applied != null && applied.getAmplifier() > previousAmplifier)
                    fog.putIfAbsent(livingEntity, false);
            }
        }
        if (9 < mist){
            for (LivingEntity livingEntity : nearby) {
                if (player.isAlliedTo(livingEntity) || livingEntity instanceof ArmorStand || livingEntity.is(player) ||
                    null != livingEntity.getTeam() && player.isAlliedTo(livingEntity.getTeam()))
                    continue;
                float health = livingEntity.getHealth();
                float absorption = livingEntity.getAbsorptionAmount();
                ToolAttackUtil.performAttack(tool, ToolAttackContext.attacker(player).target(livingEntity).cooldown(1).applyAttributes().build());
                if (livingEntity.getHealth() < health || livingEntity.getAbsorptionAmount() < absorption)
                    fog.put(livingEntity, true);
            }
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, player.getSoundSource(), 1.0F, 1.0F);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, player.getSoundSource(), 1.0F, 1.0F);
            mist -= 9;
        }
        tool.getPersistentData().putInt(TAG_MIST, mist);
        if (player.level() instanceof ServerLevel serverLevel){
            fog.forEach((entity, burst) -> serverLevel.sendParticles(
                    DreamtinkerModule.DESPAIR_MIST.get(), entity.getX(), entity.getY(0.40), entity.getZ(),
                    burst ? 23 : 13, entity.getBbWidth() * (burst ? 1.15 : 0.65),
                    entity.getBbHeight() * 0.20, entity.getBbWidth() * (burst ? 1.15 : 0.65), burst ? 0.04 : 0.02));
        }
    }

    public static Map<MobEffect, MobEffectInstance> collectBestNegatives(List<LivingEntity> nearby, int level) {
        Map<MobEffect, MobEffectInstance> best = new HashMap<>();

        for (LivingEntity e : nearby) {
            for (MobEffectInstance inst : e.getActiveEffects()) {
                MobEffect eff = inst.getEffect();
                if (!filterMobEffects(eff))
                    continue;

                MobEffectInstance cur = best.get(eff);
                if (cur == null
                    || inst.getAmplifier() > cur.getAmplifier()
                    || (inst.getAmplifier() == cur.getAmplifier() && inst.getDuration() > cur.getDuration())){
                    // 取更高等级；若等级相同取更久时间；保留可见性/图标等标志位
                    best.put(eff, new MobEffectInstance(
                            eff,
                            inst.getDuration() + level * 20,
                            inst.getAmplifier() + e.level().random.nextFloat() < 0.1 ? (eff.equals(MobEffects.HARM) ? 0 : 1) : 0,
                            inst.isAmbient(),
                            inst.isVisible(),
                            inst.showIcon()
                    ));
                }
            }
        }
        return best;
    }
}
