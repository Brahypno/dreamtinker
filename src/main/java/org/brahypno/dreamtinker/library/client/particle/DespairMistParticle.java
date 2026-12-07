package org.brahypno.dreamtinker.library.client.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

public final class DespairMistParticle extends TextureSheetParticle {
    private final float initialSize;
    private final float opacity;
    private final float spin;

    private DespairMistParticle(ClientLevel level, SpriteSet sprites, double x, double y, double z,
                                double xSpeed, double ySpeed, double zSpeed) {
        super(level, x, y, z);
        this.xd = xSpeed;
        this.yd = ySpeed * 0.4 + 0.012;
        this.zd = zSpeed;
        this.friction = 0.97f;
        this.hasPhysics = false;
        this.lifetime = 25 + random.nextInt(16);
        this.initialSize = 0.38f + random.nextFloat() * 0.43f;
        this.opacity = 0.50f + random.nextFloat() * 0.22f;
        this.oRoll = this.roll = random.nextFloat() * Mth.TWO_PI;
        this.spin = (random.nextFloat() - 0.5f) * 0.06f;
        float warmth = random.nextFloat();
        this.setColor(0.21f + warmth * 0.27f, 0.031f + warmth * 0.042f, 0.045f + warmth * 0.046f);
        this.pickSprite(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        oRoll = roll;
        roll += spin;
    }

    @Override
    public float getQuadSize(float partialTick) {
        return initialSize * (0.72f + 0.74f * (age + partialTick) / lifetime);
    }

    @Override
    public void render(VertexConsumer consumer, Camera camera, float partialTick) {
        float time = age + partialTick;
        float emerge = Mth.clamp(time / 4f, 0f, 1f);
        float fade = Mth.clamp((lifetime - time) / 15f, 0f, 1f);
        alpha = opacity * emerge * fade;
        super.render(consumer, camera, partialTick);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double xSpeed, double ySpeed, double zSpeed) {
            return new DespairMistParticle(level, sprites, x, y, z, xSpeed, ySpeed, zSpeed);
        }
    }
}
