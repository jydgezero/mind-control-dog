package com.mindcontroldog.mj;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mindcontroldog.effect.WebBoundMobEffect;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class MJWebCombatTest {
	@Test
	void pendulumPhysicsConvertsDownwardFallIntoTangentialSwingVelocity() {
		// Anchor is 10 blocks diagonally up-ahead from player; player is falling downward
		Vec3 anchor = new Vec3(0.0D, 20.0D, 10.0D);
		Vec3 playerCenter = new Vec3(0.0D, 12.0D, 4.0D); // dist = sqrt(64 + 36) = 10.0
		Vec3 falling = new Vec3(0.0D, -0.8D, 0.0D);
		Vec3 fwd = new Vec3(0.0D, 0.0D, 1.0D);
		Vec3 right = new Vec3(-1.0D, 0.0D, 0.0D);

		MJSwingPhysics.SwingStep step = MJSwingPhysics.step(
			playerCenter, falling, anchor, 10.0D, true,
			fwd, right, 1.0F, 0.0F, false, false, false
		);

		assertFalse(step.clinging());
		// Radial outward component must be arrested and converted into forward +Z swing arc speed!
		assertTrue(step.velocity().z > 0.35D, "Expected strong forward tangential swing velocity, got " + step.velocity());
		assertTrue(step.velocity().y > falling.y, "Expected rope tension to arrest pure downward drop");
	}

	@Test
	void blockAnchorClingsWithoutAutoDisconnectingWhenPlayerReachesBlock() {
		Vec3 anchor = new Vec3(0.0D, 15.0D, 0.0D);
		Vec3 nearAnchor = new Vec3(0.0D, 13.6D, 0.2D); // within CLING_DISTANCE (2.25)
		MJSwingPhysics.SwingStep step = MJSwingPhysics.step(
			nearAnchor, new Vec3(0.05D, -0.15D, 0.02D), anchor, 1.8D, true,
			new Vec3(0.0D, 0.0D, 1.0D), new Vec3(-1.0D, 0.0D, 0.0D),
			0.0F, 0.0F, false, false, false
		);

		assertTrue(step.clinging(), "Player reaching block anchor should enter fixed cling state rather than detaching");
		assertTrue(step.velocity().y > -0.1D, "Cling state should counter gravity so player stays fixed at block");
	}

	@Test
	void rightClickWebBoundDurationIsThreeSecondsAndComboSlamSpecMatches() {
		assertEquals(60, WebBoundMobEffect.RIGHT_CLICK_DURATION_TICKS);
		assertEquals(10.0F, MJAerialComboManager.SLAM_DAMAGE);
		assertEquals(0, MJAerialComboManager.DEBUFF_AMPLIFIER); // Slowness I & Weakness I
		assertTrue(MJAerialComboManager.DEBUFF_DURATION_TICKS >= 60);
	}

	@Test
	void aerialComboTrajectoryVaultsPlayerDirectlyAboveLaunchedTarget() {
		Vec3 origin = new Vec3(10.0D, 64.0D, 10.0D);
		float apex = 5.4F;
		double targetApexY = MJAerialComboManager.computeTargetY(origin.y, apex, MJAerialComboManager.PHASE_VAULT_OVER, 1.0F);
		Vec3 playerVaultPos = MJAerialComboManager.computePlayerPos(
			origin, 0.0F, apex, MJAerialComboManager.PHASE_VAULT_OVER, 1.0F, targetApexY, 1.8D
		);
		double yankedTargetY = MJAerialComboManager.computeTargetY(origin.y, apex, MJAerialComboManager.PHASE_WEB_YANK, 0.85F);

		assertTrue(targetApexY >= origin.y + apex - 0.01D, "Target must be kicked high into the air");
		assertTrue(playerVaultPos.y > targetApexY + 1.8D, "Player must vault cleanly above the airborne target");
		assertTrue(yankedTargetY > targetApexY + 0.5D, "Web yank must pull cocooned target forcefully upward");
	}
}
