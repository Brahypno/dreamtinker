package org.brahypno.dreamtinker.common.capabilities.compat.curio;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import org.brahypno.dreamtinker.tools.DreamtinkerTools;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.armor.EquipmentChangeModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.armor.ModifyDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.armor.OnAttackedModifierHook;
import slimeknights.tconstruct.library.modifiers.modules.technical.ArmorLevelModule;
import slimeknights.tconstruct.library.modifiers.modules.technical.SlotInChargeModule;
import slimeknights.tconstruct.library.module.ModuleHook;
import slimeknights.tconstruct.library.tools.capability.TinkerDataCapability.Holder;
import slimeknights.tconstruct.library.tools.capability.TinkerDataCapability.TinkerDataKey;
import slimeknights.tconstruct.library.tools.context.EquipmentChangeContext;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;

import javax.annotation.Nullable;
import java.util.function.Consumer;
import java.util.function.Function;

/** Only the equipped glove participates. Borrowed weapons retain their normal hand hooks. */
public final class SilenceGloveCurioEvents {
    private static final ThreadLocal<Boolean> DISPATCHING = new ThreadLocal<>();
    private static boolean enabled;

    private SilenceGloveCurioEvents() {}

    public static void register(IEventBus bus) {
        enabled = true;
        // TConstruct checks damage blocks and then runs counters at LOW.
        bus.addListener(EventPriority.NORMAL, SilenceGloveCurioEvents::checkBlock);
        bus.addListener(EventPriority.LOWEST, SilenceGloveCurioEvents::onAttack);
        bus.addListener(EventPriority.NORMAL, SilenceGloveCurioEvents::onHurt);
        bus.addListener(EventPriority.LOW, SilenceGloveCurioEvents::onDamage);
    }

    /** Build a tracker with TConstruct's own slot rules, without firing unrelated equip hooks. */
    private static final class GloveTrackerContext extends EquipmentChangeContext {
        private final LazyOptional<Holder> trackers;

        private GloveTrackerContext(Glove glove, EquipmentSlot slot, Holder levels) {
            super(glove.context.getEntity(), slot, ItemStack.EMPTY, glove.stack);
            trackers = LazyOptional.of(() -> levels);
        }

        @Override
        public LazyOptional<Holder> getTinkerData() {
            return trackers;
        }
    }

    /** Only shadow shared tracker reads. All unrelated capability access stays on the real player. */
    private static final class CombatData extends Holder {
        private final Holder player;
        private final Holder levels = new Holder();
        private boolean active;

        private CombatData(Holder player) {
            this.player = player;
        }

        @Override
        public <T> T get(TinkerDataKey<T> key) {
            return levels.contains(key) ? levels.get(key) : player.get(key);
        }

        @Override
        public <S, T extends S> S get(TinkerDataKey<T> key, S fallback) {
            return levels.contains(key) ? levels.get(key) : player.get(key, fallback);
        }

        @Override
        public boolean contains(TinkerDataKey<?> key) {return player.contains(key);}

        @Override
        public <T> void put(TinkerDataKey<T> key, T value) {player.put(key, value);}

        @Override
        public void add(TinkerDataKey<Float> key, float value) {player.add(key, value);}

        @Override
        public void remove(TinkerDataKey<?> key) {player.remove(key);}

        @Override
        public <T> T computeIfAbsent(TinkerDataKey<T> key, Function<TinkerDataKey<?>, T> factory) {
            return player.computeIfAbsent(key, factory);
        }
    }

    /** Merged hooks may contain other equip effects. Only visit slot trackers. */
    private static boolean visitTrackers(EquipmentChangeModifierHook hook, Consumer<SlotInChargeModule> action) {
        if (hook instanceof SlotInChargeModule tracker) {
            action.accept(tracker);
            return true;
        }
        boolean found = false;
        if (hook instanceof EquipmentChangeModifierHook.AllMerger merged) {
            for (var part : merged.modules())
                found |= visitTrackers(part, action);
        }
        return found;
    }

    /** Called only for the combat contexts TConstruct creates for the victim and the attacker. */
    public static EquipmentContext withGloveLevels(EquipmentContext original) {
        Glove glove = equipped(original.getEntity());
        if (glove == null)
            return original;
        Holder player = original.getDataHolder();
        if (player == null)
            return original;

        var shared = new CombatData(player);
        for (ModifierEntry entry : glove.tool.getModifierList()) {
            visitTrackers(entry.getHook(ModifierHooks.EQUIPMENT_CHANGE), tracker -> {
                var owner = player.get(tracker.key());
                if (owner == null || owner.getInCharge() == null || !ArmorLevelModule.validSlot(glove.tool, glove.slot, tracker.heldTag()))
                    return;
                var combined = entry.withLevel(owner.getTotalLevel() + entry.getLevel());
                tracker.onEquip(glove.tool, combined, new GloveTrackerContext(glove, owner.getInCharge(), shared.levels));
                shared.active = true;
            });
        }
        if (!shared.active)
            return original;
        var data = LazyOptional.<Holder>of(() -> shared);
        return new EquipmentContext(original.getEntity()) {
            @Override
            public LazyOptional<Holder> getTinkerData() {return data;}
        };
    }

    public record Glove(ItemStack stack, ToolStack tool, EquipmentContext context, EquipmentSlot slot) {
        private EquipmentContext contextFor(ModifierEntry entry) {
            return contextFor(entry, false);
        }

        private EquipmentContext contextFor(ModifierEntry entry, boolean armorOnly) {
            var hook = entry.getHook(ModifierHooks.EQUIPMENT_CHANGE);
            if (!(hook instanceof SlotInChargeModule || hook instanceof EquipmentChangeModifierHook.AllMerger))
                return context;
            var local = new GloveTrackerContext(this, slot, new Holder());
            boolean tracked = visitTrackers(hook, tracker -> {
                Holder equipped = context.getDataHolder();
                var owner = equipped == null ? null : equipped.get(tracker.key());
                var responsible = owner == null ? null : owner.getInCharge();
                // Leave the local tracker empty when the real owner runs the combined effect.
                if (responsible == null)
                    tracker.onEquip(tool, entry, local);
                else if (armorOnly && !responsible.isArmor())
                    // DAMAGE_DEALT visits worn armor only. A hand cannot run that hook for us.
                    tracker.onEquip(tool, entry.withLevel(owner.getTotalLevel() + entry.getLevel()), local);
            });
            return tracked ? local : context;
        }

        public float addProtection(DamageSource source, float protection) {
            DISPATCHING.set(true);
            try {
                for (ModifierEntry entry : tool.getModifierList()) {
                    if (tool.isBroken())
                        break;
                    protection = entry.getHook(ModifierHooks.PROTECTION)
                                      .getProtectionModifier(tool, entry, contextFor(entry), slot, source, protection);
                }
                return protection;
            } finally {
                DISPATCHING.remove();
            }
        }

        float modify(ModuleHook<ModifyDamageModifierHook> hook, DamageSource source, float amount) {
            boolean direct = OnAttackedModifierHook.isDirectDamage(source);
            for (ModifierEntry entry : tool.getModifierList()) {
                if (tool.isBroken())
                    break;
                amount = entry.getHook(hook).modifyDamageTaken(tool, entry, contextFor(entry), slot, source, amount, direct);
                if (amount <= 0)
                    return 0;
            }
            return amount;
        }
    }

    @Nullable
    public static Glove equipped(Entity entity) {
        if (!enabled || !(entity instanceof ServerPlayer player) || player.isDeadOrDying() || DISPATCHING.get() != null)
            return null;

        ItemStack stack = CuriosApi.getCuriosInventory(player).resolve()
                                   .flatMap(inv -> inv.findFirstCurio(DreamtinkerTools.silence_glove.get()))
                                   .map(SlotResult::stack).orElse(ItemStack.EMPTY);
        if (stack.isEmpty() || stack == player.getMainHandItem() || stack == player.getOffhandItem())
            return null;

        // ToolStack.from shares the live Curios stack's NBT, including during a weapon loan.
        ToolStack tool = ToolStack.from(stack);
        if (tool.isBroken())
            return null;

        // CounterModule treats the active hand as blocking. Never give the glove that hand.
        EquipmentSlot slot = player.isUsingItem() && player.getUsedItemHand() == InteractionHand.OFF_HAND
                             ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
        return new Glove(stack, tool, EquipmentContext.withTool(player, tool, slot), slot);
    }

    private static void withGlove(Entity entity, Consumer<Glove> action) {
        Glove glove = equipped(entity);
        if (glove == null)
            return;
        DISPATCHING.set(true);
        try {
            action.accept(glove);
        } finally {
            DISPATCHING.remove();
        }
    }

    private static boolean validAttack(LivingAttackEvent event) {
        LivingEntity target = event.getEntity();
        return !target.level().isClientSide && !target.isDeadOrDying() && event.getAmount() > 0
               && !target.isInvulnerableTo(event.getSource());
    }

    private static void checkBlock(LivingAttackEvent event) {
        if (!validAttack(event))
            return;
        withGlove(event.getEntity(), glove -> {
            for (ModifierEntry entry : glove.tool.getModifierList()) {
                if (glove.tool.isBroken())
                    break;
                if (entry.getHook(ModifierHooks.DAMAGE_BLOCK).isDamageBlocked(
                        glove.tool, entry, glove.contextFor(entry), glove.slot, event.getSource(), event.getAmount())){
                    event.setCanceled(true);
                    return;
                }
            }
        });
    }

    private static void onAttack(LivingAttackEvent event) {
        if (!validAttack(event))
            return;
        LivingEntity target = event.getEntity();
        DamageSource source = event.getSource();
        boolean direct = OnAttackedModifierHook.isDirectDamage(source);
        withGlove(target, glove -> {
            for (ModifierEntry entry : glove.tool.getModifierList()) {
                if (glove.tool.isBroken())
                    break;
                entry.getHook(ModifierHooks.ON_ATTACKED).onAttacked(
                        glove.tool, entry, glove.contextFor(entry), glove.slot, source, event.getAmount(), direct);
            }
        });
        // This is the attacker's armor callback, including indirect sources such as arrows.
        withGlove(source.getEntity(), glove -> {
            for (ModifierEntry entry : glove.tool.getModifierList()) {
                if (glove.tool.isBroken())
                    break;
                entry.getHook(ModifierHooks.DAMAGE_DEALT).onDamageDealt(
                        glove.tool, entry, glove.contextFor(entry, true), glove.slot, target, source, event.getAmount(), direct);
            }
        });
    }

    private static void onHurt(LivingHurtEvent event) {
        if (event.getAmount() > 0)
            withGlove(event.getEntity(), glove -> {
                event.setAmount(glove.modify(ModifierHooks.MODIFY_HURT, event.getSource(), event.getAmount()));
                if (event.getAmount() <= 0)
                    event.setCanceled(true);
            });
    }

    private static void onDamage(LivingDamageEvent event) {
        if (event.getAmount() > 0)
            withGlove(event.getEntity(), glove -> {
                event.setAmount(glove.modify(ModifierHooks.MODIFY_DAMAGE, event.getSource(), event.getAmount()));
                if (event.getAmount() <= 0)
                    event.setCanceled(true);
            });
    }
}
