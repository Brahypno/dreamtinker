package org.brahypno.dreamtinker.tools.modifiers.traits.material.star_regulus;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;
import org.brahypno.dreamtinker.Dreamtinker;
import org.brahypno.dreamtinker.network.DNetwork;
import org.brahypno.dreamtinker.network.S2CAsOneRevival;
import org.brahypno.esotericismtinker.utils.ETModifierCheck;
import org.brahypno.esotericismtinker.utils.MessagesUtil;
import org.jetbrains.annotations.NotNull;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.armor.EquipmentChangeModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.armor.ModifyDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.behavior.ToolDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.build.ModifierRemovalHook;
import slimeknights.tconstruct.library.modifiers.hook.display.TooltipModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InventoryTickModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.KeybindInteractModifierHook;
import slimeknights.tconstruct.library.modifiers.modules.build.VolatileFlagModule;
import slimeknights.tconstruct.library.modifiers.modules.technical.SlotInChargeModule;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.IndestructibleItemEntity;
import slimeknights.tconstruct.library.tools.capability.TinkerDataCapability;
import slimeknights.tconstruct.library.tools.context.EquipmentChangeContext;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import javax.annotation.Nullable;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

import static net.minecraft.nbt.Tag.TAG_INT;
import static org.brahypno.dreamtinker.config.DreamtinkerConfig.*;
import static org.brahypno.esotericismtinker.utils.ETModifierCheck.getPossibleToolWithModifierTag;
import static org.brahypno.esotericismtinker.utils.ETModifierCheck.slots;


public class as_one extends Modifier implements EquipmentChangeModifierHook, ModifyDamageModifierHook, InventoryTickModifierHook, ToolDamageModifierHook, ModifierRemovalHook, TooltipModifierHook, KeybindInteractModifierHook {
    private final int as_one_life = AsOneRe.get();
    private static final int SECOND_THRESHOLD = AsOneT.get();
    private static final TinkerDataCapability.TinkerDataKey<SlotInChargeModule.SlotInCharge> SLOT_KEY =
            TinkerDataCapability.TinkerDataKey.of(Dreamtinker.getLocation("as_one"));

    private static final ResourceLocation TAG_AS_ONE = Dreamtinker.getLocation("as_one");
    private static final ResourceLocation TAG_LAST = Dreamtinker.getLocation("rev_back");
    private static final Set<ResourceLocation> CONFIG_BLACKLIST = new HashSet<>();
    private static boolean Blacklist_inited = false;

    private static final Map<Modes, Set<MobEffectCategory>> EFFECTS = Map.of(
            Modes.ALL, EnumSet.allOf(MobEffectCategory.class),
            Modes.NEG, EnumSet.of(MobEffectCategory.HARMFUL),
            Modes.NEU, EnumSet.of(MobEffectCategory.NEUTRAL),
            Modes.BEN, EnumSet.of(MobEffectCategory.BENEFICIAL),
            Modes.NEG_NEU, EnumSet.of(MobEffectCategory.HARMFUL, MobEffectCategory.NEUTRAL),
            Modes.NEU_BEN, EnumSet.of(MobEffectCategory.NEUTRAL, MobEffectCategory.BENEFICIAL),
            Modes.NEG_BEN, EnumSet.of(MobEffectCategory.HARMFUL, MobEffectCategory.BENEFICIAL)
    );
    private final ResourceLocation TAG_MOD = Dreamtinker.getLocation("as_one_mode");

    @Override
    protected void registerHooks(ModuleHookMap.@NotNull Builder hookBuilder) {
        hookBuilder.addHook(this, ModifierHooks.EQUIPMENT_CHANGE, ModifierHooks.MODIFY_HURT, ModifierHooks.INVENTORY_TICK, ModifierHooks.TOOL_DAMAGE,
                            ModifierHooks.REMOVE, ModifierHooks.TOOLTIP, ModifierHooks.ARMOR_INTERACT);
        hookBuilder.addModule(new SlotInChargeModule(SLOT_KEY));
        hookBuilder.addModule(new VolatileFlagModule(IndestructibleItemEntity.INDESTRUCTIBLE_ENTITY));
        super.registerHooks(hookBuilder);
    }

    @Override
    public boolean startInteract(IToolStackView tool, ModifierEntry modifier, Player player, EquipmentSlot slot, TooltipKey keyModifier) {
        if (player.level().isClientSide || EquipmentSlot.MAINHAND != slot)
            return false;
        if (player.isUsingItem())
            return false;
        ModDataNBT dataNBT = tool.getPersistentData();
        int mod = (dataNBT.getInt(TAG_MOD) + 1) % (Modes.values().length);
        dataNBT.putInt(TAG_MOD, mod);
        MessagesUtil.clientChat(Component.translatable("modifier.dreamtinker.tooltip.as_one_mode"
                                                 , Component.translatable("modifier.dreamtinker.tooltip.as_one" + "_" + mod))
                                         .withStyle(this.getDisplayName().getStyle()), false);
        return true;
    }

    {
        MinecraftForge.EVENT_BUS.addListener(this::onLivingDeath);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::onEffectApplicable);
    }

    @Override
    public void addTooltip(IToolStackView tool, @NotNull ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag) {
        if (tool instanceof ToolStack && tooltipKey.isShiftOrUnknown()){
            ModDataNBT nbt = tool.getPersistentData();
            int count = nbt.getInt(TAG_AS_ONE);
            if (count > 0){
                tooltip.add(Component.translatable("modifier.dreamtinker.tooltip.as_one").append(String.valueOf(count))
                                     .withStyle(this.getDisplayName().getStyle()));
            }
            int mod = nbt.getInt(TAG_MOD);
            tooltip.add(Component.translatable("modifier.dreamtinker.tooltip.as_one_mode"
                                         , Component.translatable("modifier.dreamtinker.tooltip.as_one" + "_" + mod))
                                 .withStyle(this.getDisplayName().getStyle()));
        }
    }

    @Override
    public void onEquip(IToolStackView tool, ModifierEntry modifier, EquipmentChangeContext context) {
        ModDataNBT nbt = tool.getPersistentData();
        if (!nbt.contains(TAG_AS_ONE, TAG_INT))
            nbt.putInt(TAG_AS_ONE, as_one_life);
    }

    public void onLivingDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel level) || event.isCanceled())
            return;
        ToolStack tool = getPossibleToolWithModifierTag(entity, this.getId(), TAG_AS_ONE);
        if (null == tool)
            return;
        ModDataNBT toolData = tool.getPersistentData();
        int count = toolData.getInt(TAG_AS_ONE);
        if (count <= 0)
            return;
        toolData.putInt(TAG_AS_ONE, --count);
        event.setCanceled(true);
        entity.deathTime = 0;
        entity.setHealth(Math.max(1F, entity.getMaxHealth() * 0.15F));
        entity.invulnerableTime = Math.max(entity.invulnerableTime, 360);
        entity.setRemainingFireTicks(0);     // 清火
        entity.fallDistance = 0.0F;          // 清坠落
        entity.setLastHurtByMob(null);       // 清仇恨，防止立刻被同一来源补刀
        entity.hurtMarked = true;            // 强制一次位置/生命同步

        // DeathHandler and other listeners can still revoke the resurrection before the event returns.
        int upperOffset = ThreadLocalRandom.current().nextInt(30, 61);
        S2CAsOneRevival visual = new S2CAsOneRevival(entity.position(), entity.getBbWidth(), entity.getBbHeight(), upperOffset);
        var server = level.getServer();
        server.tell(new TickTask(server.getTickCount(), () -> {
            if (event.isCanceled() && entity.isAlive() && entity.level() == level){
                DNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity), visual);
            }
        }));
    }

    @Override
    public void onInventoryTick(IToolStackView tool, ModifierEntry modifier, Level world, LivingEntity holder, int itemSlot, boolean isSelected, boolean isCorrectSlot, ItemStack stack) {
        if (world.isClientSide)
            return;
        long this_time;
        if ((this_time = world.getGameTime()) % 20 == 0){
            ModDataNBT toolData = tool.getPersistentData();
            int as_one_cnt = toolData.getInt(TAG_AS_ONE);
            if (as_one_cnt < 99){
                CompoundTag tag = toolData.contains(TAG_LAST) ? toolData.getCompound(TAG_LAST) : new CompoundTag();
                if (!tag.contains(TAG_LAST.getPath())){
                    tag.putLong(TAG_LAST.getPath(), this_time);
                    toolData.put(TAG_LAST, tag);
                }else if (tag.getLong(TAG_LAST.getPath()) + SECOND_THRESHOLD * 20L <= this_time){
                    tag.putLong(TAG_LAST.getPath(), this_time);
                    toolData.put(TAG_LAST, tag);
                    toolData.putInt(TAG_AS_ONE, as_one_cnt + 1);
                }
            }
            if (tool.isBroken())
                tool.setDamage(0);
        }
        Collection<MobEffectInstance> effects = holder.getActiveEffects();
        if (effects.isEmpty()){
            return;
        }
        List<MobEffectInstance> snapshot = effects.stream().filter(as_one::filterMobEffects).toList();
        Modes mode = Modes.fromInt(tool.getPersistentData().getInt(TAG_MOD));
        for (MobEffectInstance inst : snapshot) {
            int amp = inst.getAmplifier();
            if (amp < AsOneA.get()){
                MobEffect type = inst.getEffect();
                int duration = inst.getDuration();
                if (AsOneTT.get() < duration && EFFECTS.get(mode).contains(type.getCategory()))
                    holder.removeEffect(type);
            }
        }
    }

    private enum Modes {
        ALL(0),
        NEG(1),
        NEU(2),
        BEN(3),
        NEG_NEU(4),
        NEU_BEN(5),
        NEG_BEN(6);
        private final int id;

        Modes(int id) {
            this.id = id;
        }

        public static Modes fromInt(int id) {
            return switch (id) {
                case 0 -> ALL;
                case 1 -> NEG;
                case 2 -> NEU;
                case 3 -> BEN;
                case 4 -> NEG_NEU;
                case 5 -> NEU_BEN;
                case 6 -> NEG_BEN;
                default -> ALL; // 或抛异常
            };
        }

        public int getId() {
            return id;
        }
    }

    @Override
    public int onDamageTool(IToolStackView tool, ModifierEntry modifier, int amount, @org.jetbrains.annotations.Nullable LivingEntity holder) {return 0;}


    @Override
    public float modifyDamageTaken(IToolStackView tool, ModifierEntry modifier, EquipmentContext context, EquipmentSlot slotType, DamageSource source, float amount, boolean isDirectDamage) {
        int level = SlotInChargeModule.getLevel(context.getTinkerData(), SLOT_KEY, slotType);

        if (0 < level || ETModifierCheck.verifyIfOffArmor(tool, context)){
            level = Math.max(modifier.getLevel(), level);
            amount *= AsOneS.get().floatValue() / level;
            if (context.getEntity().getMaxHealth() < amount)
                context.getEntity().setAbsorptionAmount((float) (Math.min(amount, AsOneAB.get()) * 2.0f));
            return amount;
        }
        return amount;
    }

    @Override
    public Component onRemoved(IToolStackView tool, Modifier modifier) {
        tool.getPersistentData().remove(TAG_AS_ONE);
        tool.getPersistentData().remove(TAG_LAST);
        return null;
    }

    public static void loadConfigBlacklist(List<? extends String> ids) {
        CONFIG_BLACKLIST.clear();
        for (String s : ids) {
            try {CONFIG_BLACKLIST.add(new ResourceLocation(s));} catch (Exception ignored) {}
        }
    }

    public static boolean filterMobEffects(MobEffectInstance effect) {
        if (!Blacklist_inited){
            Blacklist_inited = true;
            loadConfigBlacklist(TheAsOneBlackList.get());
        }

        ResourceLocation key = ForgeRegistries.MOB_EFFECTS.getKey(effect.getEffect());
        return null != key &&
               !CONFIG_BLACKLIST.contains(key) && !key.getPath().contains("test") && !key.getPath().contains("ceshi");//exclude testing effect as well
    }

    public void onEffectApplicable(MobEffectEvent.Applicable event) {
        LivingEntity entity = event.getEntity();
        MobEffectInstance instance = event.getEffectInstance();

        if (entity.level().isClientSide || !filterMobEffects(instance))
            return;
        if (!asOneBlocksEffectInstance(instance))
            return;
        if (hasAsOneBlockingTool(entity, instance))
            event.setResult(Event.Result.DENY);
    }

    private boolean asOneBlocksEffectInstance(MobEffectInstance instance) {
        if (instance.getAmplifier() >= AsOneA.get())
            return false;
        return instance.getDuration() > AsOneTT.get();
    }

    private boolean hasAsOneBlockingTool(LivingEntity entity, MobEffectInstance instance) {
        for (EquipmentSlot slot : slots)
            if (asOneStackBlocks(entity.getItemBySlot(slot), instance))
                return true;

        if (entity instanceof Player player)
            for (ItemStack item : player.getInventory().items)
                if (asOneStackBlocks(item, instance))
                    return true;

        return false;
    }

    private boolean asOneStackBlocks(ItemStack stack, MobEffectInstance instance) {
        if (stack.isEmpty() || ModifierUtil.getModifierLevel(stack, this.getId()) <= 0)
            return false;

        Modes mode = Modes.fromInt(ModifierUtil.getPersistentInt(stack, TAG_MOD, 0));
        return EFFECTS.get(mode).contains(instance.getEffect().getCategory());
    }
}

