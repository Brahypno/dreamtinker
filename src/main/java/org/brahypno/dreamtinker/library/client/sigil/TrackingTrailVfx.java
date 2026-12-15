package org.brahypno.dreamtinker.library.client.sigil;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;
import org.brahypno.changelib.projectile.GuidanceProfile;
import org.brahypno.dreamtinker.Dreamtinker;
import org.brahypno.dreamtinker.library.client.DTRenderTypes;
import org.brahypno.dreamtinker.library.client.trail.DTClientTrail;
import org.brahypno.dreamtinker.library.client.trail.DTTrailRenderer;
import org.brahypno.dreamtinker.network.S2CEntityLink;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

final class TrackingTrailVfx {
    private static final ResourceLocation TEXTURE = Dreamtinker.getLocation("textures/entity/narcissus_fluid_trail_mask.png");
    private static final DustParticleOptions ROSE = new DustParticleOptions(new Vector3f(1, 0.27F, 0.57F), 0.92F);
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
            Flight active = FLIGHTS.get(source.entityId());
            boolean spirit = message.style() == S2CEntityLink.Style.SPIRIT_ACCELERATOR;
            int target = spirit ? -1 : message.recipient().entityId();
            // An arrow may acquire a guidance target after launch. Keep one trail for both modifiers.
            if (active == null || active.fading || (!spirit && active.target != target)){
                Flight next = new Flight(source, target, now, message.style() == S2CEntityLink.Style.LOVE_SHOOTING);
                if (active != null && !active.fading)
                    next.spirit = active.spirit;
                FLIGHTS.put(source.entityId(), next);
                active = next;
            }
            if (spirit && ModList.get().isLoaded("malum"))
                active.spirit = MalumTrail.create(message.extraData());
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
            if (flight.spirit != null && !flight.rose){
                DTTrailRenderer.renderEntityTrailVolume(pose, buffer, arrow, partialTick, flight.trail, TEXTURE,
                                                        flight.spirit.glow, 0.18F, 0.32F, 2, 0.3F);
            }
            if (flight.rose){
                DTTrailRenderer.renderEntityTrailVolume(pose, buffer, arrow, partialTick, flight.trail, TEXTURE,
                                                        0xFF39102F, 0.21F, 0.5F, 2, 0.33F);
            }
            int core = flight.rose ? 0xFFB43561 : flight.spirit != null ? flight.spirit.core : 0xFF675298;
            DTTrailRenderer.renderEntityTrailVolume(pose, buffer, arrow, partialTick, flight.trail, TEXTURE,
                                                    core, flight.rose ? 0.057F : 0.075F, 0.85F, 2, 0.47F);
            pose.popPose();
        }
        buffer.endBatch(DTRenderTypes.additiveTrail(TEXTURE));
        var mc = Minecraft.getInstance();
        if (mc.options.particles().get() != ParticleStatus.ALL)
            return;
        var view = mc.gameRenderer.getMainCamera();
        for (Flight flight : FLIGHTS.values()){
            if (flight.rose && flight.projectile != null && flight.projectile.distanceToSqr(camera) < 32 * 32)
                flight.starlight(buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE), pose.last().pose(),
                                 camera, view.getLeftVector(), view.getUpVector(), partialTick);
        }
    }

    private static void starPoint(VertexConsumer out, Matrix4f matrix, Vec3 center, Vector3f axis, float size, int color, int alpha) {
        out.vertex(matrix, (float) center.x + axis.x() * size, (float) center.y + axis.y() * size, (float) center.z + axis.z() * size)
           .color(color >> 16 & 255, color >> 8 & 255, color & 255, alpha).endVertex();
    }

    private static void diamond(VertexConsumer out, Matrix4f matrix, Vec3 center, Vector3f wide, Vector3f thin, float size, int color, int alpha) {
        starPoint(out, matrix, center, wide, size, color, alpha / 3);
        starPoint(out, matrix, center, thin, size * 0.24F, 0xFFF3FC, alpha);
        starPoint(out, matrix, center, wide, -size, color, alpha / 3);
        starPoint(out, matrix, center, thin, -size * 0.24F, 0xFFF3FC, alpha);
    }

    record Spirit(int core, int glow, BiConsumer<ClientLevel, Vec3> wisp) {}

    private static final class Flight {
        private Spirit spirit;
        private final DTClientTrail trail;
        private final int id;
        private final int target;
        private final long start;
        private Projectile projectile;
        private final boolean rose;
        private boolean fading;
        private Vec3 lastPosition;

        private Flight(S2CEntityLink.Endpoint source, int target, long start, boolean rose) {
            id = source.entityId();
            this.target = target;
            this.start = start;
            this.rose = rose;
            trail = new DTClientTrail(rose ? 8 : 5);
            sample(source.position());
        }

        private void starlight(VertexConsumer out, Matrix4f matrix, Vec3 camera, Vector3f left, Vector3f up, float partialTick) {
            // Tick endpoints stay fixed as the trail sheds old samples. Drift away from those
            // anchors so the glints linger in the wake instead of sliding with the arrow.
            for (DTClientTrail.Point point : trail.points()){
                float age = point.getAge();
                if (age < 1 || age != (int) age)
                    continue;
                Vec3 anchor = point.getRawPosition();
                double phase = id * 1.97 + anchor.x * 3.19 + anchor.z * 2.43 + anchor.y * 1.71;
                float t = (age - 1 + partialTick) / trail.lifespan();
                float pulse = (float) Math.sin(Math.PI * t);
                float size = pulse * (0.094F + 0.046F * (float) Math.cos(phase * 1.63));
                double drift = 0.08 + 0.38 * t;
                Vec3 center = anchor.subtract(camera).add(Math.cos(phase) * drift, Math.sin(phase) * drift + t * 0.16,
                                                         Math.sin(phase * 2) * drift);
                int tint = Math.sin(phase) > 0 ? 0xFF73B4 : 0xCA9BFF;
                int alpha = (int) (245 * pulse);
                diamond(out, matrix, center, up, left, size, tint, alpha);
                diamond(out, matrix, center, left, up, size * 0.8F, tint, alpha);
            }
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
            Entity victim = target < 0 ? null : level.getEntity(target);
            if (!fading){
                Vec3 velocity = projectile.getDeltaMovement();
                fading = projectile.isRemoved() || projectile.onGround() || velocity.lengthSqr() < 1.0E-8 || now - start > 100;
                // Embedded arrows can retain nonzero velocity even after they stop moving.
                if (spirit != null){
                    Vec3 current = projectile.position();
                    fading |= lastPosition != null && current.distanceToSqr(lastPosition) < 1.0E-8;
                    lastPosition = current;
                }
                if (target >= 0){
                    double range = GuidanceProfile.DEFAULT.lockRange();
                    fading |= victim == null || !victim.isAlive() || projectile.distanceToSqr(victim) > range * range
                              || victim.getBoundingBox().getCenter().subtract(projectile.position()).dot(velocity) <= 0;
                }
            }
            if (fading){
                trail.tickOnly();
                return trail.isEmpty();
            }
            sample(projectile.position());
            if (spirit != null && !trail.isEmpty() && Minecraft.getInstance().options.particles().get() == ParticleStatus.ALL
                && projectile.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) < 32 * 32)
                spirit.wisp.accept(level, projectile.position());
            if (first && victim != null && LOCKS.putIfAbsent(target, now + 10) == null && Minecraft.getInstance().options.particles().get() == ParticleStatus.ALL){
                double radius = victim.getBbWidth() * 0.55;
                for (int i = 0; i < 4; i++){
                    double angle = i * Math.PI / 2;
                    level.addParticle(rose ? ROSE : ParticleTypes.ENCHANTED_HIT, victim.getX() + Math.cos(angle) * radius, victim.getY(0.82),
                                      victim.getZ() + Math.sin(angle) * radius, 0, 0.016, 0);
                }
            }
            return false;
        }
    }
}
