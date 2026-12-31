package com.mindcontroldog.mj;

import net.minecraft.world.phys.Vec3;

/**
 * Pure movie-style Spider-Man web-swinging, reeling, rappelling, and block-clinging physics.
 * Shared between client prediction ({@code MJClientGrapple}) and unit tests.
 */
public final class MJSwingPhysics {
	public static final double MIN_ROPE_LENGTH = 1.35D;
	public static final double CLING_DISTANCE = 2.25D;
	public static final double REEL_IN_SPEED = 0.38D;
	public static final double REEL_OUT_SPEED = 0.30D;
	public static final double MAX_SWING_SPEED = 2.05D;
	public static final double ENTITY_ZIP_SPEED = 1.32D;

	private MJSwingPhysics() {
	}

	public record SwingStep(Vec3 velocity, double ropeLength, boolean clinging) {
	}

	/**
	 * Computes one tick of Spider-Man spider-silk tether physics.
	 *
	 * @param playerCenter    anchor point on the player's body (chest/shoulder height)
	 * @param currentVel      player's current velocity vector
	 * @param anchor          world position of the latched silk point
	 * @param ropeLength      current taut rope length
	 * @param isBlockAnchor   true if anchored to a block (pendulum + cling, never auto-disconnects);
	 *                        false if anchored to a living entity (web-strike zip approach)
	 * @param lookForward     horizontal normalized forward direction
	 * @param lookRight       horizontal normalized right direction
	 * @param inputForward    -1, 0, or +1
	 * @param inputStrafe     -1, 0, or +1
	 * @param reelIn          true when holding Jump (Space) to reel silk in
	 * @param reelOut         true when holding Sneak (Shift) to let silk out
	 * @param onGround        whether the player is currently touching the ground
	 */
	public static SwingStep step(
		Vec3 playerCenter,
		Vec3 currentVel,
		Vec3 anchor,
		double ropeLength,
		boolean isBlockAnchor,
		Vec3 lookForward,
		Vec3 lookRight,
		float inputForward,
		float inputStrafe,
		boolean reelIn,
		boolean reelOut,
		boolean onGround
	) {
		Vec3 fromAnchor = playerCenter.subtract(anchor);
		double dist = fromAnchor.length();

		if (!isBlockAnchor) {
			// Entity anchor: Spider-Man Web-Strike zip approach with crisp ground-clearing leap arc
			if (dist < 1.0E-4D) {
				return new SwingStep(Vec3.ZERO, MIN_ROPE_LENGTH, false);
			}
			Vec3 toTarget = fromAnchor.scale(-1.0D / dist);
			double speed = Math.min(ENTITY_ZIP_SPEED, Math.max(0.92D, dist * 0.36D));
			double arcLift = (dist > 3.2D && toTarget.y > -0.35D) ? 0.16D : 0.085D;
			double desiredY = Math.clamp(toTarget.y * speed + arcLift, -0.95D, 1.25D);
			if (onGround && dist > 2.2D) {
				// Crisp Spider-Man launch off the floor so ground friction and 1-block ledges never stall approach
				desiredY = Math.max(desiredY, 0.34D);
			}
			Vec3 desired = new Vec3(
				toTarget.x * speed,
				desiredY,
				toTarget.z * speed
			);
			Vec3 blended = currentVel.lerp(desired, 0.65D);
			if (onGround && dist > 2.2D) {
				blended = new Vec3(blended.x, Math.max(blended.y, 0.30D), blended.z);
			}
			double nextLen = Math.max(0.8D, Math.min(ropeLength, dist) - 0.55D);
			return new SwingStep(blended, nextLen, false);
		}

		// Block anchor: adjust rope length from Space (reel in) / Shift (rappel)
		double nextLen = Math.max(MIN_ROPE_LENGTH, ropeLength);
		if (reelIn) {
			nextLen = Math.max(MIN_ROPE_LENGTH, Math.min(nextLen, dist) - REEL_IN_SPEED);
		} else if (reelOut) {
			nextLen = Math.min(MJGrappleManager.MAX_RANGE, nextLen + REEL_OUT_SPEED);
		}

		// Cling / fixed at anchored block (NEVER auto-disconnect on reaching block!)
		if (dist <= CLING_DISTANCE && (nextLen <= CLING_DISTANCE + 0.35D || reelIn)) {
			Vec3 pull = dist > 0.35D
				? fromAnchor.scale(-Math.min(0.28D, (dist - 0.35D) * 0.26D) / dist)
				: Vec3.ZERO;
			Vec3 microAdjust = lookForward.scale(inputForward * 0.04D).add(lookRight.scale(inputStrafe * 0.04D));
			// Cancel vanilla gravity (~0.08/tick) smoothly so player hangs / clings rock-solid at the block
			double vx = currentVel.x * 0.52D + pull.x + microAdjust.x;
			double vy = Math.clamp(currentVel.y * 0.42D + pull.y + 0.079D, -0.30D, 0.42D);
			double vz = currentVel.z * 0.52D + pull.z + microAdjust.z;
			return new SwingStep(new Vec3(vx, vy, vz), Math.min(nextLen, Math.max(MIN_ROPE_LENGTH, dist)), true);
		}

		if (dist < 1.0E-4D) {
			return new SwingStep(new Vec3(0.0D, 0.079D, 0.0D), MIN_ROPE_LENGTH, true);
		}

		// Unit vector pointing radially outward from anchor to player
		Vec3 radial = fromAnchor.scale(1.0D / dist);
		Vec3 vel = currentVel;

		// Active Space reel-in pull along silk line
		if (reelIn) {
			vel = vel.add(radial.scale(-0.17D));
		}

		// Pendulum taut-rope constraint: remove outward radial speed & convert fall into tangential swing arc!
		boolean taut = dist >= nextLen - 0.14D;
		if (taut) {
			double outward = vel.dot(radial);
			if (outward > 0.0D) {
				vel = vel.subtract(radial.scale(outward));
			}
			double stretch = dist - nextLen;
			if (stretch > 0.0D) {
				vel = vel.subtract(radial.scale(Math.min(0.68D, stretch * 0.34D)));
			}
			// Preserve cinematic swing momentum below the anchor against vanilla's 0.91 air drag
			if (playerCenter.y < anchor.y - 0.4D) {
				vel = new Vec3(vel.x * 1.045D, vel.y * 1.015D, vel.z * 1.045D);
			}
		}

		// Movie-style Spider-Man WASD swing pumping & lateral air carving projected onto the rope tangent plane
		Vec3 steer = lookForward.scale(inputForward).add(lookRight.scale(inputStrafe));
		if (steer.lengthSqr() > 1.0E-4D) {
			Vec3 steerNorm = steer.normalize();
			Vec3 tangent = taut
				? steerNorm.subtract(radial.scale(steerNorm.dot(radial)))
				: steerNorm;
			if (tangent.lengthSqr() > 1.0E-4D) {
				double pumpAccel = (playerCenter.y < anchor.y) ? 0.072D : 0.044D;
				vel = vel.add(tangent.normalize().scale(pumpAccel));
			}
		}

		// Crisp ground launch assist when shooting upward onto a ledge/roof from standing
		if (onGround && anchor.y > playerCenter.y + 1.1D && (inputForward != 0.0F || reelIn)) {
			vel = new Vec3(vel.x, Math.max(vel.y, 0.34D), vel.z);
		}

		// Smooth speed cap for controllable high-speed swinging
		double speedSq = vel.lengthSqr();
		if (speedSq > MAX_SWING_SPEED * MAX_SWING_SPEED) {
			vel = vel.scale(MAX_SWING_SPEED / Math.sqrt(speedSq));
		}

		return new SwingStep(vel, nextLen, false);
	}
}
