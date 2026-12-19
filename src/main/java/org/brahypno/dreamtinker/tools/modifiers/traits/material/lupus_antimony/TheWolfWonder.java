package org.brahypno.dreamtinker.tools.modifiers.traits.material.lupus_antimony;

import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;
import org.brahypno.changelib.DamageHelper.DamageProbe;
import org.brahypno.dreamtinker.network.DNetwork;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import org.brahypno.dreamtinker.tools.DreamtinkerModifiers;
import org.brahypno.esotericismtinker.utils.ETHelper;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MonsterMeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileHitModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.brahypno.dreamtinker.config.DreamtinkerConfig.*;

public class TheWolfWonder extends Modifier implements ProjectileHitModifierHook, MeleeHitModifierHook, MonsterMeleeHitModifierHook {
    private static final int minDuration = TheWolfWonderEffectMinTime.get() * 20;
    private static final int maxDuration = TheWolfWonderEffectMaxTime.get() * 20;
    private static final Set<ResourceLocation> BAD_CACHE = new HashSet<>();
    private static final Set<ResourceLocation> CONFIG_BLACKLIST = new HashSet<>();
    private static boolean Blacklist_inited = false;
    private static List<MobEffect> negatives;


    @Override
    public float beforeMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damage, float baseKnockback, float knockback) {
        onMonsterMeleeHit(tool, modifier, context, damage);
        return knockback;
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        Entity target = context.getTarget();
        DamageProbe.cachedDamageGuardCount(target);
    }

    @Override
    public void onMonsterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damage) {
        LivingEntity target = ETHelper.getLivingTarget(context.getTarget());
        if (target == null)
            return;
        applyRandomEffects(target, context.getAttacker(), 1 < tool.getModifierLevel(DreamtinkerModifiers.despair_mist.getId()), modifier.getLevel());
    }

    @Override
    public boolean onProjectileHitEntity(ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier, Projectile projectile, EntityHitResult hit, @Nullable LivingEntity attacker, @Nullable LivingEntity target, boolean notBlocked) {
        if (target == null)
            return false;
        applyRandomEffects(target, attacker, 1 < modifiers.getLevel(DreamtinkerModifiers.despair_mist.getId()), modifier.getLevel());
        return false;
    }

    private void applyRandomEffects(LivingEntity target, @Nullable LivingEntity attacker, boolean noRepeat, int level) {
        if (!(target.level() instanceof ServerLevel))
            return;
        long limit = (long) TheWolfWonderEffectNum.get() * level;
        List<MobEffectInstance> selected = new ArrayList<>();
        for (MobEffectInstance active : target.getActiveEffects()){
            if (active.getEffect().getCategory() == MobEffectCategory.HARMFUL)
                selected.add(active);
        }
        if (selected.size() >= limit)
            return;

        if (negatives == null)
            negatives = ForgeRegistries.MOB_EFFECTS.getValues().stream().filter(TheWolfWonder::filterMobEffects).toList();
        if (negatives.isEmpty())
            return;

        RandomSource rand = target.getRandom();
        // Draw without replacement, shuffling only the candidates we actually visit.
        List<MobEffect> pool = new ArrayList<>(negatives);
        boolean applied = false;
        for (int remaining = pool.size(); remaining > 0 && selected.size() < limit; remaining--){
            int index = rand.nextInt(remaining);
            MobEffect effect = pool.get(index);
            pool.set(index, pool.get(remaining - 1));
            if (noRepeat && target.hasEffect(effect))
                continue;
            // 随机持续时长与等级
            int duration = minDuration + rand.nextInt(Math.max(1, maxDuration - minDuration + 1));
            int amplifier = rand.nextInt(Math.max(1, TheWolfWonderEffectAmplifier.get()));
            try {
                MobEffectInstance inst = new MobEffectInstance(effect, duration, amplifier, false, true);
                MobEffectInstance previous = target.getEffect(effect);
                int amplifierBefore = previous == null ? -1 : previous.getAmplifier();
                DTForcedEffectKeys.forceAddAndRecordKey(target, inst, attacker);
                // A recorded key alone does not mean the target accepted the effect.
                MobEffectInstance current = target.getEffect(effect);
                if (current != null && current.getAmplifier() > amplifierBefore)
                    applied = true;
                selected.add(inst);
            }
            catch (RuntimeException | LinkageError t) {
                // 该效果在当前环境不安全：记入 BAD_CACHE，继续尝试下一个
                BAD_CACHE.add(ForgeRegistries.MOB_EFFECTS.getKey(effect));
                negatives = null;
                LogUtils.getLogger().warn("Random harmful effect {} failed on {} ({}). Blacklisting for this session.",
                                          ForgeRegistries.MOB_EFFECTS.getKey(effect), target.getType(), target.level().dimension().location(), t);
            }
        }
        if (applied){
            var recipient = S2CEntityLink.Endpoint.of(target);
            DNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> target),
                                  new S2CEntityLink(S2CEntityLink.Style.WOLF_WONDER, List.of(recipient), recipient));
        }
        if (attacker != null && rand.nextInt(66666) < TheWolfWonderSurpriseNumber.get()){
            for (MobEffectInstance inst : selected) {
                attacker.addEffect(new MobEffectInstance(inst.getEffect(), inst.getDuration(), inst.getAmplifier(), inst.isAmbient(), inst.isVisible()));
            }
        }
    }

    public static void loadConfigBlacklist(List<? extends String> ids) {
        CONFIG_BLACKLIST.clear();
        negatives = null;
        for (String s : ids) {
            try {CONFIG_BLACKLIST.add(new ResourceLocation(s));} catch (Exception ignored) {}
        }
    }

    public static boolean filterMobEffects(MobEffect effect) {
        if (!Blacklist_inited){
            Blacklist_inited = true;
            loadConfigBlacklist(TheWolfBlackList.get());
        }
        if (effect.getCategory() != MobEffectCategory.HARMFUL)
            return false;
        if (TheWolfWonderPotionEffectOnly.get() && !isPotionEffectCached(effect))
            return false;

        ResourceLocation key = ForgeRegistries.MOB_EFFECTS.getKey(effect);
        return null != key && !BAD_CACHE.contains(key) &&
               !CONFIG_BLACKLIST.contains(key) && !key.getPath().contains("test") && !key.getPath().contains("ceshi");//exclude testing effect as well
    }

    private static final java.util.Set<MobEffect> BrewAble =
            ForgeRegistries.POTIONS.getValues().stream()
                                   .flatMap(p -> p.getEffects().stream())
                                   .map(MobEffectInstance::getEffect)
                                   .collect(java.util.stream.Collectors.toUnmodifiableSet());

    public static boolean isPotionEffectCached(MobEffect effect) {
        return BrewAble.contains(effect);
    }

    public static class DTForcedEffectKeys {
        private static final String ROOT = "dreamtinker_forced_effect_keys";

        public static boolean forceAddAndRecordKey(LivingEntity target, MobEffectInstance instance, @Nullable Entity source) {
            if (target == null || instance == null)
                return false;

            try {
                target.forceAddEffect(instance, source);
            }
            catch (RuntimeException | LinkageError failure) {
                // If the fallback also fails, let the caller blacklist this effect.
                target.addEffect(instance, source);
            }

            // Keep attempted effects for immune targets, but only for the rolled duration.
            return recordKey(target, instance.getEffect(), instance.getDuration());
        }

        public static boolean recordKey(LivingEntity target, MobEffect effect) {
            if (target == null || effect == null)
                return false;
            MobEffectInstance active = target.getEffect(effect);
            return recordKey(target, effect, active == null ? minDuration : active.getDuration());
        }

        private static boolean recordKey(LivingEntity target, MobEffect effect, int duration) {
            if (duration <= 0)
                return false;
            ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(effect);
            if (id == null)
                return false;

            CompoundTag root = target.getPersistentData();
            CompoundTag keys = root.getCompound(ROOT);

            // Repeated attempts must not shorten a still-valid record.
            keys.putLong(id.toString(), Math.max(keys.getLong(id.toString()), target.level().getGameTime() + duration));

            root.put(ROOT, keys);
            return true;
        }

        public static boolean hasKey(LivingEntity target, MobEffect effect) {
            if (target == null || effect == null)
                return false;

            ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(effect);
            if (id == null)
                return false;

            return getKeysTag(target).contains(id.toString());
        }

        public static boolean hasKey(LivingEntity target, ResourceLocation id) {
            if (target == null || id == null)
                return false;
            return getKeysTag(target).contains(id.toString());
        }

        public static boolean removeKey(LivingEntity target, MobEffect effect) {
            if (target == null || effect == null)
                return false;

            ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(effect);
            if (id == null)
                return false;

            return removeKey(target, id);
        }

        public static boolean removeKey(LivingEntity target, ResourceLocation id) {
            if (target == null || id == null)
                return false;

            CompoundTag root = target.getPersistentData();
            CompoundTag keys = root.getCompound(ROOT);
            String key = id.toString();

            if (!keys.contains(key))
                return false;

            keys.remove(key);

            if (keys.isEmpty())
                root.remove(ROOT);
            else
                root.put(ROOT, keys);

            return true;
        }

        public static void clearKeys(LivingEntity target) {
            if (target == null)
                return;
            target.getPersistentData().remove(ROOT);
        }

        public static CompoundTag getKeysTag(LivingEntity target) {
            if (target == null)
                return new CompoundTag();
            CompoundTag root = target.getPersistentData();
            CompoundTag keys = root.getCompound(ROOT);
            long now = target.level().getGameTime();
            // Prune lazily, including the old permanent byte flags, with no entity tick handler.
            keys.getAllKeys().removeIf(key -> !keys.contains(key, Tag.TAG_LONG) || keys.getLong(key) <= now);
            if (keys.isEmpty())
                root.remove(ROOT);
            return keys;
        }
    }

    @Override
    public void failedMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageAttempted) {
        if (context.getLevel().isClientSide)
            return;
        DamageProbe.finalDamageMethod(context.getTarget(), context.makeDamageSource(), damageAttempted);
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        hookBuilder.addHook(this, ModifierHooks.PROJECTILE_HIT, ModifierHooks.MELEE_HIT, ModifierHooks.MONSTER_MELEE_HIT);
        super.registerHooks(hookBuilder);
    }
}
