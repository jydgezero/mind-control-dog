package com.mindcontroldog.mj;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mindcontroldog.effect.WebBoundMobEffect;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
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
	void groundedEntityZipLaunchesUpwardOverFloorFrictionAndLedges() {
		// Player standing on flat ground aiming at a shorter mob (e.g. cow) 10 blocks away
		Vec3 playerCenter = new Vec3(0.0D, 65.35D, 0.0D);
		Vec3 mobCenter = new Vec3(0.0D, 64.70D, 10.0D);
		MJSwingPhysics.SwingStep step = MJSwingPhysics.step(
			playerCenter, Vec3.ZERO, mobCenter, 10.0D, false,
			new Vec3(0.0D, 0.0D, 1.0D), new Vec3(-1.0D, 0.0D, 0.0D),
			0.0F, 0.0F, false, false, true
		);

		assertFalse(step.clinging());
		assertTrue(step.velocity().z > 0.55D, "Expected crisp forward zip toward mob, got " + step.velocity());
		assertTrue(step.velocity().y >= 0.28D, "Expected ground-clearing upward leap when zipping from floor, got " + step.velocity());
	}

	@Test
	void rightClickWebBoundDurationIsThreeSecondsAndComboSlamSpecMatches() {
		assertEquals(60, WebBoundMobEffect.RIGHT_CLICK_DURATION_TICKS);
		assertEquals(10.0F, MJAerialComboManager.SLAM_DAMAGE);
		assertEquals(0, MJAerialComboManager.DEBUFF_AMPLIFIER); // Slowness I & Weakness I
		assertTrue(MJAerialComboManager.DEBUFF_DURATION_TICKS >= 60);
		assertTrue(MJAerialComboManager.SLAM_DROP_STEP > 0.5D && MJAerialComboManager.SLAM_DROP_STEP <= 1.25D);
	}

	@Test
	void aerialComboTrajectoryVaultsPlayerDirectlyAboveLaunchedTargetAndTracksMeteorSlam() {
		Vec3 origin = new Vec3(10.0D, 64.0D, 10.0D);
		float apex = 5.4F;
		double targetApexY = MJAerialComboManager.computeTargetY(origin.y, apex, MJAerialComboManager.PHASE_VAULT_OVER, 1.0F);
		Vec3 playerVaultPos = MJAerialComboManager.computePlayerPos(
			origin, 0.0F, apex, MJAerialComboManager.PHASE_VAULT_OVER, 1.0F, targetApexY, 1.8D
		);
		double yankedTargetY = MJAerialComboManager.computeTargetY(origin.y, apex, MJAerialComboManager.PHASE_WEB_YANK, 0.85F);
		Vec3 slamHigh = MJAerialComboManager.computePlayerPos(
			origin, 0.0F, apex, MJAerialComboManager.PHASE_METEOR_SLAM, 0.5F, origin.y + 4.0D, 1.8D
		);
		Vec3 slamLow = MJAerialComboManager.computePlayerPos(
			origin, 0.0F, apex, MJAerialComboManager.PHASE_METEOR_SLAM, 0.5F, origin.y + 1.0D, 1.8D
		);

		assertTrue(targetApexY >= origin.y + apex - 0.01D, "Target must be kicked high into the air");
		assertTrue(playerVaultPos.y > targetApexY + 1.8D, "Player must vault cleanly above the airborne target");
		assertTrue(yankedTargetY > targetApexY + 0.5D, "Web yank must pull cocooned target forcefully upward");
		assertEquals(3.0D, slamHigh.y - slamLow.y, 1.0E-6D, "Player boots must track synced currentTargetY 1:1 during meteor slam");
	}

	@Test
	void repeatedHitsOnSameTemporaryCobwebNeverExtendItsExpirationDeadline() {
		// Initial placement at tick 100 expires at tick 160 (60 ticks = 3s)
		long initial = FleetingBlocks.computeDeadlineForPlace(null, 100L, false);
		assertEquals(160L, initial);

		// Repeated right-clicks every 16 ticks (cooldown) must NEVER push the tick-160 expiration back
		assertEquals(160L, FleetingBlocks.computeDeadlineForPlace(initial, 116L, false));
		assertEquals(160L, FleetingBlocks.computeDeadlineForPlace(initial, 132L, false));
		assertEquals(160L, FleetingBlocks.computeDeadlineForPlace(initial, 148L, false));

		// Abnormal far-future deadline gets clamped safely down to now + 60
		assertEquals(200L, FleetingBlocks.computeDeadlineForPlace(999999L, 140L, false));

		// Powder snow uses negative deadlines (-now - 100) and also never extends on overlap
		long snowInitial = FleetingBlocks.computeDeadlineForPlace(null, 100L, true);
		assertEquals(-200L, snowInitial);
		assertEquals(-200L, FleetingBlocks.computeDeadlineForPlace(snowInitial, 140L, true));
	}

	@Test
	void webShooterNeverAppliesVanillaWeavingEffectWhichSpawnsPermanentCobwebsOnDeath() throws IOException {
		String codeOnly = Files.readAllLines(Path.of("src/main/java/com/mindcontroldog/mj/WebShooter.java")).stream()
			.map(line -> {
				int idx = line.indexOf("//");
				return idx >= 0 ? line.substring(0, idx) : line;
			})
			.reduce("", (a, b) -> a + "\n" + b);
		assertFalse(
			codeOnly.contains("MobEffects.WEAVING"),
			"WebShooter must not apply MobEffects.WEAVING because vanilla WeavingMobEffect spawns permanent untracked cobwebs on entity death"
		);
		assertTrue(
			codeOnly.contains("FleetingBlocks.place"),
			"WebShooter must still place temporary 2x2x2 cobwebs on hit"
		);
	}

	@Test
	void aerialComboManagerFiltersByDimensionDuringEndLevelTick() throws IOException {
		String source = Files.readString(Path.of("src/main/java/com/mindcontroldog/mj/MJAerialComboManager.java"));
		assertTrue(
			source.contains("if (!combo.dimension.equals(currentDim))"),
			"MJAerialComboManager.tick(ServerLevel) must skip non-matching dimensions so Nether/End ticks never abort Overworld combos"
		);
	}
}
