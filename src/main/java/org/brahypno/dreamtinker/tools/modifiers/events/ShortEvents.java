package org.brahypno.dreamtinker.tools.modifiers.events;

import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.event.entity.player.CriticalHitEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import org.brahypno.dreamtinker.Dreamtinker;
import org.brahypno.dreamtinker.common.DreamtinkerDamageTypes;
import org.brahypno.dreamtinker.common.DreamtinkerEffects;
import org.brahypno.dreamtinker.network.DNetwork;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import org.brahypno.dreamtinker.tools.DreamtinkerModifiers;
import org.brahypno.dreamtinker.tools.items.TNTArrow;
import org.brahypno.dreamtinker.utils.EquippedModifierSnapshot;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.brahypno.dreamtinker.config.DreamtinkerCachedConfig.homunculusGiftDiscount;
import static org.brahypno.esotericismtinker.utils.ETModifierCheck.ModifierInHand;

@Mod.EventBusSubscriber(modid = Dreamtinker.MODID)
public class ShortEvents {
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void ExplosionEvent(ExplosionEvent.Detonate event) {
        if (event.isCanceled())
            return;
        Explosion exp = event.getExplosion();
        if (exp.getDamageSource().is(DreamtinkerDamageTypes.force_to_explosion) && null != exp.getDamageSource().getDirectEntity() &&
            exp.getDamageSource().getDirectEntity() instanceof TNTArrow.TNTArrowEntity){
            event.getAffectedEntities().removeIf(Entity::isAlive);
        }
        if (null != exp.getDamageSource().getEntity())
            event.getAffectedEntities()
                 .removeIf(entity -> entity instanceof LivingEntity victim && victim.is(exp.getDamageSource().getEntity()) &&
                                     ModifierInHand(victim, DreamtinkerModifiers.ewige_widerkunft.getId()));

    }

    @SubscribeEvent
    public static void LivingVisibilityEvent(LivingEvent.LivingVisibilityEvent event) {
        if (event.isCanceled())
            return;
        int multi = revealedLevel(event.getEntity(), 2);
        if (0 < multi)
            event.modifyVisibility(Mth.clamp(0.5 * multi + 1.5, 1.0, 4.0));
        int hidden_multi = EquippedModifierSnapshot.getLevel(event.getEntity(), DreamtinkerModifiers.Ids.hidden_shape);
        if (0 < hidden_multi)
            event.modifyVisibility(0.25 + 0.75 * Math.pow(0.60, hidden_multi));
    }

    @SubscribeEvent
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof Mob mob))
            return;
        if (event.isCanceled())
            return;

        if (mob.hasEffect(DreamtinkerEffects.RealDarkness.get())){
            if (event.getNewTarget() != null){
                event.setCanceled(true);
                mob.setTarget(null);
            }
        }
        boolean is_otto = null != event.getNewTarget() && 0 < revealedLevel(event.getNewTarget(), 1);
        if (!is_otto){
            LivingEntity best = findBestRevealedTarget(mob);
            if (best == null)
                return;

            if (best.equals(event.getNewTarget()))
                return;
            event.setNewTarget(best);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void ShieldBlockEventEvent(ShieldBlockEvent event) {
        LivingEntity blocker = event.getEntity();
        if (event.isCanceled() || blocker.level().isClientSide)
            return;
        DamageSource source = event.getDamageSource();
        float damage = event.getBlockedDamage();
        if (0 < damage && source.getEntity() instanceof LivingEntity attacker){
            ItemStack activeStack = blocker.getUseItem();
            if (!activeStack.isEmpty() && activeStack.is(TinkerTags.Items.MODIFIABLE)){//Block amount already handled
                int sweet = ModifierUtil.getModifierLevel(activeStack, DreamtinkerModifiers.Ids.sweet_death);
                if (sweet > 0 && blocker.getTicksUsingItem() <= 60 * sweet){
                    float before = attacker.getHealth() + attacker.getAbsorptionAmount();
                    var sourceOfReflection = DreamtinkerDamageTypes.source(attacker.level().registryAccess(), DamageTypes.INDIRECT_MAGIC, null, blocker);
                    if (attacker.hurt(sourceOfReflection, damage * (0.25F * sweet)) && attacker.getHealth() + attacker.getAbsorptionAmount() < before){
                        showShieldField(blocker, attacker, S2CEntityLink.Style.SWEET_DEATH);
                    }
                }
                int kiss = ModifierUtil.getModifierLevel(activeStack, DreamtinkerModifiers.Ids.last_kiss);
                if (kiss > 0 && blocker.getTicksUsingItem() <= 60 * kiss){
                    AtomicInteger i = new AtomicInteger();
                    blocker.getActiveEffects().removeIf(effect -> effect.getEffect().getCategory() == MobEffectCategory.HARMFUL &&
                                                                  effect.isCurativeItem(new ItemStack(Items.MILK_BUCKET)) && i.getAndIncrement() < 2);
                    // Regeneration I needs 50 ticks to heal once.
                    int duration = kiss == 1 ? 50 : 40 * kiss;
                    if (blocker.addEffect(new MobEffectInstance(MobEffects.REGENERATION, duration, kiss - 1, false, false)))
                        showShieldField(blocker, attacker, S2CEntityLink.Style.LAST_KISS);
                }
            }
        }

    }

    private static void showShieldField(LivingEntity blocker, LivingEntity attacker, S2CEntityLink.Style style) {
        var shield = S2CEntityLink.Endpoint.of(blocker);
        var pos = shield.position();
        DNetwork.CHANNEL.send(PacketDistributor.NEAR.with(() ->
                new PacketDistributor.TargetPoint(pos.x, pos.y, pos.z, 40, blocker.level().dimension())),
                new S2CEntityLink(style, List.of(shield), S2CEntityLink.Endpoint.of(attacker)));
    }

    @SubscribeEvent
    public static void onMerchantMenuOpened(PlayerContainerEvent.Open e) {
        if (!(e.getContainer() instanceof MerchantMenu menu))
            return;

        // 你的判定：比如玩家/村民有某标签、状态或物品
        int homunculusGift = EquippedModifierSnapshot.getLevel(e.getEntity(), DreamtinkerModifiers.Ids.homunculusGift);
        if (homunculusGift <= 0)
            return;

        // 获取并修改当次会话的报价列表
        MerchantOffers offers = menu.getOffers();

        for (MerchantOffer o : offers) {
            int dec = Mth.floor(o.getBaseCostA().getCount() * homunculusGift * homunculusGiftDiscount.get());
            o.addToSpecialPriceDiff(-dec);
        }

        // 通知客户端刷新（必要时）
        menu.broadcastChanges();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onCritical(CriticalHitEvent event) {
        DreamtinkerModifiers.signal_axe.get().onCritical(event);
    }

    private static double getDetectionRadius(Mob mob) {
        // “发现/追踪范围”最贴近 follow range
        return mob.getAttributeValue(Attributes.FOLLOW_RANGE);
    }

    private static boolean preferDistanceFirst(Mob mob) {
        // 近战优先：没有远程接口就按距离优先
        return !(mob instanceof RangedAttackMob);
    }

    private static LivingEntity findBestRevealedTarget(Mob mob) {
        double radius = getDetectionRadius(mob);
        if (!(radius > 0))
            return null;

        AABB box = mob.getBoundingBox().inflate(radius);

        List<LivingEntity> candidates = mob.level().getEntitiesOfClass(
                LivingEntity.class,
                box,
                e -> e.isAlive()
                     && e != mob
                     && 0 < revealedLevel(e, 1)
                     && mob.canAttack(e)
                     && mob.hasLineOfSight(e) // 仍建议保留：避免隔墙点名
        );

        if (candidates.isEmpty())
            return null;

        boolean distanceFirst = preferDistanceFirst(mob);

        LivingEntity best = null;
        int bestAmp = Integer.MIN_VALUE;
        double bestDist2 = Double.MAX_VALUE;

        for (LivingEntity e : candidates) {
            int amp = revealedLevel(e, 1);
            double dist2 = mob.distanceToSqr(e);

            if (best == null){
                best = e;
                bestAmp = amp;
                bestDist2 = dist2;
                continue;
            }

            if (distanceFirst){
                // 近战：距离优先，同距离再比等级
                if (dist2 < bestDist2 || (dist2 == bestDist2 && amp > bestAmp)){
                    best = e;
                    bestAmp = amp;
                    bestDist2 = dist2;
                }
            }else {
                // 远程：等级优先，同等级再比距离
                if (amp > bestAmp || (amp == bestAmp && dist2 < bestDist2)){
                    best = e;
                    bestAmp = amp;
                    bestDist2 = dist2;
                }
            }
        }

        return best;
    }

    private static int revealedLevel(LivingEntity entity, int whimsyWeight) {
        return EquippedModifierSnapshot.getLevel(entity, DreamtinkerModifiers.Ids.golden_face)
               + whimsyWeight * EquippedModifierSnapshot.getLevel(entity, DreamtinkerModifiers.Ids.whimsy_face);
    }
}
