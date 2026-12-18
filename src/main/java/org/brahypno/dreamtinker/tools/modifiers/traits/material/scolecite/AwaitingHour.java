package org.brahypno.dreamtinker.tools.modifiers.traits.material.scolecite;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.brahypno.dreamtinker.Dreamtinker;
import org.brahypno.dreamtinker.tools.data.DreamtinkerMaterialIds;
import org.brahypno.esotericismtinker.utils.ETModifierCheck;
import org.brahypno.esotericismtinker.utils.MessagesUtil;
import org.jetbrains.annotations.NotNull;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.build.ToolStatsModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.build.ValidateModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MonsterMeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.display.TooltipModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InventoryTickModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileLaunchModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.*;
import slimeknights.tconstruct.library.tools.stat.ModifierStatsBuilder;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

import javax.annotation.Nullable;
import java.util.List;

import static net.minecraft.util.Mth.clamp;

public class AwaitingHour extends Modifier implements ProjectileLaunchModifierHook, MeleeDamageModifierHook, MeleeHitModifierHook, MonsterMeleeHitModifierHook, InventoryTickModifierHook, TooltipModifierHook, ToolStatsModifierHook, ValidateModifierHook {
    public static final ResourceLocation TAG_SCALE = Dreamtinker.getLocation("scale_worm_tool");
    public static final ResourceLocation TAG_MOTH = Dreamtinker.getLocation("moth_wing_tool");
    private final int OmenInSight = 120;

    @Override
    public void addToolStats(IToolContext context, ModifierEntry modifier, ModifierStatsBuilder builder) {
        int scale = context.getPersistentData().getInt(TAG_SCALE);
        int moth = context.getPersistentData().getInt(TAG_MOTH);
        int buff = Math.min(OmenInSight, Math.abs(scale - moth));
        if (moth < scale){
            if (ToolStats.PROJECTILE_DAMAGE.supports(context.getItem()))
                ToolStats.PROJECTILE_DAMAGE.add(builder, buff * 0.03);
            ToolStats.ATTACK_DAMAGE.multiplyAll(builder, 1 + buff * 0.0025);
        }else if (moth > scale){
            if (ToolStats.DRAW_SPEED.supports(context.getItem()))
                ToolStats.DRAW_SPEED.multiplyAll(builder, 1 + buff * 0.003);
            if (ToolStats.VELOCITY.supports(context.getItem()))
                ToolStats.VELOCITY.multiplyAll(builder, 1 + buff * 0.003);
            ToolStats.ATTACK_SPEED.add(builder, buff * 0.015);
        }
    }

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float baseDamage, float damage) {
        int scale = tool.getPersistentData().getInt(TAG_SCALE);
        int moth = tool.getPersistentData().getInt(TAG_MOTH);
        if (scale < moth){
            float speed = tool.getStats().get(ToolStats.ATTACK_SPEED);
            damage *= 1 + 0.002f * Math.min(OmenInSight, Math.abs(scale - moth)) * speed / (speed + 4.0f);
        }
        return damage;
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        if (context.getLevel().isClientSide)
            return;
        advance(tool, context.getAttacker(), context.isFullyCharged() && context.isCritical(), damageDealt);
    }

    @Override
    public void onProjectileLaunch(IToolStackView tool, ModifierEntry modifier, LivingEntity shooter, Projectile projectile, @Nullable AbstractArrow arrow, ModDataNBT persistentData, boolean primary) {
        if (shooter.level().isClientSide)
            return;
        advance(tool, shooter, arrow != null && arrow.isCritArrow(), ETModifierCheck.getDamage(projectile));
    }

    private int evolutionThreshold(IToolStackView tool) {
        return Math.max((tool.getCurrentDurability() + tool.getDamage()) / 2, OmenInSight);
    }

    private void advance(IToolStackView tool, LivingEntity holder, boolean scale, double damage) {
        ModDataNBT data = tool.getPersistentData();
        ResourceLocation route = scale ? TAG_SCALE : TAG_MOTH;
        int previous = data.getInt(route);
        int other = data.getInt(scale ? TAG_MOTH : TAG_SCALE);
        int next = (int) (previous + clamp(3 + Math.ceil(damage), 3f, 12f));
        data.putInt(route, next);
        if (previous <= other && next > other && next < evolutionThreshold(tool))
            playGrowth(holder, scale, false);
    }

    private static void playGrowth(LivingEntity holder, boolean scale, boolean molted) {
        if (!(holder.level() instanceof ServerLevel level))
            return;
        var center = holder.getEyePosition().add(holder.getLookAngle().scale(0.85)).add(0, -0.35, 0);
        level.sendParticles(scale ? ParticleTypes.WAX_ON : ParticleTypes.SCRAPE, center.x, center.y, center.z,
                            molted ? 18 : 6, 0.20, 0.15, 0.20, molted ? 0.10 : 0.035);
    }

    @Override
    public Component validate(IToolStackView tool, ModifierEntry modifier) {
        if (1 < modifier.getLevel() && 1 < tool.getModifier(this).getLevel())
            return Component.translatable("modifier.dreamtinker.pupal_omen.validate");
        return null;
    }

    @Override
    public void onInventoryTick(IToolStackView tool, ModifierEntry modifier, Level world, LivingEntity holder, int itemSlot, boolean isSelected, boolean isCorrectSlot, ItemStack stack) {
        if (world.isClientSide)
            return;

        ModDataNBT data = tool.getPersistentData();
        int scale = data.getInt(TAG_SCALE);
        int moth = data.getInt(TAG_MOTH);
        MaterialId id;
        int threshold = evolutionThreshold(tool);
        if (scale < threshold && moth < threshold)
            return;
        else if (threshold <= scale){
            id = DreamtinkerMaterialIds.PermanenceScale;
        }else {
            id = DreamtinkerMaterialIds.PermanenceWing;
        }
        MaterialNBT mats = tool.getMaterials();
        int index = -1;
        for (int i = 0; i < mats.size(); i++) {
            if (mats.get(i).sameVariant(DreamtinkerMaterialIds.scolecite)){
                index = i;
                break;
            }
        }
        if (index == -1){
            if (holder instanceof Player player){
                player.sendSystemMessage(Component.translatable("modifier.dreamtinker.pupal_omen.failure")
                                                  .withStyle(this.getDisplayName().getStyle()));
            }
            return;
        }
        mats = mats.replaceMaterial(index, id);
        ToolStack toolStack = ToolStack.from(stack);
        toolStack.setMaterials(mats);
        toolStack.updateStack(stack);
        playGrowth(holder, threshold <= scale, true);
        if (holder instanceof Player player){
            MessagesUtil.clientChat(
                    Component.translatable(
                                     threshold <= scale ? "modifier.dreamtinker.pupal_omen.success_scale" : "modifier.dreamtinker.pupal_omen.success_wing")
                             .withStyle(this.getDisplayName().getStyle()), false);
        }
    }

    @Override
    public void addTooltip(IToolStackView tool, @NotNull ModifierEntry modifier, @javax.annotation.Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag) {
        if (tooltipKey.isShiftOrUnknown()){
            int scale = tool.getPersistentData().getInt(TAG_SCALE);
            int moth = tool.getPersistentData().getInt(TAG_MOTH);
            int threshold = evolutionThreshold(tool);
            if (0 < moth)
                tooltip.add(Component.translatable("modifier.dreamtinker.pupal_omen_moth.tooltip", moth, threshold));
            if (0 < scale)
                tooltip.add(Component.translatable("modifier.dreamtinker.pupal_omen_scale.tooltip", scale, threshold));
        }
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        hookBuilder.addHook(this, ModifierHooks.PROJECTILE_LAUNCH, ModifierHooks.MELEE_DAMAGE, ModifierHooks.MONSTER_MELEE_DAMAGE, ModifierHooks.MELEE_HIT,
                            ModifierHooks.MONSTER_MELEE_HIT, ModifierHooks.INVENTORY_TICK, ModifierHooks.TOOLTIP, ModifierHooks.TOOL_STATS,
                            ModifierHooks.VALIDATE);
        super.registerHooks(hookBuilder);
    }

    @Override
    public void onMonsterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damage) {
        afterMeleeHit(tool, modifier, context, damage);
    }
}
