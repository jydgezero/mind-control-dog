package com.mindcontroldog.bistro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.level.block.Rotation;
import org.junit.jupiter.api.Test;

class DomainChallengeTest {
	@Test
	void rainbowDomainTitleHasExactTextBoldAndMultipleColors() {
		MutableComponent title = DomainChallengeManager.buildRainbowDomainTitle();
		assertEquals("领域展开，67餐厅", title.getString());
		assertEquals(9, title.getSiblings().size());

		Set<TextColor> distinctColors = new HashSet<>();
		for (Component sibling : title.getSiblings()) {
			assertTrue(sibling.getStyle().isBold(), "Every character in the domain title must be bold");
			TextColor color = sibling.getStyle().getColor();
			assertTrue(color != null, "Every character in the domain title must have a color");
			distinctColors.add(color);
		}
		assertTrue(distinctColors.size() >= 6, "Domain title should be multi-colored");
	}

	@Test
	void restaurantRotationsMapAllCardinalEntrances() {
		assertEquals(Rotation.NONE, Restaurant67Placer.rotationForEntrance(Direction.SOUTH));
		assertEquals(Rotation.CLOCKWISE_90, Restaurant67Placer.rotationForEntrance(Direction.WEST));
		assertEquals(Rotation.CLOCKWISE_180, Restaurant67Placer.rotationForEntrance(Direction.NORTH));
		assertEquals(Rotation.COUNTERCLOCKWISE_90, Restaurant67Placer.rotationForEntrance(Direction.EAST));
	}

	@Test
	void challengeConstantsMatchSpecification() {
		assertEquals(120 * 20, DomainChallengeManager.CHALLENGE_DURATION_TICKS);
		assertEquals(3.0D, Clown67Entity.TRIGGER_RADIUS);
	}
}
