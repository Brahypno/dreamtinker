package org.brahypno.dreamtinker.library.client.sigil;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.ModList;
import org.brahypno.dreamtinker.library.compat.ars_nouveau.ManaShieldVisuals;
import org.brahypno.dreamtinker.Dreamtinker;
import org.brahypno.dreamtinker.common.DreamtinkerEffects;
import org.brahypno.dreamtinker.library.client.DTRenderTypes;
import org.brahypno.dreamtinker.library.client.DeathShredderVfx;
import org.brahypno.dreamtinker.library.client.ToolTintVisuals;
import org.brahypno.dreamtinker.library.client.WolfMaterialChangeVisuals;
import org.brahypno.dreamtinker.library.compat.legendary_monsters.AnnihilatorArmorVisuals;
import org.brahypno.dreamtinker.library.compat.legendary_monsters.AnnihilationBurstVisuals;
import org.brahypno.dreamtinker.library.compat.legendary_monsters.MonstrousShockVisuals;
import org.brahypno.dreamtinker.library.compat.legendary_monsters.MossySymbiosisVisuals;
import org.brahypno.dreamtinker.library.compat.legendary_monsters.WitheringChargeVisuals;
import org.brahypno.dreamtinker.tools.modifiers.traits.Compat.legendary_monsters.LegendaryMonstersCompatModifiers.MonstrousAnchorForce;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

@Mod.EventBusSubscriber(modid = Dreamtinker.MODID, value = Dist.CLIENT)
public final class EntityLinkClient {
    private static final int DURATION = 22;
    private static final int OPHELIA_DURATION = 36;
    private static final int SOUL_FLIGHT_TICKS = 14;
    private static final int CORONA_DURATION = 16;
    private static final List<Link> ACTIVE = new ArrayList<>();
    private static ClientLevel activeLevel;

    private EntityLinkClient() {}

    private static void driftingSand(ClientLevel level, S2CEntityLink.Endpoint endpoint) {
        var mc = Minecraft.getInstance();
        var sand = new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState());
        Entity target = level.getEntity(endpoint.entityId());
        double width = target == null ? 0.3 : target.getBbWidth() * 0.5;
        double height = target == null ? 0.6 : target.getBbHeight() * 0.32;
        int count = mc.options.particles().get() == ParticleStatus.ALL ? 22 : 9;
        for (int i = 0; i < count; i++){
            double angle = level.random.nextDouble() * Math.PI * 2;
            double x = Math.cos(angle), z = Math.sin(angle);
            Vec3 pos = endpoint.position().add(x * width, (level.random.nextDouble() - 0.6) * height, z * width);
            Particle grain = mc.particleEngine.createParticle(sand, pos.x, pos.y, pos.z, 0, 0, 0);
            if (grain != null){
                grain.scale(0.299F + level.random.nextFloat() * 0.184F);
                double speed = 0.025 + level.random.nextDouble() * 0.045;
                grain.setParticleSpeed(x * speed, level.random.nextDouble() * 0.05 - 0.015, z * speed);
                grain.setLifetime(9 + level.random.nextInt(7));
            }
        }
    }

    private static void stoneHeart(ClientLevel level, S2CEntityLink.Endpoint wearer, boolean feeding) {
        var mc = Minecraft.getInstance();
        var camera = mc.gameRenderer.getMainCamera();
        boolean first = !camera.isDetached() && camera.getEntity() == level.getEntity(wearer.entityId());
        Vec3 center = wearer.position().add(0, -0.18, 0);
        var dark = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLACKSTONE.defaultBlockState());
        var vein = new BlockParticleOption(ParticleTypes.BLOCK, (feeding ? Blocks.RAW_GOLD_BLOCK : Blocks.ANDESITE).defaultBlockState());
        int count = mc.options.particles().get() == ParticleStatus.ALL ? (first ? 12 : 30) : (first ? 6 : 12);
        double start = level.random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < count; i++){
            double angle = start + (i / 3) * Math.PI * 6 / count + level.random.nextDouble() * 0.22;
            Vec3 radial = first ? Vec3.directionFromRotation(0, camera.getYRot() + (i % 2 == 0 ? 1 : -1) * (22 + level.random.nextFloat() * 24))
                                : new Vec3(Math.cos(angle), 0, Math.sin(angle));
            Vec3 point = center.add(radial.scale((feeding ? 1.05 : 0.43) + (first ? 0.32 : 0))).add(0, level.random.nextDouble() * 0.65 - 0.38, 0);
            Particle chip = mc.particleEngine.createParticle(i % 3 == 0 ? vein : dark, point.x, point.y, point.z, 0, 0, 0);
            if (chip != null){
                if (first)
                    chip.scale(0.36F);
                double speed = feeding ? -0.105 : 0.12;
                chip.setParticleSpeed(radial.x * speed, 0.16 + level.random.nextDouble() * 0.08, radial.z * speed);
                chip.setLifetime(6 + level.random.nextInt(3));
            }
        }
    }

    private static void requiem(ClientLevel level, Vec3 center) {
        var mc = Minecraft.getInstance();
        int count = mc.options.particles().get() == ParticleStatus.ALL ? 22 : 12;
        double start = level.random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < count; i++){
            double angle = start + i * Math.PI * 2 / count;
            double radius = 0.85 + level.random.nextDouble() * 0.25;
            Vec3 point = center.add(Math.cos(angle) * radius, level.random.nextDouble() * 0.72 - 0.1, Math.sin(angle) * radius);
            Particle glyph = mc.particleEngine.createParticle(ParticleTypes.ENCHANT, point.x, point.y, point.z, 0, 0.18, 0);
            if (glyph != null){
                glyph.setColor(0.92F + level.random.nextFloat() * 0.08F, 0F, 0.025F);
                glyph.setLifetime(13 + level.random.nextInt(8));
            }
        }
    }

    private static void arcaneHit(ClientLevel level, Vec3 center) {
        var mc = Minecraft.getInstance();
        int count = mc.options.particles().get() == ParticleStatus.ALL ? 10 : 5;
        double start = level.random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < count; i++){
            double angle = start + i * 2 * Math.PI / count;
            double radius = i % 2 == 0 ? 0.85 : 0.68;
            // Enchantment glyphs start at the supplied offset and drift back to their origin.
            Particle glyph = mc.particleEngine.createParticle(ParticleTypes.ENCHANT, center.x, center.y + 0.28, center.z,
                                                             Math.cos(angle) * radius, Math.sin(angle * 2) * 0.34, Math.sin(angle) * radius);
            if (glyph != null){
                glyph.setColor(1.0F, i % 2 == 0 ? 0.69F : 0.86F, i % 2 == 0 ? 0.4F : 0.67F);
                glyph.scale(1.45F);
                glyph.setLifetime(10 + level.random.nextInt(4));
            }
        }
    }

    private static void wildenImpact(ClientLevel level, Vec3 from, Vec3 contact) {
        Vec3 forward = contact.subtract(from).normalize();
        Vec3 side = new Vec3(-forward.z, 0, forward.x).normalize();
        if (side.lengthSqr() == 0)
            side = new Vec3(1, 0, 0);
        Vec3 up = forward.cross(side);
        int count = Minecraft.getInstance().options.particles().get() == ParticleStatus.ALL ? 16 : 8;
        double start = level.random.nextDouble() * Math.PI;
        for (int i = 0; i < count; i++){
            double angle = start + i * Math.PI * 2 / count;
            Vec3 radial = side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
            Vec3 pos = contact.add(radial.scale(0.32 + level.random.nextDouble() * 0.08));
            Vec3 speed = radial.scale(0.16).add(forward.scale(0.12));
            level.addParticle(ParticleTypes.POOF, pos.x, pos.y, pos.z, speed.x, speed.y, speed.z);
            if (i % 2 == 0)
                level.addParticle(ParticleTypes.CRIT, contact.x, contact.y, contact.z, speed.x * 2, speed.y * 2, speed.z * 2);
        }
    }

    public static void play(S2CEntityLink message) {
        ClientLevel level = Minecraft.getInstance().level;
        updateLevel(level);
        if (level == null)
            return;
        if (message.style() == S2CEntityLink.Style.AS_SAND){
            driftingSand(level, message.recipient());
            return;
        }
        if (message.style() == S2CEntityLink.Style.STONE_HEART_BLOCK || message.style() == S2CEntityLink.Style.STONE_HEART_FEED){
            stoneHeart(level, message.recipient(), message.style() == S2CEntityLink.Style.STONE_HEART_FEED);
            return;
        }
        if (message.style() == S2CEntityLink.Style.ARCANE_HIT){
            arcaneHit(level, message.recipient().position());
            return;
        }
        if (message.style() == S2CEntityLink.Style.REQUIEM){
            requiem(level, message.recipient().position());
            return;
        }
        if (message.style() == S2CEntityLink.Style.WILDEN_CHARGE){
            for (var source : message.sources())
                wildenImpact(level, source.position(), message.recipient().position());
            return;
        }
        if (message.style() == S2CEntityLink.Style.SILKY_CRYSTAL || message.style() == S2CEntityLink.Style.ARMOR_SHATTER
            || message.style() == S2CEntityLink.Style.HEALTH_SHATTER){
            for (var source : message.sources())
                crystalShatter(level, source.position(), message.recipient().position(), message.style());
            return;
        }
        if (message.style() == S2CEntityLink.Style.MANA_SHIELD){
            if (ModList.get().isLoaded("ars_nouveau"))
                ManaShieldVisuals.play(level, message);
            return;
        }
        if (message.style() == S2CEntityLink.Style.VIEW_TRACING || message.style() == S2CEntityLink.Style.LOVE_SHOOTING
            || message.style() == S2CEntityLink.Style.SPIRIT_ACCELERATOR){
            TrackingTrailVfx.play(level, message);
            return;
        }
        if (message.style() == S2CEntityLink.Style.ACHERON){
            if (level.getEntity(message.recipient().entityId()) instanceof Player player)
                ToolTintVisuals.acheron(player, message.extraData() == 1);
            return;
        }
        if (message.style() == S2CEntityLink.Style.WOLF_MATERIAL_CHANGE){
            WolfMaterialChangeVisuals.play(message.recipient().entityId(), message.extraData());
            return;
        }
        if (message.style() == S2CEntityLink.Style.ANNIHILATION_BURST){
            AnnihilationBurstVisuals.play(level, message);
            return;
        }
        if (message.style() == S2CEntityLink.Style.WITHERING_CHARGE){
            WitheringChargeVisuals.play(level, message);
            if (level.getEntity(message.recipient().entityId()) instanceof Player player)
                ChargePose.start(player, message.extraData());
            return;
        }
        if (message.style() == S2CEntityLink.Style.MONSTROUS_SHOCK){
            MonstrousShockVisuals.play(level, message.recipient().position());
            return;
        }
        if (message.style() == S2CEntityLink.Style.MOSSY_SYMBIOSIS)
            MossySymbiosisVisuals.play(level, message.recipient());
        if (message.style() == S2CEntityLink.Style.MONSTROUS_ANCHOR){
            MonstrousShockVisuals.play(level, message.recipient().position(), MonstrousAnchorForce.RADIUS);
            // Only the newly stunned targets need a persistent visual.
        }
        if (message.style() == S2CEntityLink.Style.SAW_CUT || message.style() == S2CEntityLink.Style.SAW_OVERHEAT){
            DeathShredderVfx.playContact(level, message);
            return;
        }
        long now = level.getGameTime();
        if (message.style() == S2CEntityLink.Style.FOUNDATION_HARVEST || message.style() == S2CEntityLink.Style.ARROW_HARVEST){
            FoundationHarvestVfx.play(message, now);
            return;
        }
        for (var source : message.sources()){
            boolean alreadyPlaying = ACTIVE.stream().anyMatch(link -> link.start == now
                    && link.style == message.style()
                    && sameEndpoint(link.from, source) && sameEndpoint(link.to, message.recipient()));
            if (!alreadyPlaying){
                if (message.style().isPupalOmen())
                    ACTIVE.removeIf(link -> link.style.isPupalOmen() && sameEndpoint(link.from, source));
                if (message.style().isCollapseTransition())
                    ACTIVE.removeIf(link -> link.style.isCollapseTransition() && sameEndpoint(link.from, source));
                if (message.style().isRainbow())
                    ACTIVE.removeIf(link -> link.style.isRainbow() && sameEndpoint(link.from, source));
                if (message.style().isHourglass())
                    ACTIVE.removeIf(link -> link.style.isHourglass() && sameEndpoint(link.from, source));
                if (message.style().isDew())
                    ACTIVE.removeIf(link -> link.style.isDew() && sameEndpoint(link.from, source));
                if (message.style().isOathMark())
                    ACTIVE.removeIf(link -> link.style.isOathMark() && sameEndpoint(link.from, source));
                Particle[] motes = null;
                if (message.style() == S2CEntityLink.Style.DESOLATION_RING){
                    Vec3 p = source.position();
                    for (int i = 0; i < 14; i++){
                        double angle = i * Math.PI / 7;
                        level.addParticle(ParticleTypes.REVERSE_PORTAL, p.x + Math.cos(angle) * 0.84, p.y + 0.08,
                                          p.z + Math.sin(angle) * 0.84, 0, 0.16 + level.random.nextDouble() * 0.4, 0);
                    }
                }
                if (message.style() == S2CEntityLink.Style.ANCIENT_COUNTERSPIKE)
                    AncientCounterspikeVfx.impact(level, source.position(), message.recipient().position());
                if (message.style() == S2CEntityLink.Style.MOSSY_SYMBIOSIS)
                    motes = new Particle[Minecraft.getInstance().options.particles().get() == ParticleStatus.ALL ? 4 : 1];
                if (message.style() == S2CEntityLink.Style.BURDEN_BEARER && level.getEntity(message.recipient().entityId()) instanceof LivingEntity holder){
                    var effect = holder.getEffect(DreamtinkerEffects.BurdenBearer.get());
                    int count = effect == null ? 2 : Math.min(4, effect.getAmplifier() + 2);
                    motes = new Particle[Minecraft.getInstance().options.particles().get() == ParticleStatus.ALL ? count : 1];
                }
                if (message.style().isOpenSoul()){
                    boolean rescue = message.style() == S2CEntityLink.Style.OPEN_SOUL_RESCUE;
                    boolean full = Minecraft.getInstance().options.particles().get() == ParticleStatus.ALL;
                    motes = new Particle[rescue ? (full ? 12 : 4) : (full ? 3 : 1)];
                }
                if (message.style() == S2CEntityLink.Style.EXILES_FAULTY){
                    boolean full = Minecraft.getInstance().options.particles().get() == ParticleStatus.ALL;
                    if ((message.extraData() & S2CEntityLink.EXILES_CUT) != 0)
                        exilesCut(level, source.position(), message.recipient().position(), full);
                    if ((message.extraData() & S2CEntityLink.EXILES_RETURN) != 0)
                        motes = new Particle[full ? 4 : 2];
                }
                if (message.style() == S2CEntityLink.Style.SOUL_BLESSING){
                    Minecraft minecraft = Minecraft.getInstance();
                    boolean fullDetail = minecraft.options.particles().get() == ParticleStatus.ALL
                            && source.position().distanceToSqr(minecraft.gameRenderer.getMainCamera().getPosition()) <= 24 * 24;
                    motes = new Particle[fullDetail ? 4 : 2];
                    spawnSoulFragments(level, source.position());
                }
                if (message.style() == S2CEntityLink.Style.SUNLESS)
                    spawnCoronaEmbers(level, source.position(), message.recipient().position().subtract(source.position()));
                if (message.style() == S2CEntityLink.Style.SOLAR_AWAY)
                    solarPulse(level, source.position(), message.recipient().position());
                if (message.style() == S2CEntityLink.Style.CROSSING_BURST)
                    CrossingVfx.spawnBurstSnow(level, source.position());
                if (message.style() == S2CEntityLink.Style.SOUL_RAGE)
                    SoulRageVfx.spawnWisps(level, source.position());
                if (message.style() == S2CEntityLink.Style.COUNTER_BLAST){
                    Vec3 center = source.position();
                    var mc = Minecraft.getInstance();
                    Particle flash = mc.particleEngine.createParticle(ParticleTypes.EXPLOSION,
                            center.x, center.y + 1, center.z, 0, 0, 0);
                    if (flash != null && mc.getCameraEntity() == level.getEntity(source.entityId()))
                        flash.scale(0.30F);
                }
                if (message.style() == S2CEntityLink.Style.DOOM_TRACK)
                    SignetVfx.spawnRuinDust(level, source.position(), level.getEntity(source.entityId()));
                ACTIVE.add(new Link(source, message.recipient(), message.style(), now, motes));
            }
        }
    }

    // Each swell travels through the hit point. Its lip overtakes the water below, then folds down.
    private static void voidWave(VertexConsumer out, Matrix4f matrix, Vec3 center, Vec3 across, Vec3 travel, Vec3 up,
                                 float age, boolean backlash, boolean reduced, int seed) {
        int steps = reduced || backlash ? 16 : 32;
        float phase = seed * 2.39F;
        for (int wave = 0; wave < (backlash ? 2 : 3); wave++){
            float time = (age - wave * 3) / 15;
            if (time <= 0 || time >= 1)
                continue;
            float swell = Mth.sin(time * Mth.PI);
            float advance = time * 1.45F - 1.13F + wave * 0.46F;
            float lean = wave == 1 ? -0.36F : 0.27F;
            float height = wave == 1 ? 1.15F : 0.74F;
            Vec3 lastFoot = null, lastFace = null, lastCrest = null, lastLip = null;
            int lastAlpha = 0, lastFoam = 0;
            for (int i = 0; i <= steps; i++){
                float u = 2F * i / steps - 1;
                float ripple = Mth.sin(9 * u + phase + wave * 2 - age * 0.28F);
                float chop = Mth.sin(23 * u + phase + age * 0.42F + wave) * Mth.cos(14 * u - age * 0.21F);
                float envelope = (1 - u * u) * swell;
                float lift = height * envelope * (0.95F + 0.21F * ripple + 0.13F * chop);
                float curl = Mth.clamp(time * 2 - 0.48F + ripple * 0.16F, 0, 1);
                float depth = advance + lean * u + 0.39F * u * u + 0.09F * ripple;
                Vec3 base = center.add(across.scale(u * (1.18 + 0.58 * time) + 0.18 * wave - 0.19))
                                  .add(travel.scale(depth)).add(up.scale(0.07 * ripple));
                Vec3 foot = base.subtract(travel.scale(0.61 * envelope)).subtract(up.scale(0.32 * envelope));
                Vec3 face = base.add(up.scale(0.49 * lift)).subtract(travel.scale(0.12 * envelope));
                Vec3 crest = base.add(up.scale(lift)).add(travel.scale(0.34 * curl * envelope));
                Vec3 lip = crest.add(travel.scale((0.07 + 0.23 * curl) * envelope))
                                .subtract(up.scale((0.055 + 0.43 * curl * curl) * lift));
                int alpha = (int) ((backlash ? 160 : 218) * Math.min(1, 2 * envelope) * swell);
                int foam = (int) (alpha * Mth.clamp(0.31F + chop + 0.42F * ripple, 0, 1));
                if (i > 0){
                    vertex(out, matrix, lastFoot, 0x07051C, 0);
                    vertex(out, matrix, foot, 0x07051C, 0);
                    vertex(out, matrix, face, 0x090822, alpha);
                    vertex(out, matrix, lastFace, 0x090822, lastAlpha);
                    vertex(out, matrix, lastFace, 0x090822, lastAlpha);
                    vertex(out, matrix, face, 0x090822, alpha);
                    vertex(out, matrix, crest, 0x11617A, alpha);
                    vertex(out, matrix, lastCrest, 0x11617A, lastAlpha);
                    vertex(out, matrix, lastCrest, 0x81D9DC, lastFoam);
                    vertex(out, matrix, crest, 0x81D9DC, foam);
                    vertex(out, matrix, lip, 0x194568, alpha / 2);
                    vertex(out, matrix, lastLip, 0x194568, lastAlpha / 2);
                }
                if (!reduced && foam > 80 && i % 3 == 0){
                    Vec3 spray = lip.add(up.scale(0.16 * swell + 0.12 * ripple)).add(travel.scale(0.18 * time));
                    rayRibbon(out, matrix, spray, spray.add(up.scale(0.052)), across.scale(0.026), 0xA4E6E0, foam);
                }
                lastFoot = foot;
                lastFace = face;
                lastCrest = crest;
                lastLip = lip;
                lastAlpha = alpha;
                lastFoam = foam;
            }
        }
    }

    private static void drawStunStars(VertexConsumer out, Matrix4f matrix, Vec3 center, Vec3 left, Vec3 up, float age) {
        int alpha = (int) (255 * Mth.clamp((DURATION - age) / 7, 0, 1));
        for (int i = 0; i < 3; i++){
            double angle = age * 0.32 + i * Mth.TWO_PI / 3;
            Vec3 star = center.add(0.42 * Math.cos(angle), 0.08 * Math.sin(angle * 2), 0.42 * Math.sin(angle));
            double size = 0.095 + 0.025 * Math.sin(angle + age * 0.4);
            rayRibbon(out, matrix, star.subtract(left.scale(size)), star.add(left.scale(size)), up.scale(size * 0.36), 0xFFB72E, alpha);
            rayRibbon(out, matrix, star.subtract(up.scale(size)), star.add(up.scale(size)), left.scale(size * 0.36), 0xFFF1A2, alpha);
        }
    }

    private static void drawShieldField(VertexConsumer out, Matrix4f matrix, Vec3 from, Vec3 to, float age, boolean reduced, boolean self, boolean inward) {
        Vec3 direction = to.subtract(from).normalize();
        Vec3 right = direction.cross(new Vec3(0, 1, 0)).normalize();
        if (right.lengthSqr() < 0.01)
            right = new Vec3(1, 0, 0);
        Vec3 up = right.cross(direction);
        double distance = from.distanceTo(to);
        double reach = Math.min(distance * 0.45, self ? 1.05 : 0.73);
        Vec3 shield = from.add(direction.scale(reach)).add(up.scale(self ? 0.33 : 0.06));
        double scale = self ? 0.56 : 1.14;
        double fade = inward ? Mth.clamp((22 - age) / 9, 0, 1) : Mth.clamp((15 - age) / 6, 0, 1);
        int rim = inward ? 0xFF87A8 : 0xFF4A08;
        int shadow = inward ? 0xC33776 : 0xE60902;
        int light = inward ? 0xFFD4CB : 0xFFAB19;
        int highlight = inward ? 0xFFF7F0 : 0xFFF5A8;
        for (int band = 0; band < 6; band++){
            if (reduced && (band == 1 || band == 3))
                continue;
            double t = age - band * 1.12;
            if (t <= 0)
                break;
            double contraction = Mth.clamp(t / 16, 0, 1);
            double radius = scale * (inward ? (1 - contraction * contraction) * (1 - band * 0.14)
                                            : (1 - Math.exp(-t * 0.27)) * (1 - band * 0.136));
            if (radius <= 0)
                continue;
            double pulse = Math.exp(-Math.pow((t - 4) / 2.4, 2));
            Vec3 center = inward ? shield.add(direction.scale(0.28 * (1 - contraction))) : shield.add(direction.scale(0.11 * pulse));
            if (!inward && band == 5)
                center = center.lerp(to, Mth.clamp((age - 7) / 3.5, 0, 1));
            int alpha = (int) (fade * (165 + 90 * pulse) * Math.min(1, t));
            if (inward)
                alpha *= Math.min(1, (1 - contraction) * 3);
            double width = Math.min(radius, scale * (0.095 + 0.038 * pulse));
            for (int i = 0; i < 8; i++){
                double a = (i + 0.5) * Math.PI / 4;
                double b = (i + 1.5) * Math.PI / 4;
                Vec3 left = right.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
                Vec3 next = right.scale(Math.cos(b)).add(up.scale(Math.sin(b)));
                Vec3 start = center.add(left.scale(radius));
                Vec3 end = center.add(next.scale(radius));
                vertex(out, matrix, start, rim, alpha);
                vertex(out, matrix, end, rim, alpha);
                vertex(out, matrix, center.add(next.scale(radius - width)), shadow, alpha / 6);
                vertex(out, matrix, center.add(left.scale(radius - width)), shadow, alpha / 6);
                vertex(out, matrix, start, light, alpha);
                vertex(out, matrix, end, light, alpha);
                vertex(out, matrix, end.add(next.scale(width * 0.22)), highlight, alpha);
                vertex(out, matrix, start.add(left.scale(width * 0.22)), highlight, alpha);
            }
        }
    }
    private static void drawUndertow(VertexConsumer out, Matrix4f matrix, Curve curve, boolean reduced) {
        double head = curve.age / 12.0;
        double start = Math.max(0, head - 0.83);
        double end = Math.min(1, head);
        int steps = reduced ? 14 : 30;
        Vec3 previous = curve.undertow(start);
        Vec3 lastEdge = Vec3.ZERO;
        for (int i = 1; i <= steps; i++){
            double t = Mth.lerp((double) i / steps, start, end);
            double flow = head - t;
            double swell = Math.sqrt(Math.max(0, Math.sin(flow * Math.PI / 0.83)));
            Vec3 point = curve.undertow(t);
            double width = swell * (0.083 + 0.028 * Math.cos(flow * 19));
            Vec3 edge = curve.across.scale(width);
            vertex(out, matrix, previous.add(lastEdge), 0x103A50, 220);
            vertex(out, matrix, previous.subtract(lastEdge), 0x030313, 248);
            vertex(out, matrix, point.subtract(edge), 0x030313, 248);
            vertex(out, matrix, point.add(edge), 0x103A50, 220);
            if (!reduced && Math.sin(flow * 33) > 0.2)
                rayRibbon(out, matrix, previous.add(lastEdge), point.add(edge), edge.scale(0.13), 0x6EC5BE, 184);
            previous = point;
            lastEdge = edge;
        }
    }

    private static void drawFoxBlessing(VertexConsumer out, Matrix4f matrix, Vec3 origin, float progress, boolean reduced) {
        double bloom = 1 - Math.pow(1 - progress, 6);
        int alpha = (int) (255 * Math.min(1, (1 - progress) * 2));
        Vec3 center = origin.add(0, 0.045 + 0.08 * progress, 0);
        double radius = 0.58 + 0.50 * bloom;
        for (int i = 0; i < 32; i++){
            double a = i * Mth.TWO_PI / 32;
            double b = (i + 1) * Mth.TWO_PI / 32;
            Vec3 radial = new Vec3(Math.cos(a), 0, Math.sin(a));
            Vec3 tangent = new Vec3(-radial.z, 0, radial.x);
            Vec3 next = new Vec3(Math.cos(b), 0, Math.sin(b));
            if (i % 8 == 0){
                Vec3 pad = center.add(radial.scale(radius - 0.085));
                pawPixel(out, matrix, pad, radial.scale(0.085), tangent.scale(0.12), alpha);
                for (int toe = -3; toe <= 3; toe += 2){
                    Vec3 pos = pad.add(radial.scale(Math.abs(toe) == 1 ? 0.21 : 0.13)).add(tangent.scale(toe * 0.065));
                    pawPixel(out, matrix, pos, radial.scale(0.059), tangent.scale(0.046), alpha);
                }
            } else if (i % 8 != 7){
                vertex(out, matrix, center.add(radial.scale(radius)), 0xFFE998, alpha);
                vertex(out, matrix, center.add(next.scale(radius)), 0xFFE998, alpha);
                vertex(out, matrix, center.add(next.scale(radius - 0.13)), 0xFF671D, 0);
                vertex(out, matrix, center.add(radial.scale(radius - 0.13)), 0xFF671D, 0);
            }
            if (!reduced && i % 4 == 2){
                Vec3 ember = center.add(radial.scale(radius * 0.83)).add(0, progress * (0.6 + i % 5 * 0.17), 0);
                rayRibbon(out, matrix, ember, ember.add(0, 0.12, 0), tangent.scale(0.055), 0xFFAA42, alpha);
            }
        }
    }

    private static void pawPixel(VertexConsumer out, Matrix4f matrix, Vec3 center, Vec3 length, Vec3 width, int alpha) {
        vertex(out, matrix, center.add(length).add(width), 0xFFF6CB, alpha);
        vertex(out, matrix, center.add(length).subtract(width), 0xFFF6CB, alpha);
        vertex(out, matrix, center.subtract(length).subtract(width), 0xFF9137, alpha);
        vertex(out, matrix, center.subtract(length).add(width), 0xFF9137, alpha);
    }

    private static void drawCounterBlast(VertexConsumer out, Matrix4f matrix, Vec3 origin, double radius, float progress, boolean reduced) {
        double fade = 1 - progress;
        double front = radius * (1 - fade * fade);
        int alpha = (int) (245 * Math.min(1, fade * 2.5));
        int steps = reduced ? 24 : 48;
        Vec3 center = origin.add(0, 0.18 + 0.66 * fade, 0);
        for (int i = 0; i < steps; i++){
            double a = Mth.TWO_PI * i / steps;
            double b = Mth.TWO_PI * (i + 1) / steps;
            Vec3 left = new Vec3(Math.cos(a), 0, Math.sin(a));
            Vec3 right = new Vec3(Math.cos(b), 0, Math.sin(b));
            Vec3 start = center.add(left.scale(front));
            Vec3 end = center.add(right.scale(front));
            double width = Math.min(front, (0.53 + 0.14 * Math.sin(i * 2.4)) * Math.sqrt(fade));
            vertex(out, matrix, start, 0x96E8E0, alpha);
            vertex(out, matrix, end, 0x96E8E0, alpha);
            vertex(out, matrix, end.subtract(right.scale(width)).add(0, width * 0.45, 0), 0x448DAD, 0);
            vertex(out, matrix, start.subtract(left.scale(width)).add(0, width * 0.45, 0), 0x448DAD, 0);
            rayRibbon(out, matrix, start, end, new Vec3(0, 0.066 * fade, 0), 0xECFFFD, alpha);
            if (!reduced && i % 3 == 0){
                Vec3 tail = start.subtract(left.scale(width * 1.5)).add(0, width * (0.4 + i % 5 * 0.26), 0);
                rayRibbon(out, matrix, tail, start, right.subtract(left).scale(0.37 * fade), 0xAAFFF4, alpha);
            }
        }
    }

    private static void cinderStrike(VertexConsumer out, Matrix4f matrix, Vec3 impact, float age) {
        Vec3 facing = impact.normalize().reverse();
        Vec3 right = new Vec3(-facing.z, 0, facing.x).normalize();
        if (right.lengthSqr() == 0)
            right = new Vec3(1, 0, 0);
        Vec3 up = right.cross(facing);
        Vec3 center = impact.add(facing.scale(Math.min(0.42, impact.length() * 0.2)));
        // A short downward blow, followed by a compact flash at the point of contact.
        double drop = Mth.clamp(age / 2.0, 0, 1);
        double fade = 1 - Mth.clamp((age - 2) / 5.0, 0, 1);
        Vec3 tip = center.add(up.scale(0.72 * (1 - drop * drop)));
        Vec3 top = tip.add(up.scale(0.79 * fade));
        rayRibbon(out, matrix, top, tip, right.scale(0.115 * fade), 0xFF5316, (int) (220 * fade));
        rayRibbon(out, matrix, top.lerp(tip, 0.18), tip, right.scale(0.054 * fade), 0xFFF4AF, (int) (255 * fade));
        if (age < 2)
            return;
        double burst = Math.min(1, (age - 1) / 2.0) * fade;
        for (int i = 0; i < 4; i++){
            double angle = Math.PI * (i * 0.5 + 0.25);
            Vec3 axis = right.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
            Vec3 edge = axis.cross(facing);
            Vec3 end = center.add(axis.scale(0.47 * burst));
            rayRibbon(out, matrix, center, end, edge.scale(0.095 * burst), 0xFF791B, (int) (255 * fade));
            rayRibbon(out, matrix, center, center.lerp(end, 0.76), edge.scale(0.058 * burst), 0xFFF9CA, (int) (255 * fade));
        }
    }

    private static void cinderSparks(Minecraft minecraft, Vec3 point) {
        ClientLevel level = minecraft.level;
        int count = minecraft.options.particles().get() == ParticleStatus.ALL ? 14 : 5;
        for (int i = 0; i < count; i++){
            double x = level.random.nextGaussian() * 0.18;
            double y = level.random.nextDouble() * 0.32;
            double z = level.random.nextGaussian() * 0.18;
            if (i % 3 == 0){
                level.addParticle(ParticleTypes.SMALL_FLAME, point.x, point.y, point.z, x, y, z);
            }else {
                Particle spark = minecraft.particleEngine.createParticle(ParticleTypes.CRIT, point.x, point.y, point.z, x, y, z);
                if (spark != null)
                    spark.setColor(1, 0.58f + level.random.nextFloat() * 0.35f, 0.14f);
            }
        }
    }

    private static int duration(S2CEntityLink.Style style) {
        return switch (style) {
            case FOX_BLESSING, WOLF_WONDER -> 15;
            case SOLAR_AWAY -> 1;
            case ABSORPTION_BREAK -> 15;
            case HELLFORGED_EDGE, HELLFORGED_WARD -> 14;
            case HELLFORGED_MINING -> 9;
            case LIVING_ARMOR_UPGRADE -> 22;
            case ANCIENT_COUNTERSPIKE -> 5;
            case SWEET_DEATH -> 15;
            case LAST_KISS -> 22;
            case COUNTER_BLAST -> 11;
            case VOID_WAVE -> 21;
            case CINDER_CASCADE -> 7;
            case VOID_REENACTMENT -> 5;
            case ECHO_DEFENCE -> 6;
            case RAINBOW_LIGHTS -> 13;
            case DOOM_RAY -> 15;
            case SUNLESS -> CORONA_DURATION;
            case OATH_FRACTURE -> 14;
            case DESPAIR_RAIN, DEW_BURST -> 14;
            case OPHELIA -> OPHELIA_DURATION;
            case HOURGLASS_AMPLIFY -> 12;
            case HOURGLASS_REDUCE -> 16;
            case DUSK -> 17;
            case SIGNET_FROST, SIGNET_SOLAR, DOOM_TRACK -> 16;
            case SOUL_RAGE -> 20;
            case ANNIHILATOR_SUPERNOVA -> 10;
            default -> DURATION;
        };
    }

    private static boolean sameEndpoint(S2CEntityLink.Endpoint first, S2CEntityLink.Endpoint second) {
        return first.entityId() == second.entityId()
                && (first.entityId() >= 0 || first.position().equals(second.position()));
    }

    private static void updateLevel(ClientLevel level) {
        if (activeLevel != level){
            ACTIVE.clear();
            ChargePose.clear();
            ToolTintVisuals.clearAcheron();
            FoundationHarvestVfx.clear();
            TrackingTrailVfx.clear();
            activeLevel = level;
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END)
            return;
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        updateLevel(level);
        if (level == null)
            return;
        long now = level.getGameTime();
        FoundationHarvestVfx.tick(level, now);
        TrackingTrailVfx.tick(level, now);
        ChargePose.tick(minecraft, now);
        ToolTintVisuals.tickAcheron(now);
        ACTIVE.removeIf(link -> now - link.start >= duration(link.style));
        for (Link link : ACTIVE){
            if (link.style == S2CEntityLink.Style.SWEET_DEATH && now - link.start == 10)
                cinderSparks(minecraft, link.to.position());
            if (link.style == S2CEntityLink.Style.CINDER_CASCADE && now - link.start == 2)
                cinderSparks(minecraft, link.from.position().add(0, 0.25, 0));
            if (link.style == S2CEntityLink.Style.VOID_REENACTMENT)
                VoidEchoVfx.emit(minecraft, link.from.position(), (int) (now - link.start));
            if (link.style == S2CEntityLink.Style.ECHO_DEFENCE){
                long age = now - link.start;
                if (age == 1 || age == 3 || (age == 5 && minecraft.options.particles().get() == ParticleStatus.ALL)){
                    Vec3 point = link.from.position().lerp(link.to.position(), (age - 1) * 0.34);
                    Particle wave = minecraft.particleEngine.createParticle(ParticleTypes.SONIC_BOOM, point.x, point.y, point.z, 0, 0, 0);
                    if (wave != null)
                        wave.scale(0.13f + age * 0.035f);
                }
            }
            if (link.motes != null)
                moveSoulMotes(minecraft.particleEngine, level, link, now - link.start);
            if (link.style == S2CEntityLink.Style.ANNIHILATOR_SUPERNOVA
                && level.getEntity(link.from.entityId()) instanceof Player player){
                AnnihilatorArmorVisuals.spawnShell(player);
            }
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES
            || (ACTIVE.isEmpty() && FoundationHarvestVfx.isEmpty() && TrackingTrailVfx.isEmpty()))
            return;
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || level != activeLevel)
            return;

        Vec3 camera = event.getCamera().getPosition();
        var buffer = minecraft.renderBuffers().bufferSource();
        Matrix4f matrix = event.getPoseStack().last().pose();
        TrackingTrailVfx.render(event.getPoseStack(), buffer, camera, event.getPartialTick());
        if (!FoundationHarvestVfx.isEmpty()){
            FoundationHarvestVfx.render(buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE), matrix, camera,
                                        level.getGameTime(), event.getPartialTick());
        }
        boolean reduced = minecraft.options.particles().get() != ParticleStatus.ALL;
        for (Link link : ACTIVE){
            if (link.style == S2CEntityLink.Style.ANNIHILATOR_SUPERNOVA || link.style == S2CEntityLink.Style.BURDEN_BEARER
                || link.style == S2CEntityLink.Style.ECHO_DEFENCE || link.style == S2CEntityLink.Style.MOSSY_SYMBIOSIS
                || link.style == S2CEntityLink.Style.VOID_REENACTMENT || link.style == S2CEntityLink.Style.SOLAR_AWAY
                || link.style == S2CEntityLink.Style.EXILES_FAULTY)
                continue;
            float partialTick = event.getPartialTick();
            float age = level.getGameTime() - link.start + partialTick;
            if (age < 0 || age >= duration(link.style))
                continue;
            if (link.style == S2CEntityLink.Style.DESOLATION_RING){
                Vec3 center = link.from.position().subtract(camera).add(0, 0.035, 0);
                if (center.lengthSqr() < 32 * 32)
                    drawDesolation(buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE), matrix, center,
                                   age / duration(link.style), reduced);
                continue;
            }
            if (link.style == S2CEntityLink.Style.ABSORPTION_BREAK){
                Vec3 center = link.from.position().subtract(camera);
                if (center.lengthSqr() < 32 * 32)
                    drawAbsorptionBreak(buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE), matrix, center,
                                        link.to.position().subtract(link.from.position()), age, reduced);
                continue;
            }
            if (link.style == S2CEntityLink.Style.LIVING_ARMOR_UPGRADE){
                if (level.getEntity(link.from.entityId()) instanceof Player wearer && wearer.distanceToSqr(camera) < 32 * 32
                    && ModList.get().isLoaded("bloodmagic"))
                    HellforgedVfx.drawUpgrade(buffer, matrix, wearer.getPosition(partialTick).subtract(camera), age / duration(link.style));
                continue;
            }
            if (link.style == S2CEntityLink.Style.HELLFORGED_EDGE || link.style == S2CEntityLink.Style.HELLFORGED_WARD
                || link.style == S2CEntityLink.Style.HELLFORGED_MINING){
                if (link.from.position().distanceToSqr(camera) < 32 * 32 && ModList.get().isLoaded("bloodmagic"))
                    HellforgedVfx.draw(buffer, matrix, camera, link.style, link.from.position(), link.to.position(), age / duration(link.style));
                continue;
            }
            if (link.style == S2CEntityLink.Style.ANCIENT_COUNTERSPIKE){
                if (level.getEntity(link.from.entityId()) instanceof LivingEntity holder && holder.distanceToSqr(camera) < 32 * 32)
                    AncientCounterspikeVfx.render(event.getPoseStack(), camera, holder, partialTick, age);
                continue;
            }
            if (link.style == S2CEntityLink.Style.KNOCK_ARTS){
                Entity wearer = level.getEntity(link.from.entityId());
                if (wearer != null && wearer.distanceToSqr(camera) < 32 * 32){
                    boolean first = event.getCamera().getEntity() == wearer && !event.getCamera().isDetached();
                    Vec3 left = new Vec3(event.getCamera().getLeftVector());
                    Vec3 up = new Vec3(event.getCamera().getUpVector());
                    Vec3 center = wearer.getPosition(partialTick).subtract(camera).add(0, wearer.getBbHeight() * 0.63, 0);
                    center = first ? new Vec3(event.getCamera().getLookVector()).scale(1.4).add(left.scale(0.63)).subtract(up.scale(0.16))
                                   : center.subtract(center.normalize().scale(wearer.getBbWidth() * 0.75));
                    double size = first ? 0.24 : 0.48;
                    drawKnock(buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE), matrix, center,
                              left.scale(size), up.scale(size), age / duration(link.style));
                }
                continue;
            }
            if (link.style == S2CEntityLink.Style.WOLF_WONDER){
                Entity target = level.getEntity(link.from.entityId());
                if (target != null && target.distanceToSqr(camera) <= 32 * 32){
                    float progress = age / duration(link.style);
                    Vec3 center = target.getPosition(partialTick).subtract(camera).add(0, target.getBbHeight() * 0.68, 0);
                    if (target == event.getCamera().getEntity() || center.lengthSqr() < 0.5)
                        continue;
                    // Place the eclipse behind the silhouette so the victim stays visible.
                    center = center.add(center.normalize().scale(target.getBbWidth() * 0.6));
                    var pose = event.getPoseStack();
                    pose.pushPose();
                    pose.translate(center.x, center.y, center.z);
                    pose.mulPose(event.getCamera().rotation());
                    float radius = Mth.clamp(target.getBbHeight() * 0.49F, 0.6F, 1.65F);
                    pose.scale(radius, radius, radius);
                    drawEclipse(buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE), pose.last().pose(), progress, reduced);
                    pose.popPose();
                }
                continue;
            }
            if (link.style == S2CEntityLink.Style.MONSTROUS_ANCHOR){
                Entity target = level.getEntity(link.from.entityId());
                if (target != null && target.isAlive() && target.distanceToSqr(camera) <= 32 * 32){
                    Vec3 center = target.getPosition(partialTick).subtract(camera).add(0, target.getBbHeight() + 0.3, 0);
                    drawStunStars(buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE), matrix, center,
                                  new Vec3(event.getCamera().getLeftVector()), new Vec3(event.getCamera().getUpVector()), age);
                }
                continue;
            }
            if (link.style == S2CEntityLink.Style.FOX_BLESSING){
                Vec3 origin = link.from.position();
                if (origin.distanceToSqr(camera) <= 32 * 32)
                    drawFoxBlessing(buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE), matrix, origin.subtract(camera),
                                    age / duration(link.style), reduced);
                continue;
            }
            if (link.style == S2CEntityLink.Style.COUNTER_BLAST){
                Vec3 origin = link.from.position();
                if (origin.distanceToSqr(camera) <= 40 * 40)
                    drawCounterBlast(buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE), matrix, origin.subtract(camera),
                                     origin.distanceTo(link.to.position()), age / duration(link.style), reduced);
                continue;
            }
            if (link.style == S2CEntityLink.Style.VOID_WAVE){
                Vec3 point = position(level, link.from, partialTick).subtract(camera);
                if (point.lengthSqr() <= 40 * 40){
                    boolean backlash = link.from.entityId() == link.to.entityId();
                    Entity victim = level.getEntity(link.from.entityId());
                    boolean self = victim != null && event.getCamera().getEntity() == victim && !event.getCamera().isDetached();
                    Vec3 direction = link.from.position().subtract(link.to.position()).multiply(1, 0, 1);
                    if (direction.lengthSqr() < 0.001)
                        direction = victim == null ? new Vec3(0, 0, 1) : Vec3.directionFromRotation(0, victim.getYRot()).reverse();
                    Vec3 travel = direction.normalize();
                    Vec3 across = new Vec3(-travel.z, 0, travel.x);
                    Vec3 up = new Vec3(0, 1, 0);
                    double height = victim == null ? 1.8 : victim.getBbHeight();
                    double scale = backlash ? 0.54 : Mth.clamp(height * 0.45, 0.65, 1.16);
                    Vec3 center = point.subtract(up.scale(height * 0.37));
                    if (self){
                        travel = new Vec3(event.getCamera().getLookVector()).reverse();
                        across = new Vec3(event.getCamera().getLeftVector());
                        up = new Vec3(event.getCamera().getUpVector());
                        center = travel.scale(-1.15).add(up.scale(-0.72)).add(across.scale(0.59));
                        scale = 0.35;
                    }
                    voidWave(buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE), matrix, center, across.scale(scale),
                             travel.scale(scale), up.scale(scale), age, backlash, reduced, link.from.entityId());
                }
                continue;
            }
            if (link.style == S2CEntityLink.Style.CINDER_CASCADE){
                Vec3 impact = link.from.position().add(0, 0.25, 0).subtract(camera);
                if (impact.lengthSqr() <= 40 * 40)
                    cinderStrike(buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE), matrix, impact, age);
                continue;
            }
            if (link.style == S2CEntityLink.Style.DESPAIR_RAIN){
                Vec3 feet = link.to.position().subtract(camera);
                if (feet.lengthSqr() <= 40 * 40){
                    Entity target = level.getEntity(link.from.entityId());
                    double width = target == null ? 0.6 : target.getBbWidth();
                    double height = target == null ? 1.8 : target.getBbHeight();
                    Vec3 right = Vec3.directionFromRotation(0, event.getCamera().getYRot() + 90);
                    drawDespairRain(buffer.getBuffer(RAIN), matrix, feet, right,
                                    width, height, age, reduced);
                }
                continue;
            }
            if (link.style == S2CEntityLink.Style.OPHELIA){
                Vec3 from = link.from.position().subtract(camera);
                if (from.lengthSqr() <= 40 * 40)
                    drawOphelia(buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE), matrix, from, age);
                continue;
            }
            Vec3 from = position(level, link.from, partialTick).subtract(camera);
            if (link.style.isOpenSoul()){
                if (link.style == S2CEntityLink.Style.OPEN_SOUL_RESCUE && from.lengthSqr() <= 40 * 40)
                    drawSoulSeal(buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE), matrix, from, age < 16 ? 13 - age * 0.8f : (age - 16) * 2.2f);
                continue;
            }
            if (link.style.isHourglass()){
                if (from.lengthSqr() <= 40 * 40 && level.getEntity(link.from.entityId()) instanceof LivingEntity wearer){
                    boolean first = event.getCamera().getEntity() == wearer && !event.getCamera().isDetached();
                    Vec3 right = first ? new Vec3(-1, 0, 0) : Vec3.directionFromRotation(0, event.getCamera().getYRot() + 90);
                    Vec3 center = first ? new Vec3(0, 0, 0.72) : from.add(0, -wearer.getBbHeight() * 0.1, 0);
                    Matrix4f plane = first ? new Matrix4f(matrix).rotate(event.getCamera().rotation()) : matrix;
                    drawHourglass(buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE), plane, center, right,
                                  link.style, age / duration(link.style), first, reduced);
                }
                continue;
            }
            if (link.style.isDew()){
                if (from.lengthSqr() <= 40 * 40 && level.getEntity(link.from.entityId()) instanceof LivingEntity wearer)
                    DewVfx.render(buffer, event.getPoseStack(), from, wearer, partialTick, age,
                                  link.style == S2CEntityLink.Style.DEW_BURST, reduced);
                continue;
            }
            if (link.style.isOathMark()){
                if (from.lengthSqr() <= 40 * 40)
                    SignetVfx.drawOathMark(buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE), matrix, from,
                                           level.getEntity(link.from.entityId()), age, link.style == S2CEntityLink.Style.OATH_FRACTURE);
                continue;
            }
            if (link.style == S2CEntityLink.Style.SOUL_RAGE){
                if (from.lengthSqr() <= 40 * 40 && level.getEntity(link.from.entityId()) instanceof LivingEntity wearer && wearer.isAlive()){
                    SoulRageVfx.render(buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE), matrix, from, wearer, age);
                }
                continue;
            }
            if (link.style == S2CEntityLink.Style.RAINBOW_LIGHTS){
                Vec3 impact = link.from.position().subtract(camera);
                Entity target = level.getEntity(link.from.entityId());
                if (impact.lengthSqr() <= 40 * 40){
                    boolean first = !event.getCamera().isDetached() && event.getCamera().getEntity() == level.getEntity(link.to.entityId());
                    RainbowCatcherVfx.splitLight(buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE), matrix, impact,
                                                link.to.position().subtract(link.from.position()), target, age, reduced, first);
                }
                continue;
            }
            if (link.style.isRainbow()){
                if (from.lengthSqr() <= 40 * 40){
                    Entity wearer = level.getEntity(link.from.entityId());
                    double load = link.to.position().y - link.from.position().y;
                    RainbowCatcherVfx.render(buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE), matrix, from,
                                             wearer, partialTick, age, load, link.style == S2CEntityLink.Style.RAINBOW_SETTLE);
                }
                continue;
            }
            if (link.style == S2CEntityLink.Style.OBOL_EXECUTION){
                if (from.lengthSqr() <= 40 * 40){
                    Vec3 facing = link.to.position().subtract(link.from.position()).normalize();
                    ObolVfx.render(buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE), matrix, from, facing, age);
                }
                continue;
            }
            if (link.style.isCollapseTransition()){
                if (from.lengthSqr() <= 40 * 40 && level.getEntity(link.from.entityId()) instanceof LivingEntity wearer && wearer.isAlive()){
                    MetamorphosisVfx.renderBody(buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE), matrix,
                                               from, wearer, partialTick, age, link.style == S2CEntityLink.Style.COLLAPSE_ENTER);
                }
                continue;
            }
            if (link.style == S2CEntityLink.Style.COLLAPSE_FROST || link.style == S2CEntityLink.Style.COLLAPSE_FIRE){
                if (from.lengthSqr() <= 40 * 40){
                    MetamorphosisVfx.renderField(buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE), matrix, from,
                                                link.to.position().subtract(link.from.position()), age,
                                                link.style == S2CEntityLink.Style.COLLAPSE_FROST);
                }
                continue;
            }
            if (link.style.isPupalOmen()){
                if (from.lengthSqr() <= 40 * 40 && level.getEntity(link.from.entityId()) instanceof LivingEntity wearer && wearer.isAlive()){
                    var core = buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE);
                    PupalOmenVfx.render(core, matrix, from, wearer, partialTick, age / DURATION, link.style,
                                         wearer == event.getCamera().getEntity() && !event.getCamera().isDetached());
                }
                continue;
            }
            Vec3 to = position(level, link.to, partialTick).subtract(camera);
            if (link.style == S2CEntityLink.Style.SIGNET_FROST || link.style == S2CEntityLink.Style.SIGNET_SOLAR
                || link.style == S2CEntityLink.Style.DOOM_TRACK){
                if (from.lengthSqr() <= 40 * 40){
                    Entity target = level.getEntity(link.from.entityId());
                    Vec3 facing = link.to.position().subtract(link.from.position()).normalize();
                    var core = buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE);
                    SignetVfx.render(core, matrix, from, facing, target, age, link.style);
                }
                continue;
            }
            if (link.style == S2CEntityLink.Style.CROSSING_BURST){
                if (from.lengthSqr() <= 40 * 40){
                    var core = buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE);
                    Vec3 forward = from.subtract(to).multiply(1, 0, 1).normalize();
                    CrossingVfx.drawBurst(core, matrix, from, forward, age);
                }
                continue;
            }
            if (link.style == S2CEntityLink.Style.DEEP_SLEEP && !event.getCamera().isDetached()){
                Vec3 near = new Vec3(event.getCamera().getLookVector()).scale(0.85)
                        .add(new Vec3(event.getCamera().getUpVector()).scale(-0.32))
                        .add(new Vec3(event.getCamera().getLeftVector()).scale(-0.35));
                if (level.getEntity(link.from.entityId()) == event.getCamera().getEntity())
                    from = near;
                if (level.getEntity(link.to.entityId()) == event.getCamera().getEntity())
                    to = near;
            }
            if (link.style == S2CEntityLink.Style.SWEET_DEATH || link.style == S2CEntityLink.Style.LAST_KISS){
                if (link.from.position().distanceToSqr(camera) <= 40 * 40 && link.from.position().distanceToSqr(link.to.position()) > 0.01)
                    drawShieldField(buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE), matrix,
                                   link.from.position().subtract(camera), link.to.position().subtract(camera), age, reduced,
                                    level.getEntity(link.from.entityId()) == event.getCamera().getEntity() && !event.getCamera().isDetached(),
                                    link.style == S2CEntityLink.Style.LAST_KISS);
                continue;
            }
            Vec3 midpoint = from.lerp(to, 0.5);
            if (midpoint.lengthSqr() > 40 * 40 || from.distanceToSqr(to) < 0.01)
                continue;
            var core = buffer.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE);
            if (link.style == S2CEntityLink.Style.CROSSING_GATHER){
                CrossingVfx.drawGather(core, matrix, from, to.subtract(from).normalize(), age);
                continue;
            }
            if (link.style == S2CEntityLink.Style.DUSK){
                drawDuskClock(core, matrix, from, to.subtract(from).normalize(), age);
                continue;
            }
            if (link.style == S2CEntityLink.Style.ETERNAL_RETURN){
                drawRebirthClock(core, matrix, from, to.subtract(from).normalize(), age);
                continue;
            }
            if (link.style.isMoonPhase()){
                drawMoonPhase(core, matrix, from, to.subtract(from).normalize(), age, link.style);
                continue;
            }
            if (link.motes != null){
                drawSoulSeal(core, matrix, link.from.position().subtract(camera), age);
                continue;
            }
            Vec3 direction = to.subtract(from).normalize();
            if (link.style == S2CEntityLink.Style.SUNLESS){
                drawCorona(core, matrix, from, direction, age);
                continue;
            }
            Vec3 across = direction.cross(midpoint.normalize()).normalize();
            if (across.lengthSqr() == 0)
                across = direction.cross(new Vec3(0, 1, 0)).normalize();
            if (across.lengthSqr() == 0)
                across = new Vec3(1, 0, 0);
            if (link.style == S2CEntityLink.Style.DOOM_RAY){
                drawDoomRay(core, matrix, from, to, across, age);
                continue;
            }
            boolean simple = reduced || midpoint.lengthSqr() > 20 * 20;
            if (link.style == S2CEntityLink.Style.DEEP_SLEEP){
                drawUndertow(core, matrix, new Curve(from, to, across, age, false, link.from.entityId() * 0.69f), simple);
                continue;
            }
            boolean glacial = link.style == S2CEntityLink.Style.GLACIAL_RIVER;
            LinkColors colors = glacial ? LinkColors.GLACIAL : LinkColors.PALE;
            int segments = simple ? 12 : glacial ? 32 : 24;
            Curve curve = new Curve(from, to, across, age, glacial, link.from.entityId() * 0.69f);
            draw(core, matrix, curve, 0, 0.055, colors.glow, glacial ? 0.7 : 0.32, segments);
            draw(core, matrix, curve, 0, glacial ? 0.019 : 0.024, colors.core, 1, segments);
            if (!simple){
                draw(core, matrix, curve, -1, 0.013, colors.thread, 0.65, segments);
                draw(core, matrix, curve, 1, 0.013, colors.thread, 0.65, segments);
            }
        }
        buffer.endBatch(RAIN);
        buffer.endBatch(DTRenderTypes.NARCISSUS_SIGIL_CORE);
    }

    // Uneven banks of the scar, measured in pixels from the cut.
    private static final int[] SCAR_EDGE = {0, 1, 1, 2, 2, 3, 3, 2, 2, 1, 2, 2, 3, 4, 4, 4, 3, 2, 1, 1, 0};

    private static void drawKnock(VertexConsumer out, Matrix4f matrix, Vec3 center, Vec3 left, Vec3 up, float progress) {
        double opening = Math.sin(Math.PI * progress);
        double gap = opening * opening;
        int alpha = (int) (240 * Math.min(1, opening * 3));
        Vec3 x = left.scale(0.084);
        Vec3 y = up.scale(0.084);
        for (int i = 0; i < SCAR_EDGE.length; i++){
            int row = i - 10;
            if (Math.abs(row) > opening * 18)
                continue;
            int drift = Math.floorDiv(row + 2, 4) + (i == 6 || i == 15 ? 1 : 0);
            Vec3 base = center.add(y.scale(row)).add(x.scale(drift));
            double width = 0.42 + SCAR_EDGE[i] * gap;
            double split = 0.48 * gap;
            scarStrip(out, matrix, base, x, y, -split, split, i > 5 && i < 14 ? 0xD5A75F : 0x59354A, alpha);
            for (int side = -1; side <= 1; side += 2){
                double edge = width * side;
                scarStrip(out, matrix, base, x, y, split * side, edge, 0x180E21, alpha);
                double lip = edge + side * (i % 4 == 0 ? 1.6 : 0.9) * opening;
                scarStrip(out, matrix, base, x, y, edge, lip, side < 0 ? 0x62305F : 0x966386, alpha);
                if ((i + side) % 5 == 0 && Math.abs(row) < 9){
                    double fleck = lip + side * (1 + 3 * progress);
                    scarStrip(out, matrix, base.add(y.scale(progress * 3)), x, y, fleck, fleck + side,
                              i % 3 == 0 ? 0xBF9358 : 0x49213D, (int) (alpha * opening));
                }
            }
        }
    }

    private static void scarStrip(VertexConsumer out, Matrix4f matrix, Vec3 origin, Vec3 x, Vec3 y,
                                  double start, double end, int color, int alpha) {
        Vec3 a = origin.add(x.scale(start));
        Vec3 b = origin.add(x.scale(end));
        vertex(out, matrix, a, color, alpha);
        vertex(out, matrix, b, color, alpha);
        vertex(out, matrix, b.add(y), color, alpha);
        vertex(out, matrix, a.add(y), color, alpha);
    }
    private static void drawEclipse(VertexConsumer out, Matrix4f matrix, float progress, boolean reduced) {
        double fade = Math.min(1, progress * 8) * (1 - progress * progress);
        double radius = 0.93 - 0.23 * progress;
        int count = reduced ? 24 : 48;
        for (int i = 0; i < count; i++){
            double a = i * Math.PI * 2 / count;
            double b = (i + 1) * Math.PI * 2 / count;
            Vec3 left = new Vec3(Math.cos(a), Math.sin(a), 0);
            Vec3 right = new Vec3(Math.cos(b), Math.sin(b), 0);
            Vec3 innerA = left.scale(radius);
            Vec3 innerB = right.scale(radius);
            int shadow = (int) (238 * fade);
            vertex(out, matrix, Vec3.ZERO, 0x100C19, shadow);
            vertex(out, matrix, innerA, 0x190E18, shadow);
            vertex(out, matrix, innerB, 0x190E18, shadow);
            vertex(out, matrix, Vec3.ZERO, 0x100C19, shadow);

            // The last crescent of light narrows as the shadow passes over it.
            double light = Math.max(0, 0.55 + 0.48 * Math.sin(a - 0.65) - progress * 0.65);
            double width = 0.012 + light * 0.065;
            Vec3 rimA = left.scale(radius + width);
            Vec3 rimB = right.scale(radius + width);
            int alpha = (int) (255 * fade);
            vertex(out, matrix, innerA, 0xFFDFAB, (int) (alpha * light));
            vertex(out, matrix, rimA, 0xBD3220, alpha);
            vertex(out, matrix, rimB, 0xBD3220, alpha);
            vertex(out, matrix, innerB, 0xFFDFAB, (int) (alpha * light));
            double fringe = radius + width + 0.12 + 0.17 * light;
            vertex(out, matrix, rimA, 0x9A201A, alpha);
            vertex(out, matrix, left.scale(fringe), 0x310C19, 0);
            vertex(out, matrix, right.scale(fringe), 0x310C19, 0);
            vertex(out, matrix, rimB, 0x9A201A, alpha);
        }
    }
    private static void drawMoonPhase(VertexConsumer out, Matrix4f matrix, Vec3 origin, Vec3 facing, float age, S2CEntityLink.Style phase) {
        double progress = age / DURATION;
        boolean releasing = phase == S2CEntityLink.Style.MOON_RELEASE;
        boolean fading = phase == S2CEntityLink.Style.MOON_FADE;
        double radius = fading ? 1.28 - progress * 1.10 : 0.42 + Math.min(1, progress * 2.4) * (releasing ? 1.17 : 0.53);
        double width = releasing ? 0.24 : 0.13;
        int alpha = (int) ((releasing ? 245 : 211) * (1 - progress));
        Vec3 right = new Vec3(-facing.z, 0, facing.x);
        for (int arc = 0; arc < 2; arc++){
            double start = -1.22 + arc * Math.PI + (fading ? -0.40 : 0.65) * progress;
            int innerColor = arc == 0 ? 0x9F75E7 : 0x7553B8;
            int rimColor = arc == 0 ? 0xF4EBFF : 0xBDCEFF;
            for (int segment = 0; segment < 16; segment++){
                double a = start + segment * 0.158;
                double b = a + 0.158;
                double widthA = width * Math.sin(segment * Math.PI / 16);
                double widthB = width * Math.sin((segment + 1) * Math.PI / 16);
                vertex(out, matrix, coronaPoint(origin, right, a, radius), rimColor, alpha);
                vertex(out, matrix, coronaPoint(origin, right, a, radius - widthA), innerColor, alpha / 2);
                vertex(out, matrix, coronaPoint(origin, right, b, radius - widthB), innerColor, alpha / 2);
                vertex(out, matrix, coronaPoint(origin, right, b, radius), rimColor, alpha);
            }
        }
    }

    private static final RenderType RAIN = RenderType.entityTranslucentEmissive(new ResourceLocation("minecraft", "textures/environment/rain.png"));

    private static void drawDespairRain(VertexConsumer out, Matrix4f matrix, Vec3 feet, Vec3 right,
                                        double width, double height, float age, boolean reduced) {
        Vec3 forward = new Vec3(-right.z, 0, right.x);
        double radius = Mth.clamp(width * 0.5 + 0.43, 0.65, 1.65);
        float top = (float) (height + 1.1);
        int alpha = (int) (255 * Mth.clamp(Math.min(age / 2, (14 - age) / 4), 0, 1));
        // Use the same 1:4 texture scale as vanilla precipitation, with separate scroll phases.
        int layers = reduced ? 3 : 5;
        for (int i = 0; i < layers; i++){
            double depth = 1.7 * i / (layers - 1) - 0.85;
            Vec3 center = feet.add(forward.scale(depth * radius));
            Vec3 side = right.scale(radius * Math.sqrt(1 - depth * depth));
            Vec3 left = center.subtract(side);
            Vec3 end = center.add(side);
            float v = i * 0.37f - age * (0.075f + i * 0.007f);
            float u = (float) side.length() * 2;
            rainVertex(out, matrix, left, 0, v, alpha);
            rainVertex(out, matrix, end, u, v, alpha);
            rainVertex(out, matrix, end.add(0, top, 0), u, v - top / 4, alpha);
            rainVertex(out, matrix, left.add(0, top, 0), 0, v - top / 4, alpha);
        }
    }

    private static void rainVertex(VertexConsumer out, Matrix4f matrix, Vec3 p, float u, float v, int alpha) {
        out.vertex(matrix, (float) p.x, (float) p.y, (float) p.z).color(255, 24, 35, alpha).uv(u, v)
           .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
    }
    private static final String[] PETAL = {
            "  111  11 ",
            " 122211221",
            "1222222221",
            "1222222232",
            " 122222332",
            "  1222333 ",
            "   23334  ",
            "     34   "
    };
    private static final int[] PETAL_COLORS = {0, 0xFFE2DE, 0xF5A3B3, 0xDA6788, 0xAB4261};

    private static void drawOphelia(VertexConsumer out, Matrix4f matrix, Vec3 center, float age) {
        for (int i = 0; i < 8; i++){
            int layer = i % 3;
            double t = (age - layer * 3) / (OPHELIA_DURATION - 6.0);
            if (t <= 0 || t >= 1)
                continue;
            double phase = i * 2.4;
            double sway = Math.sin(phase + t * 5);
            double radius = 0.66 + 0.29 * Math.sin(t * 1.8) + 0.09 * sway;
            double height = 0.62 - layer * 0.26 + 0.09 * Math.sin(t * 4 + i) - 1.26 * t * t;
            Vec3 point = center.add(Math.cos(phase) * radius + 0.18 * t, height, Math.sin(phase) * radius);
            // The first-person camera can be directly above the wearer. Face each petal independently.
            double distance = point.length();
            if (distance < 0.25)
                continue;
            Vec3 right = new Vec3(-point.z, 0, point.x).normalize();
            if (right.lengthSqr() == 0)
                right = new Vec3(1, 0, 0);
            Vec3 up = right.cross(point).normalize();
            double angle = 0.58 * sway + Math.cos(phase);
            double pixel = (0.017 + 0.002 * layer) * Math.min(1, distance * 0.65);
            Vec3 x = right.scale(Math.cos(angle)).add(up.scale(Math.sin(angle))).scale(pixel);
            Vec3 y = up.scale(Math.cos(angle)).subtract(right.scale(Math.sin(angle))).scale(pixel * (0.87 + 0.13 * Math.cos(phase + t * 8)));
            int alpha = (int) (220 * Math.min(1, Math.min(t * 6, (1 - t) * 3)));
            for (int row = 0; row < PETAL.length; row++){
                String line = PETAL[row];
                for (int col = 0; col < line.length(); ){
                    char shade = line.charAt(col);
                    int start = col++;
                    while (col < line.length() && line.charAt(col) == shade)
                        col++;
                    if (shade == ' ')
                        continue;
                    int color = PETAL_COLORS[shade - '0'];
                    Vec3 left = point.add(x.scale(start - 5)).add(y.scale(3 - row));
                    Vec3 end = left.add(x.scale(col - start));
                    vertex(out, matrix, left, color, alpha);
                    vertex(out, matrix, end, color, alpha);
                    vertex(out, matrix, end.add(y), color, alpha);
                    vertex(out, matrix, left.add(y), color, alpha);
                }
            }
        }
    }
    private static void drawAbsorptionBreak(VertexConsumer out, Matrix4f matrix, Vec3 center, Vec3 direction, float age, boolean reduced) {
        Vec3 forward = direction.multiply(1, 0, 1).normalize();
        if (forward.lengthSqr() < 0.001)
            forward = new Vec3(0, 0, 1);
        Vec3 across = new Vec3(-forward.z, 0, forward.x);
        float t = Mth.clamp((age - 1) / 14, 0, 1);
        double scatter = t * (2 - t);
        int alpha = (int) (230 * (1 - t * t));
        // Adjacent amber facets peel off the same curved surface, then tumble independently.
        for (int row = -2; row <= 2; row++){
            int span = 5 - Math.abs(row);
            for (int i = -span; i <= span; i++){
                if (reduced && (i + row) % 2 != 0)
                    continue;
                double seed = Math.sin(i * 37.1 + row * 13.7);
                double angle = i * 0.215 + scatter * seed * 0.32;
                Vec3 radial = forward.scale(Math.cos(angle)).add(across.scale(Math.sin(angle)));
                Vec3 side = new Vec3(-radial.z, 0, radial.x);
                double lift = row * (0.18 + 0.13 * scatter) + (0.47 + seed * 0.29) * t - 0.92 * t * t;
                Vec3 p = center.add(radial.scale(0.88 + scatter * (0.56 + seed * 0.31))).add(0, lift, 0);
                double size = 0.093 * (1 - t * 0.78);
                double roll = seed * scatter * 3.8;
                Vec3 x = side.scale(size * Math.cos(roll)).add(0, size * Math.sin(roll), 0);
                Vec3 y = radial.cross(x).scale(0.94 - 0.43 * scatter);
                Vec3 a = p.subtract(x).add(y), b = p.subtract(x).subtract(y);
                Vec3 c = p.add(x).subtract(y), d = p.add(x).add(y);
                vertex(out, matrix, a, 0xFFF4B5, alpha);
                vertex(out, matrix, b, 0xD57712, alpha / 3);
                vertex(out, matrix, c, 0xFFA31C, alpha / 2);
                vertex(out, matrix, d, 0xFFCD47, alpha);
                vertex(out, matrix, a, 0xFFFFE0, alpha);
                vertex(out, matrix, a.lerp(b, 0.16), 0xFFF6B0, alpha);
                vertex(out, matrix, d.lerp(c, 0.16), 0xFFCE58, alpha);
                vertex(out, matrix, d, 0xFFF9CD, alpha);
            }
        }
    }

    private static void drawCorona(VertexConsumer out, Matrix4f matrix, Vec3 origin, Vec3 facing, float age) {
        Vec3 right = new Vec3(-facing.z, 0, facing.x);
        float expansion = Mth.clamp(age / 3f, 0, 1);
        float fracture = Mth.clamp((age - 3f) / (CORONA_DURATION - 3f), 0, 1);
        int alpha = (int) (245 * (1 - fracture));
        double radius = 0.41 + expansion * 0.46;
        for (int shard = 0; shard < 6; shard++){
            double angle = shard * Math.PI / 3 + 0.19;
            double spread = 0.21 + (shard % 3) * 0.055;
            double distance = radius + fracture * (0.24 + (shard % 3) * 0.15);
            Vec3 center = origin.add(facing.scale(fracture * (0.15 + (shard % 2) * 0.27)));
            double drift = (shard % 2 == 0 ? 1 : -1) * fracture * 0.22;
            double start = angle + drift - spread;
            double end = angle + drift + spread;
            double tip = angle + drift + spread * 0.38;

            vertex(out, matrix, coronaPoint(center, right, start, distance), 0x8D2A11, alpha);
            vertex(out, matrix, coronaPoint(center, right, tip, distance + 0.22), 0xF8691C, alpha);
            vertex(out, matrix, coronaPoint(center, right, end, distance + 0.03), 0xE24215, alpha);
            vertex(out, matrix, coronaPoint(center, right, tip, distance - 0.105), 0x942010, alpha);

            vertex(out, matrix, coronaPoint(center, right, start, distance), 0xFF9C30, alpha);
            vertex(out, matrix, coronaPoint(center, right, tip, distance + 0.125), 0xFFE2A0, alpha);
            vertex(out, matrix, coronaPoint(center, right, end, distance + 0.03), 0xFFAD3B, alpha);
            vertex(out, matrix, coronaPoint(center, right, tip, distance - 0.012), 0xEB5A1B, alpha);
        }
    }

    private static Vec3 coronaPoint(Vec3 center, Vec3 right, double angle, double radius) {
        return center.add(right.scale(Math.cos(angle) * radius)).add(0, Math.sin(angle) * radius, 0);
    }

    private static void crystalShatter(ClientLevel level, Vec3 center, Vec3 origin, S2CEntityLink.Style style) {
        Minecraft mc = Minecraft.getInstance();
        var quartz = new ItemParticleOption(ParticleTypes.ITEM, Items.QUARTZ.getDefaultInstance());
        Vec3 toward = origin.subtract(center).normalize();
        int count = mc.options.particles().get() == ParticleStatus.ALL ? 28 : 7;
        for (int i = 0; i < count; i++){
            Vec3 ray = Vec3.ZERO.offsetRandom(level.random, 1).normalize();
            Vec3 point = center.add(ray.scale(0.32)).add(toward.scale(0.2));
            Vec3 speed = ray.scale(0.08 + level.random.nextDouble() * 0.12).add(0, 0.1, 0);
            int color = switch (style) {
                case ARMOR_SHATTER -> i % 3 == 0 ? 0xFFE598 : 0xFFAB26;
                case HEALTH_SHATTER -> i % 3 == 0 ? 0xFF9BEB : 0xEF39CA;
                default -> Mth.hsvToRgb((i % 7) / 7f, 0.55f, 1);
            };
            Particle shard = mc.particleEngine.createParticle(quartz, point.x, point.y, point.z, 0, 0, 0);
            if (shard != null){
                shard.setParticleSpeed(speed.x, speed.y, speed.z);
                shard.setColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f);
                shard.setLifetime(8 + level.random.nextInt(6));
            }
            if (i < 7){
                Vec3 outer = point.add(ray.scale(0.35));
                Particle glint = mc.particleEngine.createParticle(ParticleTypes.FIREWORK, outer.x, outer.y, outer.z,
                                                                   -ray.x * 0.11, -ray.y * 0.11, -ray.z * 0.11);
                if (glint != null)
                    glint.setLifetime(7);
            }
        }
    }

    private static void solarPulse(ClientLevel level, Vec3 target, Vec3 push) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(target) > 32 * 32)
            return;
        Vec3 center = target.subtract(push.scale(0.38)).add(0, -0.22, 0);
        Vec3 right = new Vec3(-push.z, 0, push.x);
        int count = mc.options.particles().get() == ParticleStatus.ALL ? 36 : 12;
        for (int i = 0; i < count; i++){
            Vec3 radial = coronaPoint(Vec3.ZERO, right, i * Math.PI * 2 / count, 1);
            Vec3 point = center.add(radial.scale(0.39 + level.random.nextDouble() * 0.08));
            Vec3 velocity = push.scale(0.15 + level.random.nextDouble() * 0.06).add(radial.scale(i % 3 == 0 ? 0.17 : 0.095));
            boolean ember = i % 3 == 0;
            Particle spark = mc.particleEngine.createParticle(ember ? ParticleTypes.SMALL_FLAME : ParticleTypes.FIREWORK,
                    point.x, point.y, point.z, velocity.x, velocity.y, velocity.z);
            if (spark != null){
                spark.setLifetime(6 + level.random.nextInt(5));
                if (!ember)
                    spark.setColor(1, 0.65F + level.random.nextFloat() * 0.32F, 0.23F);
            }
        }
    }

    private static void spawnCoronaEmbers(ClientLevel level, Vec3 origin, Vec3 facing) {
        Vec3 right = new Vec3(-facing.z, 0, facing.x);
        for (int ember = 0; ember < 12; ember++){
            double angle = ember * Math.PI / 6;
            Vec3 offset = coronaPoint(Vec3.ZERO, right, angle, 0.51);
            Vec3 point = origin.add(offset);
            Vec3 speed = offset.scale(0.15 + (ember % 3) * 0.04).add(facing.scale(0.035));
            level.addParticle(ember % 3 == 0 ? ParticleTypes.SMOKE : ParticleTypes.SMALL_FLAME,
                              point.x, point.y, point.z, speed.x, speed.y, speed.z);
        }
    }

    private static void drawDuskClock(VertexConsumer out, Matrix4f matrix, Vec3 origin, Vec3 facing, float age) {
        Vec3 right = new Vec3(-facing.z, 0, facing.x);
        double opening = Mth.clamp(age / 2.0, 0, 1);
        double collapse = Mth.clamp((age - 6.5) / 10.5, 0, 1);
        int alpha = (int) (237 * (1 - collapse));
        if (alpha <= 0)
            return;
        double radius = 0.47 + opening * 0.68;
        for (int mark = 0; mark < 12; mark++){
            double angle = mark * Math.PI / 6;
            double spread = collapse * (mark % 3 - 1) * 0.25;
            double outer = radius + (mark % 3 == 0 ? 0.14 : 0.05) + collapse * (0.36 + (mark % 2) * 0.23);
            Vec3 center = origin.add(facing.scale(collapse * (mark % 2 == 0 ? 0.31 : -0.24)));
            double start = angle + spread;
            double end = start + 0.44 - collapse * 0.25;
            clockQuad(out, matrix, center, right, start, end, outer, outer - 0.090, 0xE9AC63, alpha);
            clockQuad(out, matrix, center, right, start - 0.034, start + 0.037, outer + 0.06, outer - 0.20,
                      mark % 3 == 0 ? 0xFFF2BE : 0xDEA067, alpha);
            if (age >= 2 && collapse < 0.76){
                Vec3 trace = origin.subtract(facing.scale(0.25 + collapse * 0.32));
                clockQuad(out, matrix, trace, right, angle, angle + 0.35, radius * 0.88, radius * 0.88 - 0.055,
                          0x95505A, alpha / 2);
            }
        }
        double handReach = radius * (1 - collapse);
        double minuteHand = -1.19 + Math.min(age, 2) * 0.60 + collapse * 0.33;
        clockQuad(out, matrix, origin, right, minuteHand - 0.055, minuteHand + 0.055, handReach * 0.83, 0, 0xFFF0BA, alpha);
        clockQuad(out, matrix, origin, right, -2.82 - collapse * 0.44, -2.65 - collapse * 0.44, handReach * 0.50, 0, 0xFFD384, alpha);
    }

    private static void drawHourglass(VertexConsumer out, Matrix4f matrix, Vec3 center, Vec3 right, S2CEntityLink.Style style,
                                      float progress, boolean first, boolean reduced) {
        boolean expand = style == S2CEntityLink.Style.HOURGLASS_AMPLIFY;
        boolean deep = style == S2CEntityLink.Style.HOURGLASS_LOG;
        double sweep = 1 - (1 - progress) * (1 - progress);
        double open = expand ? sweep : 1 - sweep;
        double turn = (expand ? 1 : deep ? -3 : -1.5) * sweep;
        double scale = first ? 0.71 : 1;
        int alpha = (int) ((first ? 165 : 245) * Math.min(1, 3 * (1 - progress)));
        int edge = expand ? 0xFF9157 : 0x6ED0DE;
        int light = expand ? 0xFFDB90 : 0xD6FFFA;
        for (int i = 0; i < 12; i++){
            double a = turn + i * Math.PI / 6;
            if (first && Math.abs(Math.cos(a + 0.2)) < 0.58)
                continue;
            double r = scale * (0.84 + open * (deep ? 0.60 : 0.39) + 0.08 * Math.sin(a * 2 - turn * 2.5));
            double length = 0.47 - open * (0.12 + (i % 3) * 0.06);
            double seam = r - scale * 0.038;
            clockQuad(out, matrix, center, right, a + 0.064, a + length, seam, r - scale * 0.082, 0x281B26, alpha);
            clockQuad(out, matrix, center, right, a + 0.064, a + length, r, seam, edge, alpha);
            clockQuad(out, matrix, center, right, a, a + 0.064, r + scale * 0.035,
                      r - scale * (i % 3 == 0 ? 0.15 : 0.09), light, alpha);
            if (deep && !reduced){
                double inner = r - scale * (0.18 + 0.13 * open);
                clockQuad(out, matrix, center, right, a - 0.3, a + 0.12, inner, inner - scale * 0.048, light, alpha * 2 / 3);
            }
        }
    }

    private static void drawRebirthClock(VertexConsumer out, Matrix4f matrix, Vec3 center, Vec3 facing, float age) {
        Vec3 right = new Vec3(-facing.z, 0, facing.x);
        double rewind = Mth.clamp(age / 13.0, 0, 1);
        double fade = 1 - Mth.clamp((age - 15.0) / 7, 0, 1);
        int alpha = (int) (255 * fade);
        double radius = 0.48 + (1 - rewind) * (1 - rewind) * 0.80;
        double turn = -rewind * Math.PI * 1.5;
        for (int notch = 0; notch < 12; notch++){
            double angle = notch * Math.PI / 6 + turn;
            double split = (1 - rewind) * (notch % 3) * 0.09;
            Vec3 layer = center.add(facing.scale((notch % 2 == 0 ? 0.25 : -0.25) * (1 - rewind)));
            double rim = radius + split;
            clockQuad(out, matrix, layer, right, angle, angle + 0.46, rim + 0.025, rim - 0.105,
                      0xFFB523, alpha / 2);
            clockQuad(out, matrix, layer, right, angle, angle + 0.46, rim, rim - 0.075, 0xFFE566, alpha);
            clockQuad(out, matrix, layer, right, angle, angle + 0.09, rim + 0.065, rim - 0.18,
                      notch % 3 == 0 ? 0xFFFFE4 : 0xFFEF9C, alpha);
            double trail = radius + split + 0.14;
            clockQuad(out, matrix, layer, right, angle + 0.17, angle + 0.44, trail, trail - 0.037,
                      0xFFC447, (int) (alpha * 0.80 * (1 - rewind)));
        }
        clockQuad(out, matrix, center, right, turn - 0.04, turn + 0.05, radius * 0.81, 0, 0xFFFFEB, alpha);
        clockQuad(out, matrix, center, right, turn * 0.55 + 1.65, turn * 0.55 + 1.80, radius * 0.55, 0, 0xFFF2A6, alpha);
    }

    private static void clockQuad(VertexConsumer out, Matrix4f matrix, Vec3 center, Vec3 right, double start, double end,
                                  double outer, double inner, int color, int alpha) {
        vertex(out, matrix, coronaPoint(center, right, start, outer), color, alpha);
        vertex(out, matrix, coronaPoint(center, right, start, inner), color, alpha);
        vertex(out, matrix, coronaPoint(center, right, end, inner), color, alpha);
        vertex(out, matrix, coronaPoint(center, right, end, outer), color, alpha);
    }

    private static void drawDoomRay(VertexConsumer consumer, Matrix4f matrix, Vec3 from, Vec3 to, Vec3 across, float age) {
        float front = Mth.clamp(age / 5f, 0f, 1f);
        float fade = 1f - Mth.clamp((age - 5f) / 10f, 0f, 1f);
        Vec3 tip = from.lerp(to, front);
        Vec3 tail = from.lerp(to, Mth.clamp((age - 6f) / 10f, 0f, front));
        if (tail.distanceToSqr(tip) < 0.0001)
            return;
        rayRibbon(consumer, matrix, tail, tip, across.scale(0.15 * fade), 0xD52416, (int) (185 * fade));
        rayRibbon(consumer, matrix, tail, tip, across.scale(0.049 * fade), 0xFFD060, (int) (247 * fade));
        Vec3 flashStart = tip.lerp(tail, 0.20);
        rayRibbon(consumer, matrix, flashStart, tip, across.scale(0.085 * fade), 0xFFF4AE, (int) (230 * fade));
    }

    private static void drawDesolation(VertexConsumer out, Matrix4f matrix, Vec3 center, float progress, boolean reduced) {
        double fade = 1 - progress * progress;
        double radius = (0.85 + 0.18 * Math.sin(progress * Math.PI * 2)) * fade;
        int segments = reduced ? 24 : 40;
        for (int i = 0; i < segments; i++){
            if (i % 8 == 0 || progress > 0.55 + (i * 7 % 11) * 0.045)
                continue;
            double angle = i * Math.PI * 2 / segments;
            Vec3 radial = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            Vec3 across = new Vec3(-radial.z, 0, radial.x).scale(radius * Math.PI / segments);
            Vec3 rim = center.add(radial.scale(radius));
            double depth = 0.18 + (i * 3 % 7) * 0.065;
            rayRibbon(out, matrix, rim, rim.subtract(radial.scale(radius * depth)), across, 0x300F42, (int) (240 * fade));
            rayRibbon(out, matrix, rim.subtract(across), rim.add(across), radial.scale(0.065 * fade),
                      i % 5 == 0 ? 0xF0B0FF : 0xBC4DE0, (int) (255 * fade));
        }
    }

    private static void rayRibbon(VertexConsumer out, Matrix4f matrix, Vec3 from, Vec3 to, Vec3 edge, int color, int alpha) {
        vertex(out, matrix, from.add(edge), color, alpha / 2);
        vertex(out, matrix, from.subtract(edge), color, alpha / 2);
        vertex(out, matrix, to.subtract(edge.scale(0.60)), color, alpha);
        vertex(out, matrix, to.add(edge.scale(0.60)), color, alpha);
    }

    private static void exilesCut(ClientLevel level, Vec3 from, Vec3 to, boolean full) {
        Vec3 facing = to.subtract(from).multiply(1, 0, 1).normalize();
        Vec3 blade = new Vec3(facing.z, 0.84, -facing.x);
        Vec3 center = from.add(facing.scale(0.36)).add(0, -0.16, 0);
        int half = full ? 12 : 5;
        for (int i = -half; i <= half; i++){
            double t = (double) i / half;
            Vec3 p = center.add(blade.scale(t * 0.78)).offsetRandom(level.random, 0.065F);
            var spark = Minecraft.getInstance().particleEngine.createParticle(ParticleTypes.CRIT, p.x, p.y, p.z, 0, 0, 0);
            if (spark != null){
                spark.setColor(0.68F, 0.32F, 1);
                spark.setParticleSpeed(t * blade.x * 0.065, 0.04 + t * 0.04, t * blade.z * 0.065);
                spark.setLifetime(5 + level.random.nextInt(4));
            }
            if (i % 3 == 0)
                level.addParticle(ParticleTypes.WITCH, p.x, p.y, p.z, 0, 0, 0);
        }
    }

    private static void moveSoulMotes(ParticleEngine engine, ClientLevel level, Link link, long age) {
        Vec3 from = link.from.position();
        Vec3 to = position(level, link.to, 1);
        Vec3 delta = to.subtract(from);
        Vec3 across = new Vec3(-delta.z, 0, delta.x).normalize();
        if (across.lengthSqr() == 0)
            across = new Vec3(1, 0, 0);
        boolean rescue = link.style == S2CEntityLink.Style.OPEN_SOUL_RESCUE;
        boolean repair = link.style == S2CEntityLink.Style.OPEN_SOUL_REPAIR;
        boolean gold = link.style == S2CEntityLink.Style.EXILES_FAULTY;
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        boolean localRepair = repair && !camera.isDetached() && camera.getEntity() instanceof LivingEntity wearer
                              && wearer.getId() == link.to.entityId();
        for (int mote = 0; mote < link.motes.length; mote++){
            long elapsed = age - 1 - (rescue ? mote / 4 : mote) * 2;
            if (elapsed < 0 || elapsed >= SOUL_FLIGHT_TICKS)
                continue;
            double progress = (double) elapsed / SOUL_FLIGHT_TICKS;
            Vec3 point, next;
            if (localRepair){
                point = repairPath(camera, progress, mote);
                next = repairPath(camera, progress + 1.0 / SOUL_FLIGHT_TICKS, mote);
            }else if (link.style.isOpenSoul()){
                point = returnPath(from, to, progress, mote, rescue);
                next = returnPath(from, to, progress + 1.0 / SOUL_FLIGHT_TICKS, mote, rescue);
            }else {
                point = soulPath(from, to, across, progress, mote);
                next = soulPath(from, to, across, progress + 1.0 / SOUL_FLIGHT_TICKS, mote);
            }
            Particle particle = link.motes[mote];
            if (elapsed == 0 && particle == null){
                boolean flame = link.style == S2CEntityLink.Style.BURDEN_BEARER || repair || (rescue && mote % 2 == 0);
                var type = gold ? ParticleTypes.FIREWORK : link.style == S2CEntityLink.Style.MOSSY_SYMBIOSIS ? ParticleTypes.HAPPY_VILLAGER
                        : flame ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SOUL;
                particle = engine.createParticle(type, point.x, point.y, point.z, 0, 0, 0);
                if (particle != null){
                    if (gold)
                        particle.setColor(1, 0.72F + 0.06F * mote, 0.18F);
                    particle.scale(flame ? 0.85f : rescue ? 1.25f : 1.35f - mote * 0.12f);
                    particle.setLifetime(SOUL_FLIGHT_TICKS - 1);
                    link.motes[mote] = particle;
                }
            }
            if (particle != null && particle.isAlive()){
                particle.setPos(point.x, point.y, point.z);
                particle.setParticleSpeed(next.x - point.x, next.y - point.y, next.z - point.z);
            }
        }
    }

    private static Vec3 repairPath(net.minecraft.client.Camera camera, double progress, int mote) {
        LivingEntity wearer = (LivingEntity) camera.getEntity();
        double side = wearer.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 1 : -1;
        double arc = Math.sin(Math.PI * progress);
        double x = 0.32 + 0.27 * progress + (mote - 1) * 0.17 * (1 - progress);
        double y = -0.34 + 0.33 * arc - 0.06 * mote;
        return camera.getPosition().add(camera.getNearPlane().getPointOnPlane((float) (x * side), (float) y).scale(32 - 18 * progress));
    }

    private static Vec3 returnPath(Vec3 from, Vec3 to, double progress, int mote, boolean rescue) {
        double angle = mote * (rescue ? Math.PI / 2 : Math.PI * 2 / 3) + (rescue ? mote / 4 * 0.54 : 0) + progress * 2.1;
        double radius = (rescue ? 2.15 : 1.2) * (1 - progress * progress);
        double height = (rescue ? (mote / 4 - 1) * 0.85 : -0.62) * (1 - progress);
        return from.lerp(to, progress).add(Math.cos(angle) * radius, height + 0.28 * Math.sin(Math.PI * progress),
                                           Math.sin(angle) * radius);
    }

    private static Vec3 soulPath(Vec3 from, Vec3 to, Vec3 across, double progress, int mote) {
        double envelope = Math.sin(progress * Math.PI);
        double swirl = Math.sin(progress * Math.PI * 2 + mote * Math.PI / 2);
        return from.lerp(to, progress).add(across.scale(envelope * swirl * 0.32))
                .add(0, envelope * (0.62 + 0.10 * mote), 0);
    }

    private static void spawnSoulFragments(ClientLevel level, Vec3 origin) {
        for (int fragment = 0; fragment < 6; fragment++){
            double angle = fragment * Math.PI / 3;
            double x = Math.cos(angle);
            double z = Math.sin(angle);
            level.addParticle(ParticleTypes.SOUL, origin.x + x * 0.42, origin.y - 0.25, origin.z + z * 0.42,
                              x * 0.045, 0.035, z * 0.045);
        }
    }

    private static void drawSoulSeal(VertexConsumer consumer, Matrix4f matrix, Vec3 origin, float age) {
        float progress = Mth.clamp(age / 13f, 0f, 1f);
        int alpha = (int) ((1 - progress) * 155);
        if (alpha == 0)
            return;
        double inner = 0.48 + progress * 0.62;
        double outer = inner + 0.025;
        Vec3 center = origin.add(0, progress * 0.25 - 0.37, 0);
        for (int shard = 0; shard < 4; shard++){
            double start = shard * Math.PI / 2 + 0.42 * progress;
            double length = Math.PI / 2 - 0.10 - 0.72 * progress;
            for (int segment = 0; segment < 6; segment++){
                double a = start + length * segment / 6;
                double b = start + length * (segment + 1) / 6;
                sealVertex(consumer, matrix, center, a, outer, alpha);
                sealVertex(consumer, matrix, center, a, inner, alpha);
                sealVertex(consumer, matrix, center, b, inner, alpha);
                sealVertex(consumer, matrix, center, b, outer, alpha);
            }
        }
    }

    private static void sealVertex(VertexConsumer consumer, Matrix4f matrix, Vec3 center, double angle, double radius, int alpha) {
        vertex(consumer, matrix, center.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius), 0x86AFAF, alpha);
    }

    private static Vec3 position(ClientLevel level, S2CEntityLink.Endpoint endpoint, float partialTick) {
        Entity entity = endpoint.entityId() < 0 ? null : level.getEntity(endpoint.entityId());
        return entity == null || !entity.isAlive() ? endpoint.position() : entity.getPosition(partialTick).add(0, entity.getBbHeight() * 0.65, 0);
    }

    private static void draw(VertexConsumer consumer, Matrix4f matrix, Curve curve,
                             int strand, double width, int color, double opacity, int segments) {
        double front = Mth.clamp(curve.age / 9, 0, 1);
        double fade = 1 - Mth.clamp((curve.age - 12) / (DURATION - 12), 0, 1);
        Vec3 edge = curve.across.scale(width);
        Vec3 previous = curve.from;
        for (int step = 1; step <= segments; step++){
            double fraction = front * step / segments;
            Vec3 point = curve.point(fraction, strand);
            double pulse = Math.max(0, 1 - Math.abs(fraction - curve.age / 10) * 7);
            if (curve.ripple)
                pulse = Math.max(pulse, 0.72 * Math.max(0, 1 - Math.abs(fraction - (curve.age - 4) / 10) * 10));
            int alpha = (int) (255 * fade * opacity * (0.32 + 0.68 * pulse));
            vertex(consumer, matrix, previous.add(edge), color, alpha);
            vertex(consumer, matrix, previous.subtract(edge), color, alpha);
            vertex(consumer, matrix, point.subtract(edge), color, alpha);
            vertex(consumer, matrix, point.add(edge), color, alpha);
            previous = point;
        }
    }

    private record Curve(Vec3 from, Vec3 to, Vec3 across, float age, boolean ripple, float phase) {
        private Vec3 undertow(double fraction) {
            double envelope = Math.sin(fraction * Math.PI);
            double wave = fraction * 12 - age * 0.57 + phase;
            return from.lerp(to, fraction).add(across.scale(envelope * 0.12 * Math.sin(wave)))
                       .add(0, envelope * (0.10 * Math.cos(wave) - 0.30), 0);
        }

        private Vec3 point(double fraction, int strand) {
            double envelope = Math.sin(fraction * Math.PI);
            double lateral = Math.cos(fraction * 9 - age * 0.45) * strand * 0.18;
            double rise = 0.24;
            if (ripple){
                // Advect two smooth waves towards the recipient and taper them at both endpoints.
                double wave = fraction * 26 - age * 0.95 + phase;
                double fine = fraction * 47 - age * 1.65 + phase * 1.7 + strand * 0.9;
                lateral += Math.sin(wave) * 0.20 + Math.sin(fine) * 0.07;
                rise += Math.cos(wave + 0.7) * 0.13 + Math.cos(fine) * 0.04;
            }
            return from.lerp(to, fraction).add(across.scale(envelope * lateral)).add(0, envelope * rise, 0);
        }
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix, Vec3 point, int color, int alpha) {
        consumer.vertex(matrix, (float) point.x, (float) point.y, (float) point.z)
                .color(color >> 16 & 255, color >> 8 & 255, color & 255, alpha).endVertex();
    }

    private record Link(S2CEntityLink.Endpoint from, S2CEntityLink.Endpoint to, S2CEntityLink.Style style, long start, Particle[] motes) {}

    private record LinkColors(int glow, int core, int thread) {
        private static final LinkColors PALE = new LinkColors(0xC5D2FF, 0xFFF5DB, 0xE6E9FF);
        private static final LinkColors GLACIAL = new LinkColors(0x60A8FF, 0xC8FAFF, 0x7BE5FF);
    }
}
