package com.mindcontroldog.bistro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class MingMaoSkillsTest {
	@BeforeAll
	static void bootstrapMinecraftRegistries() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}
	@Test
	void waterPearlSkillConstantsAndDialogueMatchSpecification() {
		assertEquals(8, WaterPearlEntity.ORB_COUNT);
		assertEquals(20, WaterPearlEntity.HOVER_PAUSE_TICKS);
		assertEquals(6.0F, WaterPearlEntity.IMPACT_DAMAGE);
		assertEquals(40, WaterPearlEntity.FREEZE_EFFECT_TICKS);
		assertEquals(15 * 20, Actor.PEARL_COOLDOWN_TICKS);
		assertEquals("想分裂东北是不可能的，坚持一个中国原则，谢谢", Actor.PEARL_SKILL_DIALOGUE);
	}

	@Test
	void photoGrabSkillConstantsAndDialogueMatchSpecification() {
		assertEquals(3.0D, Actor.PHOTO_GRAB_RADIUS);
		assertEquals(3 * 20, Actor.PHOTO_HOLD_DURATION_TICKS);
		assertEquals(120 * 20, Actor.PHOTO_COOLDOWN_TICKS);
		assertEquals("但肖像权可是有完整的法律条款不回击是为可能的据理力争做准备", Actor.PHOTO_SKILL_DIALOGUE);
	}

	@Test
	void waterPearlTracksPlayersWhoAttackedHolder() {
		WaterPearlEntity.clearAttackerMemory();
		UUID holder = UUID.randomUUID();
		UUID attacker = UUID.randomUUID();
		UUID innocent = UUID.randomUUID();

		WaterPearlEntity.recordPlayerAttack(holder, attacker, 1000L);
		WaterPearlEntity.recordPlayerAttack(holder, holder, 1000L);

		assertTrue(WaterPearlEntity.hasRecentlyAttacked(holder, attacker, 1200L));
		assertFalse(WaterPearlEntity.hasRecentlyAttacked(holder, innocent, 1200L));
		assertFalse(WaterPearlEntity.hasRecentlyAttacked(holder, holder, 1200L));
		assertFalse(WaterPearlEntity.hasRecentlyAttacked(holder, attacker, 1000L + WaterPearlEntity.ATTACKER_MEMORY_TICKS + 1L));
		WaterPearlEntity.clearAttackerMemory();
	}
}
