package org.brahypno.dreamtinker.tools.modifiers.traits.armors;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.network.PacketDistributor;
import org.brahypno.dreamtinker.Dreamtinker;
import org.brahypno.dreamtinker.network.DNetwork;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import org.jetbrains.annotations.NotNull;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.armor.ModifyDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.modules.technical.SlotInChargeModule;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.capability.TinkerDataCapability;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import static org.brahypno.dreamtinker.config.DreamtinkerCachedConfig.AbsorptionDefenseRate;

public class AbsorptionDefense extends Modifier implements ModifyDamageModifierHook {
    private static final net.minecraft.resources.ResourceLocation TRACKER = Dreamtinker.getLocation("absorption_defense");
    private static final TinkerDataCapability.TinkerDataKey<SlotInChargeModule.SlotInCharge> SLOT_KEY =
            TinkerDataCapability.TinkerDataKey.of(TRACKER);
    private final Map<DamageSource, PendingHit> pending = new WeakHashMap<>();

    private record PendingHit(int entityId, long tick, int level) {}

    public AbsorptionDefense() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, true, this::afterAbsorption);
    }

    @Override
    protected void registerHooks(ModuleHookMap.@NotNull Builder hookBuilder) {
        hookBuilder.addModule(new SlotInChargeModule(SLOT_KEY));
        hookBuilder.addHook(this, ModifierHooks.MODIFY_HURT);
        super.registerHooks(hookBuilder);
    }

    @Override
    public float modifyDamageTaken(IToolStackView tool, ModifierEntry modifier, EquipmentContext context, EquipmentSlot slotType, DamageSource source, float amount, boolean isDirectDamage) {
        int level = SlotInChargeModule.getLevel(context.getTinkerData(), SLOT_KEY, slotType);
        LivingEntity wearer = context.getEntity();
        if (level <= 0 || wearer.getAbsorptionAmount() <= 0)
            return amount;
        if (!wearer.level().isClientSide)
            pending.put(source, new PendingHit(wearer.getId(), wearer.level().getGameTime(), level));
        return amount * Math.max(0.1f, 1 - level * AbsorptionDefenseRate.get().floatValue());
    }

    // Forge fires this after armor and absorption, including hits that consume exactly the last golden heart.
    private void afterAbsorption(LivingDamageEvent event) {
        LivingEntity wearer = event.getEntity();
        if (wearer.level().isClientSide || pending.isEmpty())
            return;
        PendingHit hit = pending.remove(event.getSource());
        if (hit == null || hit.entityId() != wearer.getId() || hit.tick() != wearer.level().getGameTime())
            return;

        // Subtracting absorbed damage can leave a rounding residue even when damage reaches health.
        float remaining = wearer.getAbsorptionAmount();
        if (remaining > 0){
            if (event.getAmount() <= 0 || remaining > Math.ulp(event.getAmount()))
                return;
            wearer.setAbsorptionAmount(0);
        }
        if (event.getSource().getEntity() instanceof LivingEntity attacker)
            attacker.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, hit.level() * 20, hit.level()));
        var origin = event.getSource().getSourcePosition();
        var facing = origin == null ? wearer.position().add(wearer.getLookAngle()) : origin;
        var packet = new S2CEntityLink(S2CEntityLink.Style.ABSORPTION_BREAK, List.of(S2CEntityLink.Endpoint.of(wearer)),
                                       S2CEntityLink.Endpoint.fixed(facing));
        DNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> wearer), packet);
    }

    @Override
    public @NotNull List<Component> getDescriptionList() {
        return Arrays.asList(Component.translatable(this.getTranslationKey() + ".flavor").withStyle(ChatFormatting.ITALIC),
                             Component.translatable(this.getTranslationKey() + ".description",
                                                    String.format("%.0f%%", AbsorptionDefenseRate.get() * 100))
                                      .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public int getPriority() {
        return -DEFAULT_PRIORITY;
    }
}
