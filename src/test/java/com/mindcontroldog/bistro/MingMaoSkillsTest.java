package com.mindcontroldog.bistro;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class MingMaoSkillsTest {
	@Test
	void waterPearlSkillConstantsMatchSpecification() {
		assertEquals(8, WaterPearlEntity.ORB_COUNT);
		assertEquals(20, WaterPearlEntity.HOVER_PAUSE_TICKS);
		assertEquals(6.0F, WaterPearlEntity.IMPACT_DAMAGE);
		assertEquals(40, WaterPearlEntity.FREEZE_EFFECT_TICKS);
		assertEquals(30 * 20, Actor.PEARL_COOLDOWN_TICKS);
	}

	@Test
	void photoGrabSkillConstantsMatchSpecification() {
		assertEquals(3.0D, Actor.PHOTO_GRAB_RADIUS);
		assertEquals(7 * 20, Actor.PHOTO_HOLD_DURATION_TICKS);
		assertEquals(120 * 20, Actor.PHOTO_COOLDOWN_TICKS);
	}
}
