package org.brahypno.dreamtinker.library.modifiers.modules.armor;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.network.PacketDistributor;
import org.brahypno.dreamtinker.network.DNetwork;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import org.brahypno.dreamtinker.tools.DreamtinkerModifiers;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.mantle.data.predicate.IJsonPredicate;
import slimeknights.mantle.data.predicate.damage.DamageSourcePredicate;
import slimeknights.tconstruct.library.json.math.ModifierFormula;
import slimeknights.tconstruct.library.json.variable.VariableFormula;
import slimeknights.tconstruct.library.json.variable.protection.ProtectionFormula;
import slimeknights.tconstruct.library.json.variable.protection.ProtectionVariable;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.armor.DamageBlockModifierHook;
import slimeknights.tconstruct.library.modifiers.modules.ModifierModule;
import slimeknights.tconstruct.library.modifiers.modules.armor.BlockDamageSourceModule;
import slimeknights.tconstruct.library.module.HookProvider;
import slimeknights.tconstruct.library.module.ModuleHook;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Extends Tinkers' source/tool filtering with a context formula: a positive result blocks the damage.
 */
public record ConditionalDamageBlockModule(BlockDamageSourceModule block, ProtectionFormula formula)
        implements ModifierModule, DamageBlockModifierHook {
    public static final RecordLoadable<ConditionalDamageBlockModule> LOADER = RecordLoadable.create(
            BlockDamageSourceModule.LOADER.directField(ConditionalDamageBlockModule::block),
            ProtectionFormula.DAMAGE_LOADER.directField(ConditionalDamageBlockModule::formula),
            ConditionalDamageBlockModule::new);
    private static final List<ModuleHook<?>> DEFAULT_HOOKS = HookProvider.defaultHooks(ModifierHooks.DAMAGE_BLOCK);
    private static final Map<LivingEntity, Integer> NEXT_REQUIEM = new WeakHashMap<>();

    @Override
    public boolean isDamageBlocked(
            IToolStackView tool, ModifierEntry modifier, EquipmentContext context, EquipmentSlot slot,
            DamageSource source, float amount) {
        boolean blocked = block.isDamageBlocked(tool, modifier, context, slot, source, amount)
                          && formula.apply(tool, modifier, context, context.getEntity(), slot, source, amount) > 0;
        if (blocked && !context.getLevel().isClientSide && DreamtinkerModifiers.Ids.requiem.equals(modifier.getId())){
            LivingEntity wearer = context.getEntity();
            // Repeated environmental hits stay blocked even while the previous glyphs are visible.
            if (wearer.tickCount >= NEXT_REQUIEM.getOrDefault(wearer, 0)){
                NEXT_REQUIEM.put(wearer, wearer.tickCount + 20);
                var point = S2CEntityLink.Endpoint.of(wearer);
                DNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> wearer),
                                      new S2CEntityLink(S2CEntityLink.Style.REQUIEM, List.of(point), point));
            }
        }
        return blocked;
    }

    @Override
    public List<ModuleHook<?>> getDefaultHooks() {
        return DEFAULT_HOOKS;
    }

    @Override
    public RecordLoadable<ConditionalDamageBlockModule> getLoader() {
        return LOADER;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder extends VariableFormula.Builder<Builder, ConditionalDamageBlockModule, ProtectionVariable> {
        private IJsonPredicate<DamageSource> source = DamageSourcePredicate.ANY;

        private Builder() {
            super(ProtectionFormula.VARIABLES);
        }

        public Builder source(IJsonPredicate<DamageSource> source) {
            this.source = source;
            return this;
        }

        @Override
        protected ConditionalDamageBlockModule build(ModifierFormula formula) {
            return new ConditionalDamageBlockModule(new BlockDamageSourceModule(source, condition),
                                                    new ProtectionFormula(formula, variables, percent));
        }
    }
}
