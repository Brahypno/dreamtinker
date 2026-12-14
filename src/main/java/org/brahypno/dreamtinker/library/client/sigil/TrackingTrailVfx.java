package org.brahypno.dreamtinker.library.client.sigil;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import org.brahypno.changelib.projectile.GuidanceProfile;
import org.brahypno.dreamtinker.Dreamtinker;
import org.brahypno.dreamtinker.library.client.DTRenderTypes;
import org.brahypno.dreamtinker.library.client.trail.DTClientTrail;
import org.brahypno.dreamtinker.library.client.trail.DTTrailRenderer;
import org.brahypno.dreamtinker.network.S2CEntityLink;

import java.util.HashMap;
import java.util.Map;

final class TrackingTrailVfx {
    private static final ResourceLocation TEXTURE = Dreamtinker.getLocation("textures/entity/narcissus_fluid_trail_mask.png");
    private static final Map<Integer, Flight> FLIGHTS = new HashMap<>();
    private static final Map<Integer, Long> LOCKS = new HashMap<>();

    private TrackingTrailVfx() {}

    static boolean isEmpty() {
        return FLIGHTS.isEmpty();
    }

    static void clear() {
        FLIGHTS.clear();
        LOCKS.clear();
    }

    static void play(ClientLevel level, S2CEntityLink message) {
        long now = level.getGameTime();
        for (var source : message.sources()){
            FLIGHTS.putIfAbsent(source.entityId(), new Flight(source, message.recipient().entityId(), now));
        }
    }

    static void tick(ClientLevel level, long now) {
        if (!LOCKS.isEmpty())
            LOCKS.values().removeIf(until -> now >= until);
        if (!FLIGHTS.isEmpty())
            FLIGHTS.values().removeIf(flight -> flight.finished(level, now));
    }

    static void render(PoseStack pose, MultiBufferSource.BufferSource buffer, Vec3 camera, float partialTick) {
        if (isEmpty())
            return;
        for (Flight flight : FLIGHTS.values()){
            Projectile arrow = flight.projectile;
            if (arrow == null || arrow.distanceToSqr(camera) > 48 * 48)
                continue;
            Vec3 origin = arrow.getPosition(partialTick).subtract(camera);
            pose.pushPose();
            pose.translate(origin.x, origin.y, origin.z);
            DTTrailRenderer.renderEntityTrailVolume(pose, buffer, arrow, partialTick, flight.trail, TEXTURE,
                                                    0xFF675298, 0.075F, 0.85F, 2, 0.47F);
            pose.popPose();
        }
        buffer.endBatch(DTRenderTypes.additiveTrail(TEXTURE));
    }

    private static final class Flight {
        private final DTClientTrail trail = new DTClientTrail(5);
        private final int id;
        private final int target;
        private final long start;
        private Projectile projectile;
        private boolean fading;

        private Flight(S2CEntityLink.Endpoint source, int target, long start) {
            id = source.entityId();
            this.target = target;
            this.start = start;
            sample(source.position());
        }

        private void sample(Vec3 position) {
            // A segment starting at the eye would fill the screen on release.
            if (position.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) < 4)
                trail.clear();
            else
                trail.tick(position);
        }

        private boolean finished(ClientLevel level, long now) {
            // The first steering update may reach the client before the spawn packet.
            boolean first = projectile == null;
            if (first){
                if (!(level.getEntity(id) instanceof Projectile spawned))
                    return now - start > 3;
                projectile = spawned;
            }
            Entity victim = level.getEntity(target);
            if (!fading){
                Vec3 velocity = projectile.getDeltaMovement();
                double range = GuidanceProfile.DEFAULT.lockRange();
                fading = projectile.isRemoved() || projectile.onGround() || velocity.lengthSqr() < 1.0E-8
                         || victim == null || !victim.isAlive() || now - start > 100
                         || projectile.distanceToSqr(victim) > range * range
                         || victim.getBoundingBox().getCenter().subtract(projectile.position()).dot(velocity) <= 0;
            }
            if (fading){
                trail.tickOnly();
                return trail.isEmpty();
            }
            sample(projectile.position());
            if (first && LOCKS.putIfAbsent(target, now + 10) == null && Minecraft.getInstance().options.particles().get() == ParticleStatus.ALL){
                double radius = victim.getBbWidth() * 0.55;
                for (int i = 0; i < 4; i++){
                    double angle = i * Math.PI / 2;
                    level.addParticle(ParticleTypes.ENCHANTED_HIT, victim.getX() + Math.cos(angle) * radius, victim.getY(0.82),
                                      victim.getZ() + Math.sin(angle) * radius, 0, 0.016, 0);
                }
            }
            return false;
        }
    }
}
