package com.mindcontroldog.bistro;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.zip.GZIPInputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class LensResourcesTest {
	private static final Path RES = Path.of("src/main/resources");
	private static final Path DATA = RES.resolve("data/mindcontroldog");
	private static final Path ASSETS = RES.resolve("assets/mindcontroldog");

	private static JsonObject json(Path file) throws IOException {
		return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
	}

	@Test
	void oneSpecialChestPerRestaurant() throws IOException {
		try (var in = new GZIPInputStream(Files.newInputStream(DATA.resolve("structure/restaurant_67.nbt")))) {
			String nbt = new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
			assertEquals(7, nbt.split("mindcontroldog:chests/restaurant_67", -1).length - 1);
			assertEquals(1, nbt.split("mindcontroldog:chests/restaurant_ap", -1).length - 1);
		}
		var pools = json(DATA.resolve("loot_table/chests/restaurant_ap.json")).getAsJsonArray("pools");
		assertEquals(2, pools.size());
		for (var pool : pools) assertEquals(1, pool.getAsJsonObject().get("rolls").getAsInt());
		assertEquals("mindcontroldog:chests/restaurant_67", pools.get(0).getAsJsonObject()
			.getAsJsonArray("entries").get(0).getAsJsonObject().get("value").getAsString());
		assertEquals("mindcontroldog:lens", pools.get(1).getAsJsonObject()
			.getAsJsonArray("entries").get(0).getAsJsonObject().get("name").getAsString());
	}

	@Test
	void localizationsAndAdvancementsAgree() throws IOException {
		Set<String> expected = null;
		for (String locale : List.of("zh_cn", "zh_tw", "en_us")) {
			var translations = json(ASSETS.resolve("lang/" + locale + ".json"));
			assertTrue(translations.has("item.mindcontroldog.lens"));
			var keys = translations.keySet().stream().filter(k -> k.startsWith("lens.")).collect(Collectors.toSet());
			if (expected == null) expected = keys;
			assertEquals(expected, keys);
			assertTrue(translations.get("lens.mindcontroldog.ap").getAsString().contains("DESTRUCTION 3,2,1 IN"));
			for (String id : List.of("found", "ap", "sober", "conflict")) {
				var display = json(DATA.resolve("advancement/lens/" + id + ".json")).getAsJsonObject("display");
				for (String field : List.of("title", "description")) {
					assertTrue(keys.contains(display.getAsJsonObject(field).get("translate").getAsString()));
				}
			}
		}
	}

	@Test
	void modelResolvesToTransparentTexture() throws IOException {
		assertEquals("mindcontroldog:item/lens", json(ASSETS.resolve("items/lens.json"))
			.getAsJsonObject("model").get("model").getAsString());
		assertEquals("mindcontroldog:item/lens", json(ASSETS.resolve("models/item/lens.json"))
			.getAsJsonObject("textures").get("layer0").getAsString());
		var image = ImageIO.read(ASSETS.resolve("textures/item/lens.png").toFile());
		assertEquals(128, image.getWidth());
		assertEquals(128, image.getHeight());
		assertTrue(image.getColorModel().hasAlpha());
	}
}
