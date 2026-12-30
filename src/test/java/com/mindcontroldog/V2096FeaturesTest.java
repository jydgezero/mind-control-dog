package com.mindcontroldog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mindcontroldog.bistro.Bistro;
import com.mindcontroldog.mj.MJGrappleHookEntity;
import com.mindcontroldog.mj.MJGrappleManager;
import com.mindcontroldog.titan.GauntletSkill;
import com.mindcontroldog.worldgen.Restaurant67Structure;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class V2096FeaturesTest {
	@BeforeAll
	static void bootstrapMinecraftRegistries() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}
	@Test
	void restaurant67StructureTargetsExactY67Surface() {
		assertEquals(67, Restaurant67Structure.TARGET_SURFACE_Y);
		assertEquals(66, Restaurant67Structure.START_Y);
	}

	@Test
	void alarmCooldownReducedFromOneMinute() {
		assertEquals(200, Bistro.ALARM_COOLDOWN_TICKS);
		assertTrue(Bistro.ALARM_COOLDOWN_TICKS < 1200);
	}

	@Test
	void mjGrappleUsesOneSecondCooldownAndArrivalThreshold() {
		assertEquals(20, MJGrappleManager.COOLDOWN_TICKS);
		assertTrue(MJGrappleManager.MAX_RANGE >= 32.0D);
		assertTrue(MJGrappleHookEntity.ARRIVAL_DISTANCE > 0.0D && MJGrappleHookEntity.ARRIVAL_DISTANCE <= 3.0D);
	}

	@Test
	void gauntletAltMenuCoversMainDefaultAndTransferredOffhandSkills() {
		assertEquals(4, GauntletSkill.values().length);
		assertEquals(GauntletSkill.MAIN_DEFAULT, GauntletSkill.byId(0));
		assertEquals(GauntletSkill.SPACE, GauntletSkill.byId(1));
		assertEquals(GauntletSkill.MIND, GauntletSkill.byId(2));
		assertEquals(GauntletSkill.SOUL, GauntletSkill.byId(3));
		assertEquals(GauntletSkill.MAIN_DEFAULT, GauntletSkill.byId(999));
	}
}
