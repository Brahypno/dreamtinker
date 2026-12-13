package org.brahypno.dreamtinker.tools.modifiers.traits.Combat;

import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.CriticalHitEvent;
import net.minecraftforge.eventbus.api.Event;
import org.brahypno.dreamtinker.Dreamtinker;
import org.brahypno.esotericismtinker.library.modifiers.EsotericismTinkerHook;
import org.brahypno.esotericismtinker.library.modifiers.hook.LeftClickHook;
import org.jetbrains.annotations.NotNull;
import org.joml.Vector3f;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.build.ModifierRemovalHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InventoryTickModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;

import java.util.Map;
import java.util.WeakHashMap;

public class SignalAxe extends Modifier implements MeleeDamageModifierHook, MeleeHitModifierHook, LeftClickHook, InventoryTickModifierHook, ModifierRemovalHook {
    public static final ResourceLocation SIGNAL_START = Dreamtinker.getLocation("signal_start");
    public static final int WINDOW = 20;
    private static final ResourceLocation OLD_TIME = Dreamtinker.getLocation("attack_time");
    private static final ResourceLocation OLD_READY = Dreamtinker.getLocation("right_attack_time");
    private static final DustColorTransitionOptions SPARK = new DustColorTransitionOptions(
            new Vector3f(0.42F, 1, 0.73F), new Vector3f(1, 0.77F, 0.28F), 1.25F);

    // CriticalHitEvent has no hand. Match it to the actual main-hand click, then confirm damage in the hit hook.
    private record Strike(long tick, int target, ItemStack stack, float absorption, boolean granted) {}
    private final Map<Player, Strike> strikes = new WeakHashMap<>();

    @Override
    protected void registerHooks(ModuleHookMap.@NotNull Builder hookBuilder) {
        hookBuilder.addHook(this, ModifierHooks.MELEE_DAMAGE, ModifierHooks.MELEE_HIT, EsotericismTinkerHook.LEFT_CLICK,
                            ModifierHooks.INVENTORY_TICK, ModifierHooks.REMOVE);
        super.registerHooks(hookBuilder);
    }

    private static void schedule(ModDataNBT data, Player player) {
        int delay = Mth.ceil(Mth.clamp(player.getCurrentItemAttackStrengthDelay(), 1, 1200));
        data.put(SIGNAL_START, LongTag.valueOf(player.level().getGameTime() + delay + 1 + player.getRandom().nextInt(2 * delay + 1)));
    }

    @Override
    public void onInventoryTick(IToolStackView tool, ModifierEntry modifier, Level world, LivingEntity holder, int slot,
                                boolean selected, boolean correctSlot, ItemStack stack) {
        if (world.isClientSide || !selected || !(holder instanceof Player player) || tool.isBroken())
            return;
        ModDataNBT data = tool.getPersistentData();
        if (data.contains(OLD_TIME) || data.contains(OLD_READY)){
            data.remove(OLD_TIME);
            data.remove(OLD_READY);
            schedule(data, player);
        }else if (data.contains(SIGNAL_START) && world.getGameTime() - data.get(SIGNAL_START, CompoundTag::getLong) >= WINDOW){
            schedule(data, player);
        }
    }

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float baseDamage, float damage) {
        if (context.getAttacker() instanceof Player && !context.isExtraAttack() && !context.isProjectile())
            return damage * Math.min(1, 0.2F + context.getCooldown());
        return damage;
    }

    @Override
    public void onLeftClickEntity(AttackEntityEvent event, IToolStackView tool, ModifierEntry entry, Player player, Level level, EquipmentSlot slot, Entity target) {
        if (level.isClientSide || slot != EquipmentSlot.MAINHAND)
            return;
        strikes.remove(player);
        if (tool.isBroken() || !(target instanceof LivingEntity living) || player.getAttackStrengthScale(0.5F) < 1)
            return;
        long now = level.getGameTime();
        ModDataNBT data = tool.getPersistentData();
        long start = data.get(SIGNAL_START, CompoundTag::getLong);
        if (start > 0 && now >= start && now - start < WINDOW)
            strikes.put(player, new Strike(now, target.getId(), player.getMainHandItem(), living.getAbsorptionAmount(), false));
    }

    public void onCritical(CriticalHitEvent event) {
        Player player = event.getEntity();
        if (player.level().isClientSide || event.getResult() == Event.Result.DENY)
            return;
        Strike strike = strikes.get(player);
        if (strike == null || strike.granted || strike.tick != player.level().getGameTime()
            || strike.target != event.getTarget().getId() || strike.stack != player.getMainHandItem())
            return;
        event.setResult(Event.Result.ALLOW);
        event.setDamageModifier(Math.max(1.5F, event.getDamageModifier()) + 0.2F);
        strikes.put(player, new Strike(strike.tick, strike.target, strike.stack, strike.absorption, true));
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        if (!(context.getLevel() instanceof ServerLevel level) || !(context.getAttacker() instanceof Player player)
            || context.isExtraAttack() || context.isProjectile() || context.getSlotType() != EquipmentSlot.MAINHAND
            || !(context.getTarget() instanceof LivingEntity target))
            return;
        ModDataNBT data = tool.getPersistentData();
        Strike strike = strikes.remove(player);
        if (!data.contains(SIGNAL_START)){
            if (damageDealt > 0)
                schedule(data, player);
            return;
        }
        if (strike == null || !strike.granted || strike.tick != level.getGameTime() || strike.target != target.getId()
            || strike.stack != player.getMainHandItem() || !context.isCritical() || context.getCooldown() < 1
            || (damageDealt <= 0 && target.getAbsorptionAmount() >= strike.absorption))
            return;
        schedule(data, player);
        double y = target.getY(0.65);
        level.sendParticles(SPARK, target.getX(), y, target.getZ(), 16, 0.28, 0.32, 0.28, 0.02);
        level.sendParticles(ParticleTypes.WAX_OFF, target.getX(), y, target.getZ(), 9, 0.24, 0.25, 0.24, 0.12);
    }

    @Override
    public Component onRemoved(IToolStackView tool, Modifier modifier) {
        ModDataNBT data = tool.getPersistentData();
        data.remove(OLD_TIME);
        data.remove(OLD_READY);
        data.remove(SIGNAL_START);
        return null;
    }
}
