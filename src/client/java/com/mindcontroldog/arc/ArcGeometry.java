package com.mindcontroldog.arc;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.ModelPart.*;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Vector3f;

/** Faceted plates on the normal humanoid skeleton. See tools/arc-suit.mjs for the mesh source. */
final class ArcGeometry {
    private record Bone(String name, float x, float y, float[][] faces) {}
    private static final Bone[] BONES = readBones();
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final int LIGHT_TILE = 56;
    final ModelPart root;
    boolean powered = true;

    private static Bone[] readBones() {
        try (var r = new InputStreamReader(Objects.requireNonNull(ArcGeometry.class.getResourceAsStream(
                "/assets/mindcontroldog/arc_suit.json")), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(r, Bone[].class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    ArcGeometry() {
        var bones = new LinkedHashMap<String, ModelPart>();
        for (Bone bone : BONES) {
            List<Cube> panels = new ArrayList<>();
            for (boolean lit : new boolean[]{false, true}) {
                var faces = new ArrayList<Polygon>();
                for (float[] face : bone.faces) {
                    if ((face[0] >= LIGHT_TILE) == lit) faces.add(polygon(bone, face));
                }
                for (int i = 0; i < faces.size(); i += 6) {
                    panels.add(batch(faces.subList(i, Math.min(i + 6, faces.size())), lit));
                }
            }
            Map<String, ModelPart> children = bone.name.equals("head")
                    ? Map.of("hat", new ModelPart(List.of(), Map.of())) : Map.of();
            var part = new ModelPart(panels, children);
            part.setInitialPose(PartPose.offset(bone.x, 24 - bone.y, 0));
            part.resetPose();
            bones.put(bone.name, part);
        }
        root = new ModelPart(List.of(), bones);
    }

    // A face stores a material index followed by four xyz positions in sixteenths of a block.
    // Coordinates in the file point up and toward the viewer. ModelPart uses down and back.
    private static Polygon polygon(Bone bone, float[] face) {
        int tile = (int)face[0];
        Vertex[] v = new Vertex[4];
        Vector3f[] p = new Vector3f[4];
        for (int i = 0; i < 4; i++) {
            int j = 1 + 3*i;
            p[i] = new Vector3f(face[j] - bone.x, bone.y - face[j+1], -face[j+2]);
            float u = ((tile % 8) * 16 + (i < 2 ? .5f : 15.5f)) / 128;
            float t = ((tile / 8) * 16 + (i == 0 || i == 3 ? .5f : 15.5f)) / 128;
            v[i] = new Vertex(p[i].x, p[i].y, p[i].z, u, t);
        }
        var normal = p[2].sub(p[0]).cross(p[3].sub(p[1])).normalize();
        return new Polygon(v, normal);
    }

    // Keep vanilla pose, visibility, overlay and outline handling. Group up to six custom
    // quads per vanilla cube, with real bounds for inventory previews and attachment points.
    private Cube batch(List<Polygon> faces, boolean lit) {
        Vector3f lo = new Vector3f(Float.POSITIVE_INFINITY), hi = new Vector3f(Float.NEGATIVE_INFINITY);
        var directions = EnumSet.noneOf(Direction.class);
        for (Polygon polygon : faces) {
            directions.add(DIRECTIONS[directions.size()]);
            for (Vertex v : polygon.vertices()) {
                var pos = new Vector3f(v.x(), v.y(), v.z());
                lo.min(pos);
                hi.max(pos);
            }
        }
        hi.sub(lo);
        var batch = new Cube(0, 0, lo.x, lo.y, lo.z, hi.x, hi.y, hi.z, 0, 0, 0, false, 128, 128, directions) {
            @Override public void compile(PoseStack.Pose pose, VertexConsumer out, int light, int overlay, int color) {
                super.compile(pose, out, lit && powered ? LightCoordsUtil.FULL_BRIGHT : light, overlay, color);
            }
        };
        faces.toArray(batch.polygons);
        return batch;
    }
}
