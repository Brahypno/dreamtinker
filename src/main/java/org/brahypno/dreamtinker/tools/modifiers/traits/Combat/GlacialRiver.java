package org.brahypno.dreamtinker.tools.modifiers.traits.Combat;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.PacketDistributor;
import org.brahypno.dreamtinker.network.DNetwork;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import org.jetbrains.annotations.NotNull;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MonsterMeleeHitModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;

import static org.brahypno.dreamtinker.config.DreamtinkerCachedConfig.*;

public class GlacialRiver extends Modifier implements MeleeDamageModifierHook, MonsterMeleeHitModifierHook {
    @Override
    protected void registerHooks(ModuleHookMap.@NotNull Builder hookBuilder) {
        hookBuilder.addHook(this, ModifierHooks.MELEE_DAMAGE, ModifierHooks.MONSTER_MELEE_DAMAGE, ModifierHooks.MONSTER_MELEE_HIT);
        super.registerHooks(hookBuilder);
    }

    public @NotNull List<Component> getDescriptionList(int level) {
        return Arrays.asList(Component.translatable(this.getTranslationKey() + ".flavor").withStyle(ChatFormatting.ITALIC),
                             Component.translatable(this.getTranslationKey() + ".description", glacialRiverPortion.get() * 100)
                                      .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float baseDamage, float damage) {
        return damage + drainNearbyHealth(context);
    }

    @Override
    public void onMonsterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damage) {
        drainNearbyHealth(context);
    }

    private static float drainNearbyHealth(ToolAttackContext context) {
        Level level = context.getLevel();
        LivingEntity attacker = context.getAttacker();
        List<S2CEntityLink.Endpoint> sources = new ArrayList<>();
        float damageBoost = 0;
        for (LivingEntity aoeTarget : level.getEntitiesOfClass(LivingEntity.class,
                                                               attacker.getBoundingBox().inflate(glacialRiverRange.get(), 0.25D, 5))) {
            if (aoeTarget.isAlliedTo(attacker))
                continue;
            float before = aoeTarget.getHealth();
            float nominalDrain = (float) (aoeTarget.getMaxHealth() * glacialRiverPortion.get());
            float after = before - nominalDrain;
            if (!glacialRiverKillPlayer.get() && aoeTarget instanceof Player && after < 1)
                after = 1;
            aoeTarget.setHealth(after);
            damageBoost += nominalDrain;
            if (level instanceof ServerLevel && aoeTarget != attacker && aoeTarget.getHealth() < before)
                sources.add(S2CEntityLink.Endpoint.of(aoeTarget));
        }
        if (level instanceof ServerLevel serverLevel && !sources.isEmpty()){
            var recipient = S2CEntityLink.Endpoint.of(attacker);
            var origin = recipient.position();
            var packet = new S2CEntityLink(S2CEntityLink.Style.GLACIAL_RIVER, sources, recipient);
            var server = serverLevel.getServer();
            // The hook also serves other attack paths. Queue one batch after its confirmed health writes.
            server.tell(new TickTask(server.getTickCount(), () -> DNetwork.CHANNEL.send(PacketDistributor.NEAR.with(
                    () -> new PacketDistributor.TargetPoint(origin.x, origin.y, origin.z, 32, serverLevel.dimension())), packet)));
        }
        return damageBoost;
    }
}
