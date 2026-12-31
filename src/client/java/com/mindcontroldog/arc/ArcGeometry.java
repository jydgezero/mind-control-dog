package com.mindcontroldog.arc;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.core.Direction;

/**
 * Standard Minecraft CubeListBuilder / LayerDefinition loader for the Jarvis armor model.
 * See tools/arc-suit.mjs for the mesh and 512x512 atlas generator.
 */
final class ArcGeometry {
    static final int TILE_SIZE = 64;
    static final int ATLAS_SIZE = TILE_SIZE * 8;
    private static final int ALL_FACES = 0b111111;
    private static final Direction[] BIT_DIRECTIONS = {
        Direction.DOWN,
        Direction.UP,
        Direction.NORTH,
        Direction.SOUTH,
        Direction.WEST,
        Direction.EAST
    };

    private record Bone(String name, float x, float y, float[][] boxes) {}

    private static final Bone[] BONES = readBones();

    private ArcGeometry() {}

    private static Bone[] readBones() {
        try (var r = new InputStreamReader(Objects.requireNonNull(ArcGeometry.class.getResourceAsStream(
                "/assets/mindcontroldog/arc_suit.json")), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(r, Bone[].class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static LayerDefinition createLayer() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        for (Bone bone : BONES) {
            var cuboids = CubeListBuilder.create();
            for (float[] b : bone.boxes) {
                int tile = (int) b[0];
                int mask = (int) b[1];
                int u = (tile % 8) * TILE_SIZE + 1;
                int v = (tile / 8) * TILE_SIZE + 1;
                cuboids.texOffs(u, v);
                if (mask == ALL_FACES) {
                    cuboids.addBox(b[2], b[3], b[4], b[5], b[6], b[7]);
                } else {
                    cuboids.addBox(b[2], b[3], b[4], b[5], b[6], b[7], directions(mask));
                }
            }
            var part = root.addOrReplaceChild(bone.name, cuboids, PartPose.offset(bone.x, 24.0f - bone.y, 0.0f));
            if (bone.name.equals("head")) {
                part.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
            }
        }
        return LayerDefinition.create(mesh, ATLAS_SIZE, ATLAS_SIZE);
    }

    static ModelPart bake() {
        return createLayer().bakeRoot();
    }

    private static Set<Direction> directions(int mask) {
        var set = EnumSet.noneOf(Direction.class);
        for (int i = 0; i < BIT_DIRECTIONS.length; i++) {
            if ((mask & (1 << i)) != 0) {
                set.add(BIT_DIRECTIONS[i]);
            }
        }
        return set;
    }
}
