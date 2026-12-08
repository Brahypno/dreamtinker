package org.brahypno.dreamtinker.tools.modifiers.traits.material.desire_gem;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.brahypno.changelib.DamageHelper.DamageProbe;
import org.brahypno.changelib.mask.MaskService;
import org.brahypno.dreamtinker.Dreamtinker;
import org.brahypno.dreamtinker.common.DreamtinkerDamageTypes;
import org.brahypno.dreamtinker.library.client.particle.ColoredSweepBurst;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import org.brahypno.dreamtinker.tools.DreamtinkerModifiers;
import org.brahypno.dreamtinker.tools.data.DreamtinkerMaterialIds;
import org.brahypno.dreamtinker.tools.modifiers.events.VisionaryDrops;
import org.brahypno.esotericismtinker.utils.ETHelper;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.build.ModifierTraitHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.display.TooltipModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InventoryTickModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tools.data.ModifierIds;

import java.util.List;

import static slimeknights.tconstruct.library.tools.helper.ArmorUtil.getDamageBeforeArmorAbsorb;

public class VisionaryWishes extends Modifier implements MeleeDamageModifierHook, MeleeHitModifierHook, TooltipModifierHook, InventoryTickModifierHook, ModifierTraitHook {
    private static final int BASE_HIT_GAIN = 6;
    private static final int BOOSTED_HIT_GAIN = 10;

    private static final int BASE_KILL_GAIN = 12;
    private static final int BOOSTED_KILL_GAIN = 20;

    public static final int COOLDOWN_DURATION = 20 * 3;
    private static final DustColorTransitionOptions WISH_AFTERGLOW = new DustColorTransitionOptions(
            new Vector3f(0.91f, 0.82f, 1f), new Vector3f(0.40f, 0.24f, 0.76f), 0.75f);

    public static void updateStack(ItemStack stack, ServerPlayer player, boolean on) {
        MaterialVariantId replace = on ? DreamtinkerMaterialIds.musou : DreamtinkerMaterialIds.desire_gem;
        MaterialVariantId target = on ? DreamtinkerMaterialIds.desire_gem : DreamtinkerMaterialIds.musou;
        ToolStack tool = ToolStack.from(stack);
        MaterialNBT mats = tool.getMaterials();
        for (int i = 0; i < mats.size(); i++) {
            if (mats.get(i).sameVariant(target))
                mats = mats.replaceMaterial(i, replace);
        }
        tool.setMaterials(mats);
        tool.updateStack(stack);
        if (on)
            MaskService.atmosphere(player, Dreamtinker.getLocation("modifier/musou"), 0xDD241236, 0.10F, 0.55F, 40, 8);
        else
            MaskService.remove(player, Dreamtinker.getLocation("modifier/musou"));
    }

    static void endEmpowerment(ItemStack stack, ServerPlayer player) {
        updateStack(stack, player, false);
        MusouIsshinModifier.playMoonPhase(player, S2CEntityLink.Style.MOON_FADE);
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        if (!(context.getAttacker() instanceof ServerPlayer player)){
            return;
        }

        LivingEntity target = ETHelper.getLivingTarget(context.getTarget());
        if (target == null){
            return;
        }


        boolean boosted = WishPowerData.boosted(tool, player.level());
        int gain = boosted ? BOOSTED_HIT_GAIN : BASE_HIT_GAIN;

        if (!target.isAlive() || target.isDeadOrDying()){
            gain += boosted ? BOOSTED_KILL_GAIN : BASE_KILL_GAIN;
        }

        boolean wasFull = WishPowerData.isFull(tool);
        WishPowerData.add(tool, gain * modifier.getLevel());
        if (!wasFull && WishPowerData.isFull(tool) && tool.getModifierLevel(DreamtinkerModifiers.to_the_moon.getId()) > 0)
            MusouIsshinModifier.playMoonPhase(player, S2CEntityLink.Style.MOON_READY);
    }

    @Override
    protected void registerHooks(ModuleHookMap.@NotNull Builder hookBuilder) {
        hookBuilder.addHook(this, ModifierHooks.MELEE_DAMAGE, ModifierHooks.MONSTER_MELEE_DAMAGE, ModifierHooks.MELEE_HIT, ModifierHooks.TOOLTIP,
                            ModifierHooks.INVENTORY_TICK,
                            ModifierHooks.MODIFIER_TRAITS);
        super.registerHooks(hookBuilder);
    }

    @Override
    public float getMeleeDamage(@NotNull IToolStackView tool, @NotNull ModifierEntry modifier, @NotNull ToolAttackContext context, float baseDamage, float damage) {
        if (WishPowerData.boosted(tool, context.getLevel())){
            damage *= 1.935F + 0.5f * (modifier.getLevel() - 1);
        }
        LivingEntity target = ETHelper.getLivingTarget(context.getTarget());
        float armor = 0;
        if (target != null){
            armor = target.getArmorValue();
        }
        if (armor <= 0)
            return damage;
        float toughness = (float) target.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
        float b = CombatRules.getDamageAfterAbsorb(damage, armor, toughness);
        float desired = Mth.lerp(0.2f * modifier.getLevel(), b, damage);
        damage = getDamageBeforeArmorAbsorb(desired, armor, toughness);

        return damage;
    }

    @Override
    public float beforeMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damage, float baseKnockback, float knockback) {
        LivingEntity target = ETHelper.getLivingTarget(context.getTarget());
        if (context.getLevel() instanceof ServerLevel sl && null != target && target.isAlive() && WishPowerData.boosted(tool, context.getLevel())){
            target.getPersistentData().putBoolean(VisionaryDrops.Visionary, true);
            ColoredSweepBurst.create()
                             .color(0x9A55F0, 0xC0)
                             .shape(0.78F, 1.35F, 0.75F)
                             .angle(0.25F)
                             .offset(0.95F, -0.05F, 0.32F)
                             .spawnFrom(context.getAttacker());
        }
        return knockback;
    }

    @Override
    public void failedMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageAttempted) {
        afterMeleeHit(tool, modifier, context, damageAttempted);
        if (WishPowerData.boosted(tool, context.getLevel())){
            DamageSource dmg =
                    DreamtinkerDamageTypes.source(context.getLevel().registryAccess(), DreamtinkerDamageTypes.many_wishes, context.makeDamageSource());
            DamageProbe.mediumDamageMethod(context.getTarget(), dmg, damageAttempted);
        }
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag) {
        int wish = WishPowerData.get(tool);

        tooltip.add(Component.translatable(modifier.getModifier().getTranslationKey() + ".tooltip", wish, WishPowerData.MAX_WISH)
                             .withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    @Override
    public void onInventoryTick(IToolStackView tool, ModifierEntry modifier, Level world, LivingEntity holder, int itemSlot, boolean isSelected, boolean isCorrectSlot, ItemStack stack) {
        if (!(world instanceof ServerLevel serverLevel))
            return;
        long tick = world.getGameTime();
        if (tick % 20 == 1 && WishPowerData.updateState(tool, world, COOLDOWN_DURATION) && holder instanceof ServerPlayer player){
            endEmpowerment(stack, player);
        }
        boolean mainHand = holder.getMainHandItem() == stack;
        if (tick % 5 == 0 && WishPowerData.boosted(tool, world) && (mainHand || holder.getOffhandItem() == stack)){
            double side = (holder.getMainArm() == HumanoidArm.RIGHT) == mainHand ? 1 : -1;
            Vec3 forward = Vec3.directionFromRotation(0, holder.getYRot());
            Vec3 across = new Vec3(-forward.z, 0, forward.x);
            Vec3 glow = holder.position().add(0, holder.getBbHeight() * 0.62, 0)
                    .add(forward.scale(0.51)).add(across.scale(0.42 * side));
            serverLevel.sendParticles(WISH_AFTERGLOW, glow.x, glow.y, glow.z, 3, 0.09, 0.22, 0.09, 0.015);
        }
    }

    @Override
    public void addTraits(IToolContext context, ModifierEntry self, ModifierTraitHook.TraitBuilder builder, boolean firstEncounter) {
        MaterialNBT mats = context.getMaterials();
        for (int i = 0; i < mats.size(); i++) {
            if (mats.get(i).sameVariant(DreamtinkerMaterialIds.musou)){
                builder.add(ModifierIds.shiny, 1);
                break;
            }
        }
    }
}
