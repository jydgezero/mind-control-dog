package com.mindcontroldog.arc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class ArcModelIntegrityTest {
    private record Bone(String name, float x, float y, float[][] boxes) {}

    @Test
    void arcSuitJsonDefinesAllRequiredBonesAndValidStandardCuboids() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/assets/mindcontroldog/arc_suit.json")) {
            assertNotNull(in, "arc_suit.json must be present on classpath");
            Bone[] bones = new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), Bone[].class);
            assertNotNull(bones);

            Set<String> names = new HashSet<>();
            int totalBoxes = 0;
            int totalQuads = 0;
            for (Bone bone : bones) {
                names.add(bone.name);
                assertNotNull(bone.boxes, "bone.boxes must not be null for " + bone.name);
                assertTrue(bone.boxes.length > 0, "bone must contain cuboids: " + bone.name);
                for (float[] b : bone.boxes) {
                    assertEquals(8, b.length, "cuboid entry must have 8 floats [tile, mask, ox, oy, oz, w, h, d]");
                    int tile = (int) b[0];
                    int mask = (int) b[1];
                    float w = b[5], h = b[6], d = b[7];
                    assertTrue(tile >= 0 && tile < 64, "invalid tile index: " + tile);
                    assertTrue(mask > 0 && mask <= 63, "invalid face mask: " + mask);
                    assertTrue(w > 0 && h > 0 && d > 0, "cuboid dimensions must be strictly positive");
                    assertTrue(2.0f * (w + d) + 2.0f <= 64.0f, "cuboid U span exceeds 64px tile margin");
                    assertTrue(d + h + 2.0f <= 64.0f, "cuboid V span exceeds 64px tile margin");
                    totalBoxes++;
                    totalQuads += Integer.bitCount(mask);
                }
            }

            Set<String> expectedBones = Set.of(
                "head", "body", "right_arm", "left_arm", "right_leg", "left_leg",
                "jet-1", "jet1", "fin-1", "fin1"
            );
            assertEquals(expectedBones, names);
            assertTrue(totalBoxes >= 200, "expected detailed armor cuboids, got " + totalBoxes);
            assertTrue(totalQuads >= 1000, "expected full armor face count, got " + totalQuads);
        }
    }

    @Test
    void arcTexturesAreValid512AtlasesWithCorrectEmissiveMask() throws Exception {
        BufferedImage normal = readPng("/assets/mindcontroldog/textures/entity/arc.png");
        BufferedImage dark = readPng("/assets/mindcontroldog/textures/entity/arc_dark.png");
        BufferedImage glow = readPng("/assets/mindcontroldog/textures/entity/arc_glow.png");

        assertEquals(512, normal.getWidth());
        assertEquals(512, normal.getHeight());
        assertEquals(512, dark.getWidth());
        assertEquals(512, dark.getHeight());
        assertEquals(512, glow.getWidth());
        assertEquals(512, glow.getHeight());

        for (int tile = 0; tile < 64; tile++) {
            int px = (tile % 8) * 64 + 10;
            int py = (tile / 8) * 64 + 10;
            assertEquals(255, (normal.getRGB(px, py) >>> 24) & 0xFF, "arc.png tile " + tile + " should be opaque");
            assertEquals(255, (dark.getRGB(px, py) >>> 24) & 0xFF, "arc_dark.png tile " + tile + " should be opaque");
            int glowAlpha = (glow.getRGB(px, py) >>> 24) & 0xFF;
            assertEquals(tile >= 56 ? 255 : 0, glowAlpha, "arc_glow.png alpha mismatch on tile " + tile);
        }
    }

    private BufferedImage readPng(String path) throws Exception {
        try (InputStream in = getClass().getResourceAsStream(path)) {
            assertNotNull(in, "Missing texture resource: " + path);
            BufferedImage img = ImageIO.read(in);
            assertNotNull(img, "Invalid PNG: " + path);
            return img;
        }
    }
}
