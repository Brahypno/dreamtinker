package org.brahypno.dreamtinker.library.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.brahypno.dreamtinker.Dreamtinker;
import org.brahypno.dreamtinker.network.S2CDinosaurShockwavePacket;

import java.util.ArrayList;
import java.util.List;

@Mod.EventBusSubscriber(modid = Dreamtinker.MODID, value = Dist.CLIENT)
public final class DinosaurShockwaveVisuals {
    private static final int RING_INTERVAL = 3;
    private static final List<Ring> PENDING_RINGS = new ArrayList<>();

    private DinosaurShockwaveVisuals() {}

    public static void play(S2CDinosaurShockwavePacket effect) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null)
            return;
        double radius = Mth.clamp(effect.radius(), 0.5F, 16F);
        int count = Mth.clamp(effect.rings(), 1, 8);
        level.addParticle(ParticleTypes.CLOUD, effect.x(), effect.y(), effect.z(), 0, 0.04, 0);
        var impact = new BlockParticleOption(ParticleTypes.BLOCK, effect.state());
        for (int chip = 0; chip < 10; chip++)
            level.addParticle(impact, effect.x(), effect.y(), effect.z(), level.random.nextGaussian() * 0.12,
                              0.15 + level.random.nextDouble() * 0.12, level.random.nextGaussian() * 0.12);
        for (int i = 1; i <= count; i++){
            var ring = new Ring(level, effect, radius * i / count, level.getGameTime() + (i - 1) * RING_INTERVAL);
            if (i == 1)
                spawnRing(ring);
            else
                PENDING_RINGS.add(ring);
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING_RINGS.isEmpty())
            return;
        ClientLevel level = Minecraft.getInstance().level;
        PENDING_RINGS.removeIf(ring -> {
            if (ring.level() != level)
                return true;
            if (level.getGameTime() < ring.spawnAt())
                return false;
            spawnRing(ring);
            return true;
        });
    }

    private static void spawnRing(Ring ring) {
        ClientLevel level = ring.level();
        S2CDinosaurShockwavePacket effect = ring.effect();
        int points = Mth.clamp(Mth.ceil(Mth.TWO_PI * ring.radius() / 0.55), 14, 52);
        var random = level.random;
        double startAngle = random.nextDouble() * Mth.TWO_PI;
        for (int step = 0; step < points; step++){
            double angle = startAngle + Mth.TWO_PI * step / points;
            double x = effect.x() + Math.cos(angle) * ring.radius();
            double z = effect.z() + Math.sin(angle) * ring.radius();
            BlockPos ground = BlockPos.containing(x, effect.y() + 0.4, z);
            for (int depth = 0; depth < 3; depth++, ground = ground.below()){
                var state = level.getBlockState(ground);
                VoxelShape shape = state.getCollisionShape(level, ground);
                if (shape.isEmpty())
                    continue;
                double localX = x - ground.getX(), localZ = z - ground.getZ();
                double height = shape.max(Direction.Axis.Y, localX, localZ);
                if (height == Double.NEGATIVE_INFINITY)
                    continue;
                double y = ground.getY() + height + 0.06;
                var fragments = new BlockParticleOption(ParticleTypes.BLOCK, state);
                for (int chip = 0; chip < 3; chip++){
                    level.addParticle(fragments, x, y + chip * 0.11, z, 0, 0.14 + random.nextDouble() * 0.15, 0);
                }
                if (step % 3 == 0)
                    level.addParticle(ParticleTypes.CLOUD, x, y, z, 0, 0.035, 0);
                break;
            }
        }
    }

    private record Ring(ClientLevel level, S2CDinosaurShockwavePacket effect, double radius, long spawnAt) {}
}
