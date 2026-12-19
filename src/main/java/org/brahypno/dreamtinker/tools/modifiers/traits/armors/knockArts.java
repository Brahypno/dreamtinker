package org.brahypno.dreamtinker.tools.modifiers.traits.armors;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.TooltipFlag;
import net.minecraftforge.network.PacketDistributor;
import org.brahypno.dreamtinker.Dreamtinker;
import org.brahypno.dreamtinker.network.DNetwork;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import org.brahypno.esotericismtinker.library.modifiers.EsotericismTinkerHook;
import org.brahypno.esotericismtinker.library.modifiers.hook.ProjectileHurtHook;
import org.jetbrains.annotations.NotNull;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.armor.ModifyDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.display.TooltipModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import static net.minecraft.nbt.Tag.TAG_INT;

public class knockArts extends Modifier implements ModifyDamageModifierHook, MeleeDamageModifierHook, ProjectileHurtHook, TooltipModifierHook {
    public static final ResourceLocation TAG_KNOCK = Dreamtinker.getLocation("knock");
    private static final int KNOCK_INTERVAL = 7;
    private final Map<LivingEntity, Long> lastOpening = new WeakHashMap<>();

    public boolean isNoLevels() {
        return false;
    }

    @Override
    protected void registerHooks(ModuleHookMap.@NotNull Builder hookBuilder) {
        hookBuilder.addHook(this, ModifierHooks.MODIFY_HURT, ModifierHooks.MELEE_DAMAGE, ModifierHooks.MONSTER_MELEE_DAMAGE,
                            EsotericismTinkerHook.PROJECTILE_HURT, ModifierHooks.TOOLTIP);
        super.registerHooks(hookBuilder);
    }

    @Override
    public float modifyDamageTaken(
            IToolStackView tool, ModifierEntry modifier, EquipmentContext context, EquipmentSlot slotType,
            DamageSource source, float amount, boolean isDirectDamage) {
        int count = tool.getPersistentData().getInt(TAG_KNOCK) + 1;
        tool.getPersistentData().putInt(TAG_KNOCK, count);
        LivingEntity wearer = context.getEntity();
        if ((count == 1 || count % KNOCK_INTERVAL == 0) && wearer.level() instanceof ServerLevel level){
            // Multiple armor pieces can reach the same milestone on a single hit.
            long now = level.getGameTime();
            if (lastOpening.getOrDefault(wearer, Long.MIN_VALUE) != now){
                lastOpening.put(wearer, now);
                var endpoint = S2CEntityLink.Endpoint.of(wearer);
                DNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> wearer),
                                      new S2CEntityLink(S2CEntityLink.Style.KNOCK_ARTS, List.of(endpoint), endpoint));
            }
        }
        return amount;
    }

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float baseDamage, float damage) {
        return damage + tool.getPersistentData().getInt(TAG_KNOCK) * modifier.getLevel();
    }

    @Override
    public float modifyProjectileHurt(
            ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier, Projectile projectile,
            DamageSource source, @Nullable LivingEntity attacker, LivingEntity target, float amount) {
        return amount + persistentData.getInt(TAG_KNOCK) * modifier.getLevel();
    }

    @Override
    public void addTooltip(
            IToolStackView tool, @NotNull ModifierEntry modifier, @Nullable Player player, List<Component> tooltip,
            TooltipKey tooltipKey, TooltipFlag tooltipFlag) {
        if (tooltipKey.isShiftOrUnknown()){
            ModDataNBT nbt = tool.getPersistentData();
            if (nbt.contains(TAG_KNOCK, TAG_INT)){
                int count = nbt.getInt(TAG_KNOCK);
                tooltip.add(Component.translatable("modifier.dreamtinker.tooltip.knock_arts").append(String.valueOf(count))
                                     .withStyle(this.getDisplayName().getStyle()));
            }
        }
    }
}
