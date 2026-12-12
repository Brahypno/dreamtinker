package org.brahypno.dreamtinker.library.client.sigil;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class FoundationHarvestVfx {
    private static final int LIFETIME = 17;
    private static final List<Tile> ACTIVE = new ArrayList<>();

    private FoundationHarvestVfx() {}

    static void play(S2CEntityLink message, long now) {
        boolean arrow = message.style() == S2CEntityLink.Style.ARROW_HARVEST;
        Vec3 normal = message.recipient().position();
        Direction face = Direction.getNearest(normal.x, normal.y, normal.z);
        Direction across = face.getAxis() == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
        Direction up = face.getAxis().isVertical() ? Direction.SOUTH : Direction.UP;
        List<BlockPos> ordered = message.sources().stream().map(source -> BlockPos.containing(source.position())).toList();
        Set<BlockPos> mined = arrow ? Set.of() : new HashSet<>(ordered);
        for (int i = 0; i < ordered.size(); i++){
            BlockPos pos = ordered.get(i);
            int delay = arrow ? i * 9 / ordered.size() : Math.min(11, i * 12 / Math.max(12, ordered.size()));
            int edges = 0;
            if (!arrow){
                if (!mined.contains(pos.relative(up))) edges |= 1;
                if (!mined.contains(pos.relative(up.getOpposite()))) edges |= 2;
                if (!mined.contains(pos.relative(across))) edges |= 4;
                if (!mined.contains(pos.relative(across.getOpposite()))) edges |= 8;
            }
            Vec3 surface = Vec3.atCenterOf(pos).add(normal.scale(0.505));
            ACTIVE.add(new Tile(surface, normal, Vec3.atLowerCornerOf(across.getNormal()), Vec3.atLowerCornerOf(up.getNormal()),
                                edges, now + delay, arrow));
        }
    }

    static void tick(ClientLevel level, long now) {
        ACTIVE.removeIf(tile -> now - tile.start >= LIFETIME);
        for (Tile tile : ACTIVE){
            if (now == tile.start + 1){
                Vec3 point = tile.center.add(tile.normal.scale(0.04));
                Vec3 motion = tile.normal.scale(0.055).add(0, 0.026, 0);
                var particle = tile.arrow ? ParticleTypes.WAX_OFF : ParticleTypes.SOUL_FIRE_FLAME;
                level.addParticle(particle, point.x, point.y, point.z, motion.x, motion.y, motion.z);
            }
        }
    }

    static void render(VertexConsumer out, Matrix4f matrix, Vec3 camera, long now, float partialTick) {
        for (Tile tile : ACTIVE){
            float age = now - tile.start + partialTick;
            Vec3 center = tile.center.subtract(camera);
            if (age < 0 || age >= LIFETIME || center.lengthSqr() > 40 * 40)
                continue;
            float fade = 1 - Mth.clamp((age - 4) / 13, 0, 1);
            int alpha = (int) (236 * fade);
            for (int edge = 0; edge < 4; edge++){
                if ((tile.edges & 1 << edge) == 0)
                    continue;
                Vec3 axis = edge < 2 ? tile.side : tile.up;
                Vec3 offset = (edge < 2 ? tile.up : tile.side).scale(edge % 2 == 0 ? 0.49 : -0.49);
                edge(out, matrix, center.add(offset), axis, offset.normalize().scale(-0.052), alpha);
            }
            for (int chip = 0; chip < (tile.arrow ? 5 : 3); chip++){
                double scatter = age / LIFETIME;
                double across = tile.arrow ? (chip - 2) * (0.12 + 0.035 * scatter) : (chip - 1) * (0.12 + 0.24 * scatter);
                double lift = (chip % 2 == 0 ? 0.17 : -0.18) + 0.21 * scatter - 0.14 * scatter * scatter;
                Vec3 point = center.add(tile.side.scale(across)).add(tile.up.scale(lift))
                                   .add(tile.normal.scale(tile.arrow ? 0.025 + 0.19 * scatter : 0.04 + scatter * (0.3 + chip * 0.12)));
                Vec3 tip = point.add(tile.up.scale((tile.arrow ? 0.19 : 0.14) * fade)).add(tile.side.scale(0.043));
                Vec3 left = point.add(tile.side.scale((tile.arrow ? -0.069 : -0.046) * fade));
                Vec3 right = point.add(tile.side.scale((tile.arrow ? 0.083 : 0.062) * fade));
                int shade = tile.arrow ? (chip % 2 == 0 ? 0xD18A38 : 0xBE755E) : 0x559494;
                int highlight = tile.arrow ? 0xFFE6A7 : 0xB2D8C5;
                quad(out, matrix, left, tip, right, point.subtract(tile.up.scale(0.057)), shade, alpha);
                quad(out, matrix, left, tip, point.add(tile.normal.scale(0.038)), point, highlight, alpha);
            }
        }
    }

    private static void edge(VertexConsumer out, Matrix4f matrix, Vec3 center, Vec3 axis, Vec3 inset, int alpha) {
        Vec3 a = center.subtract(axis.scale(0.46));
        Vec3 b = center.add(axis.scale(0.46));
        quad(out, matrix, a, b, b.add(inset), a.add(inset), 0x274B54, alpha);
        Vec3 tip = a.lerp(b, 0.32);
        quad(out, matrix, a, tip, tip.add(inset.scale(0.46)), a.add(inset.scale(0.46)), 0xB2D8C5, alpha);
        tip = b.lerp(a, 0.42);
        quad(out, matrix, b, tip, tip.add(inset.scale(0.46)), b.add(inset.scale(0.46)), 0x82BBA8, alpha);
    }

    private static void quad(VertexConsumer out, Matrix4f matrix, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color, int alpha) {
        vertex(out, matrix, a, color, alpha);
        vertex(out, matrix, b, color, alpha);
        vertex(out, matrix, c, color, alpha);
        vertex(out, matrix, d, color, alpha);
    }

    private static void vertex(VertexConsumer out, Matrix4f matrix, Vec3 point, int color, int alpha) {
        out.vertex(matrix, (float) point.x, (float) point.y, (float) point.z)
           .color(color >> 16 & 255, color >> 8 & 255, color & 255, alpha).endVertex();
    }

    private record Tile(Vec3 center, Vec3 normal, Vec3 side, Vec3 up, int edges, long start, boolean arrow) {}

    static boolean isEmpty() {
        return ACTIVE.isEmpty();
    }

    static void clear() {
        ACTIVE.clear();
    }
}
