package org.brahypno.dreamtinker.tools.modifiers.traits.Combat;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.network.PacketDistributor;
import org.brahypno.dreamtinker.Dreamtinker;
import org.brahypno.dreamtinker.network.DNetwork;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import org.brahypno.dreamtinker.utils.DTToolsPartsHelper;
import org.brahypno.esotericismtinker.utils.ETModifierCheck;
import org.jetbrains.annotations.NotNull;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.DamageDealtModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MonsterMeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.display.TooltipModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InventoryTickModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileHitModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.*;

import javax.annotation.Nullable;
import java.util.List;

import static net.minecraft.nbt.Tag.TAG_FLOAT;
import static org.brahypno.dreamtinker.config.DreamtinkerConfig.*;

public class OpenSoul extends Modifier implements DamageDealtModifierHook, InventoryTickModifierHook, MeleeHitModifierHook, MonsterMeleeHitModifierHook, TooltipModifierHook, ProjectileHitModifierHook {
    private static final ResourceLocation TAG_SOUL = new ResourceLocation(Dreamtinker.MODID, "open_soul");

    {
        MinecraftForge.EVENT_BUS.addListener(this::onLivingDeath);
    }

    @Override
    protected void registerHooks(ModuleHookMap.@NotNull Builder hookBuilder) {
        hookBuilder.addHook(this, ModifierHooks.DAMAGE_DEALT, ModifierHooks.INVENTORY_TICK, ModifierHooks.MELEE_HIT, ModifierHooks.MONSTER_MELEE_HIT,
                            ModifierHooks.TOOLTIP, ModifierHooks.PROJECTILE_HIT);
        super.registerHooks(hookBuilder);
    }

    @Override
    public void onInventoryTick(IToolStackView tool, ModifierEntry modifier, Level world, LivingEntity holder, int itemSlot, boolean isSelected, boolean isCorrectSlot, ItemStack stack) {
        if (world.isClientSide)
            return;
        if (!isSelected && !isCorrectSlot)
            return;
        ModDataNBT nbt = tool.getPersistentData();
        if (tool.isBroken() && OpenSoulRepairCount.get() <= nbt.getFloat(TAG_SOUL)){
            nbt.putFloat(TAG_SOUL, (float) (nbt.getFloat(TAG_SOUL) - OpenSoulRepairCount.get()));
            tool.setDamage(0);
            if (!tool.isBroken())
                play(holder, S2CEntityLink.Style.OPEN_SOUL_REPAIR);
        }
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        onMonsterMeleeHit(tool, modifier, context, damageDealt);
    }

    @Override
    public void onMonsterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damage) {
        if (!context.getAttacker().level().isClientSide){
            ModDataNBT nbt = tool.getPersistentData();
            nbt.putFloat(TAG_SOUL, nbt.getFloat(TAG_SOUL) + damage);
        }
    }

    public void onLivingDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || event.isCanceled())
            return;
        ToolStack tool = ETModifierCheck.getToolWithModifier(entity, this.getId());
        if (null != tool){
            ModDataNBT toolData = tool.getPersistentData();
            float count = toolData.getFloat(TAG_SOUL);
            if (OpenSoulDeathCount.get() <= count){
                toolData.putFloat(TAG_SOUL, (float) (count - OpenSoulDeathCount.get()));
                event.setCanceled(true);
                entity.deathTime = 0;
                entity.setHealth(1);
                entity.invulnerableTime = Math.max(entity.invulnerableTime, 1000);
                entity.setAbsorptionAmount(entity.getAbsorptionAmount() + entity.getMaxHealth() * 0.5F);
                entity.setRemainingFireTicks(0);     // 清火
                entity.fallDistance = 0.0F;          // 清坠落
                entity.setLastHurtByMob(null);       // 清仇恨，防止立刻被同一来源补刀
                entity.hurtMarked = true;            // 强制一次位置/生命同步
                if (entity.isAlive())
                    play(entity, S2CEntityLink.Style.OPEN_SOUL_RESCUE);
            }
        }
    }

    private static void play(LivingEntity holder, S2CEntityLink.Style style) {
        var center = S2CEntityLink.Endpoint.of(holder);
        DNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> holder),
                              new S2CEntityLink(style, List.of(center), center));
    }

    @Override
    public void addTooltip(IToolStackView tool, @NotNull ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag) {
        if (tool instanceof ToolStack && tooltipKey.isShiftOrUnknown()){
            ModDataNBT nbt = tool.getPersistentData();
            if (nbt.contains(TAG_SOUL, TAG_FLOAT)){
                float count = nbt.getFloat(TAG_SOUL);
                tooltip.add(Component.translatable("modifier.dreamtinker.tooltip.open_soul").append(String.valueOf(count))
                                     .withStyle(this.getDisplayName().getStyle()));
            }
        }
    }

    @Override
    public boolean onProjectileHitEntity(ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier, Projectile projectile, EntityHitResult hit, @Nullable LivingEntity attacker, @Nullable LivingEntity target, boolean notBlocked) {
        if (null != attacker){
            ItemStack item = DTToolsPartsHelper.findItemByModifierNBT(attacker, modifiers, false);
            if (null != item){
                float data = (float) (projectile.getDeltaMovement().length() * (projectile instanceof AbstractArrow arrow ? arrow.getBaseDamage() : 1));
                ToolStack ts = ToolStack.from(item);
                ToolDataNBT nbt = ts.getPersistentData();
                nbt.putFloat(TAG_SOUL, (float) (nbt.getFloat(TAG_SOUL) + data * OpenSoulRangedGet.get()));
            }
        }
        return false;
    }

    @Override
    public void onDamageDealt(IToolStackView tool, ModifierEntry modifier, EquipmentContext context, EquipmentSlot slotType, LivingEntity target, DamageSource source, float amount, boolean isDirectDamage) {
        if (!context.getLevel().isClientSide){
            ModDataNBT nbt = tool.getPersistentData();
            nbt.putFloat(TAG_SOUL, nbt.getFloat(TAG_SOUL) + amount);
        }
    }
}
