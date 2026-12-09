package org.brahypno.dreamtinker.tools.modifiers.traits.Combat;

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
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import org.brahypno.dreamtinker.Dreamtinker;
import org.brahypno.dreamtinker.network.DNetwork;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import org.jetbrains.annotations.NotNull;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.build.ModifierRemovalHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MonsterMeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.display.TooltipModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InventoryTickModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileLaunchModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import static net.minecraft.nbt.Tag.TAG_INT;

public class WaitUntil extends Modifier implements ModifierRemovalHook, InventoryTickModifierHook, MeleeDamageModifierHook, MeleeHitModifierHook,
        MonsterMeleeHitModifierHook, ProjectileLaunchModifierHook, TooltipModifierHook {
    private static final ResourceLocation TAG_WAIT = new ResourceLocation(Dreamtinker.MODID, "wait_until");
    private final Map<ToolAttackContext, Float> spentForHit = new WeakHashMap<>();

    @Override
    protected void registerHooks(ModuleHookMap.@NotNull Builder hookBuilder) {
        hookBuilder.addHook(this, ModifierHooks.REMOVE, ModifierHooks.INVENTORY_TICK, ModifierHooks.MELEE_DAMAGE, ModifierHooks.MONSTER_MELEE_DAMAGE,
                            ModifierHooks.MELEE_HIT, ModifierHooks.MONSTER_MELEE_HIT, ModifierHooks.PROJECTILE_LAUNCH, ModifierHooks.TOOLTIP);
        super.registerHooks(hookBuilder);
    }

    @Override
    public Component onRemoved(IToolStackView tool, Modifier modifier) {
        tool.getPersistentData().remove(TAG_WAIT);
        return null;
    }

    public boolean isNoLevels() {return false;}

    @Override
    public void onInventoryTick(IToolStackView tool, ModifierEntry modifier, Level world, LivingEntity holder, int itemSlot, boolean isSelected, boolean isCorrectSlot, ItemStack stack) {
        if (!world.isClientSide && world.getGameTime() % 20 == 0){
            ModDataNBT data = tool.getPersistentData();
            int wait_time = data.getInt(TAG_WAIT);
            if (isSelected || isCorrectSlot)
                wait_time -= 10;
            else
                wait_time += 1;
            wait_time = Math.min(wait_time, Integer.MAX_VALUE / 1000);
            data.putInt(TAG_WAIT, wait_time);
        }
    }

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float baseDamage, float damage) {
        ModDataNBT dataNBT = tool.getPersistentData();
        int wait = dataNBT.getInt(TAG_WAIT);
        int remaining = wait * (int) ((modifier.getLevel() - 1) * .1);
        dataNBT.putInt(TAG_WAIT, remaining);
        if (wait > 0 && remaining < wait && context.getLevel() instanceof ServerLevel){
            LivingEntity target = context.getLivingTarget();
            spentForHit.put(context, target == null ? 0 : target.getAbsorptionAmount());
        }
        return damage + wait;
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        if (!(context.getLevel() instanceof ServerLevel level))
            return;
        Float absorption = spentForHit.remove(context);
        LivingEntity target = context.getLivingTarget();
        if (absorption != null && (damageDealt > 0 || target != null && target.getAbsorptionAmount() < absorption))
            playMeleeClock(level, context);
    }

    @Override
    public void failedMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageAttempted) {
        if (context.getLevel() instanceof ServerLevel)
            spentForHit.remove(context);
    }

    @Override
    public void onMonsterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damage) {
        if (context.getLevel() instanceof ServerLevel level && spentForHit.remove(context) != null && damage > 0)
            playMeleeClock(level, context);
    }

    @Override
    public void onProjectileLaunch(IToolStackView tool, ModifierEntry modifier, LivingEntity shooter, Projectile projectile, @Nullable AbstractArrow arrow, ModDataNBT persistentData, boolean primary) {
        ModDataNBT dataNBT = tool.getPersistentData();
        int wait = dataNBT.getInt(TAG_WAIT);
        Vec3 velocity = projectile.getDeltaMovement();
        double speed = velocity.length() + wait;
        Vec3 v2 = velocity.normalize().scale(speed);
        projectile.setDeltaMovement(v2);
        int remaining = wait * (int) ((modifier.getLevel() - 1) * .1);
        dataNBT.putInt(TAG_WAIT, remaining);
        if (wait > 0 && remaining < wait && v2.lengthSqr() > velocity.lengthSqr() && shooter.level() instanceof ServerLevel level)
            playClock(level, projectile.position(), velocity);
    }

    private static void playMeleeClock(ServerLevel level, ToolAttackContext context) {
        Vec3 center = context.getTarget().getBoundingBox().getCenter();
        Vec3 towardAttacker = context.getAttacker().position().subtract(center).multiply(1, 0, 1).normalize();
        double offset = context.getTarget().getBbWidth() * 0.5 + 0.16;
        playClock(level, center.add(towardAttacker.scale(offset)), towardAttacker);
    }

    private static void playClock(ServerLevel level, Vec3 point, Vec3 motion) {
        Vec3 facing = motion.multiply(1, 0, 1).normalize();
        if (facing.lengthSqr() == 0)
            facing = new Vec3(0, 0, 1);
        var packet = new S2CEntityLink(S2CEntityLink.Style.DUSK, List.of(S2CEntityLink.Endpoint.fixed(point)),
                                       S2CEntityLink.Endpoint.fixed(point.add(facing)));
        DNetwork.CHANNEL.send(PacketDistributor.NEAR.with(
                () -> new PacketDistributor.TargetPoint(point.x, point.y, point.z, 32, level.dimension())), packet);
    }

    @Override
    public void addTooltip(IToolStackView tool, @NotNull ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag) {
        if (tooltipKey.isShiftOrUnknown()){
            ModDataNBT nbt = tool.getPersistentData();
            if (nbt.contains(TAG_WAIT, TAG_INT)){
                int count = nbt.getInt(TAG_WAIT);
                tooltip.add(Component.translatable("modifier.dreamtinker.tooltip.wait_until").append(String.valueOf(count))
                                     .withStyle(this.getDisplayName().getStyle()));
            }
        }
    }
}
