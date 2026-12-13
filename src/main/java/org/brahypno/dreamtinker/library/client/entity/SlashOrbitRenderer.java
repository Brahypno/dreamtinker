package org.brahypno.dreamtinker.library.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.brahypno.dreamtinker.Dreamtinker;
import org.brahypno.dreamtinker.Entity.SlashOrbitEntity;
import org.brahypno.dreamtinker.library.client.DTRenderTypes;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

@OnlyIn(Dist.CLIENT)
public class SlashOrbitRenderer extends EntityRenderer<SlashOrbitEntity> {
    private static final ResourceLocation TEX =
            Dreamtinker.getLocation("textures/entity/slash_blade.png");
    private static final RenderType RENDER_TYPE = RenderType.entityTranslucent(TEX);

    private static final float R_MID_UV = 0.70f;
    private static final float R_HALF_T_UV = 0.11f;
    private static final float R_IN_UV = R_MID_UV - R_HALF_T_UV;
    private static final float R_OUT_UV = R_MID_UV + R_HALF_T_UV;

    private static final float MIN_STEP_WORLD = 0.01f;
    private static final float DENSITY = 1.65f;
    private static final float MIN_ALPHA = 0.72f;
    private static final float STEP_OVERLAP = 0.42f;

    /**
     * SOLID/TIME_RAINBOW: 1 quad/layer
     * ANGULAR/LENGTH: ANGULAR_SLICES quads/layer
     * RADIAL: RADIAL_U_SLICES * RADIAL_V_SLICES quads/layer
     */
    private static final int MAX_ANGULAR_SLICES = 16;
    private static final int MAX_RADIAL_U_SLICES = 16;
    private static final int MAX_RADIAL_V_SLICES = 4;
    private static final int MAX_INNER_LAYERS = 8;
    private static final MeshLod NEAR_LOD = new MeshLod(16, 16, 4, MAX_INNER_LAYERS);
    private static final MeshLod MEDIUM_LOD = new MeshLod(8, 8, 2, 4);
    private static final MeshLod FAR_LOD = new MeshLod(4, 4, 1, 2);
    private static final int MAX_CACHED_GRADIENTS = 64;

    private static final int RADIAL_STRIDE = MAX_RADIAL_V_SLICES + 1;
    private static final float[] RADIAL_T =
            createRadialParameters();

    /**
     * EntityRenderer is used on the render thread, so these scratch buffers can
     * be reused without allocating arrays for every entity and every frame.
     */
    private final int[] angularColors = new int[MAX_ANGULAR_SLICES + 1];
    private final int[] radialColors =
            new int[(MAX_RADIAL_U_SLICES + 1) * RADIAL_STRIDE];
    private final Map<GradientKey, int[]> gradientCache = new LinkedHashMap<>(16, 0.75F, true);

    private boolean mixerReady;
    private int mixColorA;
    private int mixColorB;
    private boolean mixHsv;
    private float hueA;
    private float saturationA;
    private float valueA;
    private float hueB;
    private float saturationB;
    private float valueB;

    public SlashOrbitRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(SlashOrbitEntity entity) {
        return TEX;
    }

    @Override
    public void render(
            SlashOrbitEntity entity, float yaw, float partialTick,
            PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        float age = entity.tickCount + partialTick;
        float life = Math.max(1f, entity.life());
        if (age >= life){
            return;
        }
        SlashOrbitEntity.GradMode mode = entity.gradMode();
        if (mode == SlashOrbitEntity.GradMode.SKY_FIRE){
            renderSkyFire(entity, age, poseStack.last().pose(), bufferSource.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE));
            return;
        }

        if (mode == SlashOrbitEntity.GradMode.ANGULAR && entity.moveMode() == SlashOrbitEntity.MoveMode.FOLLOW_OWNER){
            poseStack.pushPose();
            poseStack.mulPose(Axis.XP.rotationDegrees(-4f));
            poseStack.mulPose(Axis.YP.rotation(entity.omega() * age));
            renderSweep(entity, age, poseStack.last().pose(), bufferSource.getBuffer(DTRenderTypes.NARCISSUS_SIGIL_CORE));
            poseStack.popPose();
            return;
        }

        float fade = Mth.clamp((1f - age / life) * DENSITY, MIN_ALPHA, 1f);
        float radius = entity.radius();
        float thickness = Math.max(0.02f, entity.thickness());
        MeshLod lod = selectLod(this.entityRenderDispatcher.distanceToSqr(entity));
        int layerCount = getLayerCount(radius, thickness, lod.maxLayers());
        float innerRadius = Math.max(0.05f, radius - thickness);

        prepareColorMixer(entity.colorA(), entity.colorB(), entity.useHSV());

        float hueRoll = entity.hueShiftSpd() * age;
        if (mode == SlashOrbitEntity.GradMode.ANGULAR || mode == SlashOrbitEntity.GradMode.LENGTH
            || mode == SlashOrbitEntity.GradMode.RADIAL){
            prepareGradientColors(mode, hueRoll, lod,
                                  mode == SlashOrbitEntity.GradMode.LENGTH || entity.hueShiftSpd() == 0.0F);
        }
        int solidColor = mode == SlashOrbitEntity.GradMode.TIME_RAINBOW ? mixPrepared(wrap01(hueRoll)) : mixColorA;

        poseStack.pushPose();
        poseStack.mulPose(Axis.XP.rotationDegrees(-6f));
        poseStack.mulPose(Axis.YP.rotationDegrees(
                (float) Math.toDegrees(entity.omega() * age)));

        Matrix4f pose = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();
        VertexConsumer consumer = bufferSource.getBuffer(RENDER_TYPE);

        for (int layer = 0; layer < layerCount; layer++) {
            float layerT = layerCount == 1
                           ? 0f
                           : (float) layer / (layerCount - 1);
            float layerRadius = Mth.lerp(layerT, radius, innerRadius);
            float scale = layerRadius / R_MID_UV;

            switch (mode) {
                case SOLID, TIME_RAINBOW -> renderSolidLayer(
                        consumer, pose, normal, scale, solidColor, fade);
                case ANGULAR, LENGTH -> renderAngularLayer(
                        consumer, pose, normal, scale, fade, lod.angularSlices());
                case RADIAL -> renderRadialLayer(
                        consumer, pose, normal, scale, fade,
                        lod.radialUSlices(), lod.radialVSlices());
            }
        }

        poseStack.popPose();
    }

    // Cross section from the cutting edge through the raised bevel to the fading inner edge.
    private static final float[] SWEEP_INSET = {0, 0.09f, 0.29f, 0.72f, 1};
    private static final float[] SWEEP_HEIGHT = {0, 0.041f, 0.085f, 0.022f, 0};
    private static final float[] SWEEP_OPACITY = {1, 0.96f, 0.73f, 0.32f, 0};

    private void renderSweep(SlashOrbitEntity entity, float age, Matrix4f pose, VertexConsumer out) {
        prepareColorMixer(entity.colorA(), entity.colorB(), entity.useHSV());
        int segments = entityRenderDispatcher.distanceToSqr(entity) < 256 ? 48 : 24;
        float radius = entity.radius();
        float width = Math.min(radius * 0.24f, entity.thickness() * 0.64f);
        float fade = Mth.clamp((entity.life() - age) / 2.5f, 0, 1);
        float roll = entity.hueShiftSpd() * age;
        for (int i = 0; i < segments; i++){
            float a = (float) i / segments;
            float b = (float) (i + 1) / segments;
            int colorA = mixPrepared(a + roll * a * (1 - a));
            int colorB = mixPrepared(b + roll * b * (1 - b));
            for (int band = 0; band < SWEEP_INSET.length - 1; band++){
                sweepVertex(out, pose, a, radius, width, band, colorA, fade);
                sweepVertex(out, pose, b, radius, width, band, colorB, fade);
                sweepVertex(out, pose, b, radius, width, band + 1, colorB, fade);
                sweepVertex(out, pose, a, radius, width, band + 1, colorA, fade);
            }
        }
    }

    private static void sweepVertex(VertexConsumer out, Matrix4f pose, float t, float radius, float width,
                                    int edge, int color, float fade) {
        float angle = 1.55f - 2.76f * t;
        float taper = Mth.sin(t * Mth.PI) * (0.5f + t);
        float r = radius - width * (0.25f * (1 - t) + SWEEP_INSET[edge] * taper);
        float y = width * (SWEEP_HEIGHT[edge] * taper + 0.16f * (t - 0.5f));
        float light = edge == 0 ? 0.88f : edge == 1 ? 0.36f : 0;
        int alpha = (int) ((color >>> 24) * fade * SWEEP_OPACITY[edge] * Math.min(1, t * 3));
        out.vertex(pose, Mth.cos(angle) * r, y, Mth.sin(angle) * r)
           .color(lerpChannel(color >> 16 & 255, 255, light), lerpChannel(color >> 8 & 255, 255, light),
                  lerpChannel(color & 255, 255, light), alpha).endVertex();
    }

    private static void renderSkyFire(SlashOrbitEntity entity, float age, Matrix4f pose, VertexConsumer out) {
        int count = entity.blades();
        double halfAngle = Math.toRadians(entity.bladeHalfAngle());
        double rotation = entity.omega() * age;
        double sign = Math.copySign(1, entity.omega());
        float radius = entity.radius();
        float halfWidth = Math.max(0.05F, entity.thickness() * 0.5F);
        float height = 0.41F * Mth.clampedLerp(0.45F, 1, age / 2);
        int alpha = (int) (255 * Mth.clamp((entity.life() - age) / 3, 0, 1));
        for (int blade = 0; blade < count; blade++){
            double center = rotation + blade * (2 * Math.PI / count);
            for (int step = 0; step < 10; step++){
                float a = step / 10.0F;
                float b = (step + 1) / 10.0F;
                double start = center + sign * halfAngle * (2 * a - 1);
                double end = center + sign * halfAngle * (2 * b - 1);
                float taperA = Mth.sin(a * Mth.PI);
                float taperB = Mth.sin(b * Mth.PI);
                float outerA = radius + halfWidth * taperA;
                float outerB = radius + halfWidth * taperB;
                float innerA = radius - halfWidth * taperA;
                float innerB = radius - halfWidth * taperB;
                float riseA = height * taperA * a;
                float riseB = height * taperB * b;
                skyRibbon(out, pose, start, end, outerA, outerB, innerA, innerB, riseA, riseB, 0.14F,
                          entity.colorB(), alpha * 7 / 8);
                skyRibbon(out, pose, start, end, outerA, outerB, outerA - 0.085F * taperA, outerB - 0.085F * taperB,
                          riseA, riseB, 0.055F, 0xB35647, alpha);
                skyRibbon(out, pose, start, end, outerA, outerB, outerA - 0.023F * taperA, outerB - 0.023F * taperB,
                          riseA + 0.012F, riseB + 0.012F, 0.021F, entity.colorA(), alpha);
                if (step >= 3 && step <= 7){
                    skyRibbon(out, pose, start, end, innerA + 0.08F, innerB + 0.08F, innerA, innerB,
                              -riseA * 0.52F, -riseB * 0.52F, 0.01F, 0xCA7E72, alpha * 2 / 3);
                }
            }
        }
    }

    private static void skyRibbon(VertexConsumer out, Matrix4f pose, double start, double end, float outerA, float outerB,
                                  float innerA, float innerB, float yA, float yB, float drop, int color, int alpha) {
        skyVertex(out, pose, start, outerA, yA, color, alpha);
        skyVertex(out, pose, end, outerB, yB, color, alpha);
        skyVertex(out, pose, end, innerB, yB - drop, color, alpha);
        skyVertex(out, pose, start, innerA, yA - drop, color, alpha);
    }

    private static void skyVertex(VertexConsumer out, Matrix4f pose, double angle, float radius, float y, int color, int alpha) {
        out.vertex(pose, (float) (Math.cos(angle) * radius), y, (float) (Math.sin(angle) * radius))
           .color(color >> 16 & 255, color >> 8 & 255, color & 255, alpha).endVertex();
    }

    private static int getLayerCount(float radius, float thickness, int maxLayers) {
        float baseScale = radius / R_MID_UV;
        float innerRadius = Math.max(0.05f, radius - thickness);
        float visibleBandWorld =
                Math.max(0.02f, (R_OUT_UV - R_IN_UV) * baseScale);
        float stepWorld =
                Math.max(MIN_STEP_WORLD, visibleBandWorld * STEP_OVERLAP);
        return Mth.clamp(
                (int) Math.ceil((radius - innerRadius) / stepWorld) + 1,
                1, maxLayers);
    }

    private static MeshLod selectLod(double distanceSqr) {
        if (distanceSqr <= 16.0D * 16.0D){
            return NEAR_LOD;
        }
        if (distanceSqr <= 32.0D * 32.0D){
            return MEDIUM_LOD;
        }
        return FAR_LOD;
    }

    private void prepareGradientColors(SlashOrbitEntity.GradMode mode, float hueRoll, MeshLod lod, boolean cacheable) {
        int[] output = mode == SlashOrbitEntity.GradMode.RADIAL ? radialColors : angularColors;
        GradientKey key = cacheable ? new GradientKey(mixColorA, mixColorB, mixHsv, mode, lod) : null;
        int[] cached = key == null ? null : gradientCache.get(key);
        if (cached != null){
            System.arraycopy(cached, 0, output, 0, output.length);
            return;
        }
        if (mode == SlashOrbitEntity.GradMode.RADIAL){
            prepareRadialColors(hueRoll, lod.radialUSlices(), lod.radialVSlices());
        }else {
            prepareAngularColors(mode, hueRoll, lod.angularSlices());
        }
        if (key != null){
            if (gradientCache.size() >= MAX_CACHED_GRADIENTS){
                gradientCache.remove(gradientCache.keySet().iterator().next());
            }
            gradientCache.put(key, Arrays.copyOf(output, output.length));
        }
    }

    private void prepareAngularColors(
            SlashOrbitEntity.GradMode mode, float hueRoll, int slices) {
        int step = MAX_ANGULAR_SLICES / slices;
        for (int i = 0; i <= MAX_ANGULAR_SLICES; i += step) {
            float alongArc = (float) i / MAX_ANGULAR_SLICES;
            float gradient = mode == SlashOrbitEntity.GradMode.ANGULAR
                             ? wrap01(alongArc + hueRoll)
                             : wrap01(alongArc);
            angularColors[i] = mixPrepared(gradient);
        }
    }

    private void prepareRadialColors(float hueRoll, int uSlices, int vSlices) {
        int uStep = MAX_RADIAL_U_SLICES / uSlices;
        int vStep = MAX_RADIAL_V_SLICES / vSlices;
        for (int u = 0; u <= MAX_RADIAL_U_SLICES; u += uStep) {
            for (int v = 0; v <= MAX_RADIAL_V_SLICES; v += vStep) {
                int index = radialIndex(u, v);
                radialColors[index] = mixPrepared(wrap01(RADIAL_T[index] + hueRoll));
            }
        }
    }

    private static void renderSolidLayer(
            VertexConsumer consumer, Matrix4f pose, Matrix3f normal,
            float scale, int color, float alpha) {
        putQuad(
                consumer, pose, normal, scale,
                0f, 1f, 0f, 1f,
                color, color, color, color, alpha);
    }

    private void renderAngularLayer(
            VertexConsumer consumer, Matrix4f pose, Matrix3f normal,
            float scale, float alpha, int slices) {
        int colorStep = MAX_ANGULAR_SLICES / slices;
        for (int uIndex = 0; uIndex < slices; uIndex++) {
            float u0 = (float) uIndex / slices;
            float u1 = (float) (uIndex + 1) / slices;
            int color0 = angularColors[uIndex * colorStep];
            int color1 = angularColors[(uIndex + 1) * colorStep];

            putQuad(
                    consumer, pose, normal, scale,
                    u0, u1, 0f, 1f,
                    color0, color1, color1, color0, alpha);
        }
    }

    private void renderRadialLayer(
            VertexConsumer consumer, Matrix4f pose, Matrix3f normal,
            float scale, float alpha, int uSlices, int vSlices) {
        int uColorStep = MAX_RADIAL_U_SLICES / uSlices;
        int vColorStep = MAX_RADIAL_V_SLICES / vSlices;
        for (int uIndex = 0; uIndex < uSlices; uIndex++) {
            float u0 = (float) uIndex / uSlices;
            float u1 = (float) (uIndex + 1) / uSlices;

            for (int vIndex = 0; vIndex < vSlices; vIndex++) {
                float v0 = (float) vIndex / vSlices;
                float v1 = (float) (vIndex + 1) / vSlices;

                int colorU0 = uIndex * uColorStep;
                int colorU1 = (uIndex + 1) * uColorStep;
                int colorV0 = vIndex * vColorStep;
                int colorV1 = (vIndex + 1) * vColorStep;

                int lowerLeft = radialIndex(colorU0, colorV1);
                int lowerRight = radialIndex(colorU1, colorV1);
                int upperRight = radialIndex(colorU1, colorV0);
                int upperLeft = radialIndex(colorU0, colorV0);

                putQuad(
                        consumer, pose, normal, scale,
                        u0, u1, v0, v1,
                        radialColors[lowerLeft],
                        radialColors[lowerRight],
                        radialColors[upperRight],
                        radialColors[upperLeft],
                        alpha);
            }
        }
    }

    private static void putQuad(
            VertexConsumer consumer, Matrix4f pose, Matrix3f normal,
            float scale, float u0, float u1, float v0, float v1,
            int color00, int color10, int color11, int color01,
            float alpha) {
        float x0 = (u0 * 2f - 1f) * scale;
        float x1 = (u1 * 2f - 1f) * scale;
        float z0 = (1f - v1 * 2f) * scale;
        float z1 = (1f - v0 * 2f) * scale;

        putVertex(consumer, pose, normal, x0, z0, u0, v1, color00, alpha);
        putVertex(consumer, pose, normal, x1, z0, u1, v1, color10, alpha);
        putVertex(consumer, pose, normal, x1, z1, u1, v0, color11, alpha);
        putVertex(consumer, pose, normal, x0, z1, u0, v0, color01, alpha);
    }

    private static void putVertex(
            VertexConsumer consumer, Matrix4f pose, Matrix3f normal,
            float x, float z, float u, float v, int argb, float alpha) {
        float vertexAlpha = ((argb >>> 24) & 255) / 255f * alpha;
        float red = ((argb >>> 16) & 255) / 255f;
        float green = ((argb >>> 8) & 255) / 255f;
        float blue = (argb & 255) / 255f;

        consumer.vertex(pose, x, 0f, z)
                .color(red, green, blue, vertexAlpha)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(normal, 0f, 1f, 0f)
                .endVertex();
    }

    private static float[] createRadialParameters() {
        float[] result =
                new float[(MAX_RADIAL_U_SLICES + 1) * RADIAL_STRIDE];

        for (int uIndex = 0; uIndex <= MAX_RADIAL_U_SLICES; uIndex++) {
            float u = (float) uIndex / MAX_RADIAL_U_SLICES;
            for (int vIndex = 0; vIndex <= MAX_RADIAL_V_SLICES; vIndex++) {
                float v = (float) vIndex / MAX_RADIAL_V_SLICES;
                result[radialIndex(uIndex, vIndex)] =
                        radial01FromUv(u, v);
            }
        }
        return result;
    }

    private static int radialIndex(int uIndex, int vIndex) {
        return uIndex * RADIAL_STRIDE + vIndex;
    }

    private static float radial01FromUv(float u, float v) {
        float du = u - 0.5f;
        float dv = v - 0.5f;
        float normalizedRadius =
                Mth.clamp((float) Math.sqrt(du * du + dv * dv) / 0.5f, 0f, 1f);
        return Mth.clamp(
                (normalizedRadius - R_IN_UV) / (R_OUT_UV - R_IN_UV),
                0f, 1f);
    }

    private void prepareColorMixer(int colorA, int colorB, boolean hsv) {
        boolean useHsv = hsv && colorA != colorB;
        if (mixerReady && mixColorA == colorA && mixColorB == colorB && mixHsv == useHsv){
            return;
        }
        mixerReady = true;
        mixColorA = colorA;
        mixColorB = colorB;
        mixHsv = useHsv;

        if (mixHsv){
            decodeHsv(colorA, true);
            decodeHsv(colorB, false);
        }
    }

    private void decodeHsv(int argb, boolean first) {
        float red = ((argb >>> 16) & 255) / 255f;
        float green = ((argb >>> 8) & 255) / 255f;
        float blue = (argb & 255) / 255f;
        float max = Math.max(red, Math.max(green, blue));
        float min = Math.min(red, Math.min(green, blue));
        float delta = max - min;

        float hue = 0f;
        if (delta > 1.0E-6f){
            if (max == red){
                hue = ((green - blue) / delta) % 6f;
            }else if (max == green){
                hue = (blue - red) / delta + 2f;
            }else {
                hue = (red - green) / delta + 4f;
            }
            hue /= 6f;
            if (hue < 0f){
                hue += 1f;
            }
        }

        float saturation = max == 0f ? 0f : delta / max;
        if (first){
            hueA = hue;
            saturationA = saturation;
            valueA = max;
        }else {
            hueB = hue;
            saturationB = saturation;
            valueB = max;
        }
    }

    private int mixPrepared(float t) {
        t = Mth.clamp(t, 0f, 1f);
        if (mixColorA == mixColorB || t <= 0f){
            return mixColorA;
        }
        if (t >= 1f){
            return mixColorB;
        }
        return mixHsv ? mixHsv(t) : mixRgb(t);
    }

    private int mixRgb(float t) {
        int alpha = lerpChannel(
                (mixColorA >>> 24) & 255, (mixColorB >>> 24) & 255, t);
        int red = lerpChannel(
                (mixColorA >>> 16) & 255, (mixColorB >>> 16) & 255, t);
        int green = lerpChannel(
                (mixColorA >>> 8) & 255, (mixColorB >>> 8) & 255, t);
        int blue = lerpChannel(
                mixColorA & 255, mixColorB & 255, t);
        return alpha << 24 | red << 16 | green << 8 | blue;
    }

    private int mixHsv(float t) {
        float hueDelta = hueB - hueA;
        if (hueDelta > 0.5f){
            hueDelta -= 1f;
        }else if (hueDelta < -0.5f){
            hueDelta += 1f;
        }

        float hue = wrap01(hueA + hueDelta * t);
        float saturation = Mth.lerp(t, saturationA, saturationB);
        float value = Mth.lerp(t, valueA, valueB);
        int rgb = hsvToRgb(hue, saturation, value);
        int alpha = lerpChannel(
                (mixColorA >>> 24) & 255, (mixColorB >>> 24) & 255, t);
        return alpha << 24 | rgb;
    }

    private static int lerpChannel(int from, int to, float t) {
        return Mth.clamp((int) (from + (to - from) * t + 0.5f), 0, 255);
    }

    private static int hsvToRgb(float hue, float saturation, float value) {
        float sector = hue * 6f;
        int index = Mth.floor(sector) % 6;
        float fraction = sector - Mth.floor(sector);
        float p = value * (1f - saturation);
        float q = value * (1f - fraction * saturation);
        float t = value * (1f - (1f - fraction) * saturation);

        float red;
        float green;
        float blue;
        switch (index) {
            case 0 -> {
                red = value;
                green = t;
                blue = p;
            }
            case 1 -> {
                red = q;
                green = value;
                blue = p;
            }
            case 2 -> {
                red = p;
                green = value;
                blue = t;
            }
            case 3 -> {
                red = p;
                green = q;
                blue = value;
            }
            case 4 -> {
                red = t;
                green = p;
                blue = value;
            }
            default -> {
                red = value;
                green = p;
                blue = q;
            }
        }

        int packedRed = Mth.clamp((int) (red * 255f + 0.5f), 0, 255);
        int packedGreen = Mth.clamp((int) (green * 255f + 0.5f), 0, 255);
        int packedBlue = Mth.clamp((int) (blue * 255f + 0.5f), 0, 255);
        return packedRed << 16 | packedGreen << 8 | packedBlue;
    }

    private static float wrap01(float value) {
        value %= 1f;
        return value < 0f ? value + 1f : value;
    }

    /**
     * Close RADIAL rendering is capped at 16*4*8 = 512 quads instead of the former
     * 32*8*16 = 4096; medium/far entities become progressively cheaper.
     */
    private record MeshLod(int angularSlices, int radialUSlices, int radialVSlices, int maxLayers) {}

    private record GradientKey(int colorA, int colorB, boolean hsv, SlashOrbitEntity.GradMode mode, MeshLod lod) {}
}
