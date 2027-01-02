package com.mindcontroldog.mj;

import com.mindcontroldog.mixin.EntityAccessor;
import com.mindcontroldog.mixin.ServerGamePacketListenerImplAccessor;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntPredicate;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Server-side choreographer for MJ's Dominant Hand Spider-Man Aerial Slam Combo:
 * 1. GRAB: wraps target in "蛛丝围困" (Web Bound) & switches player to 3rd person.
 * 2. KICK_LAUNCH: launches cocooned target skyward while player vaults upward in a 360° flip.
 * 3. VAULT_OVER: player crests directly above the airborne target in Spider-Man crouch stance.
 * 4. WEB_YANK: shoots dual white spider-silk lines down from both hands and violently yanks target up.
 * 5. METEOR_SLAM: double-foot overhead axe-kick driving target straight into the floor for 10 damage,
 *    shattering Web Bound and inflicting Slowness I + Weakness I with shockwave VFX.
 * 6. LAND_POSE: brief 3-point superhero landing crouch before smoothly restoring camera & control.
 */
public final class MJAerialComboManager {
	public static final int PHASE_NONE = 0;
	public static final int PHASE_GRAB = 1;
	public static final int PHASE_KICK_LAUNCH = 2;
	public static final int PHASE_VAULT_OVER = 3;
	public static final int PHASE_WEB_YANK = 4;
	public static final int PHASE_METEOR_SLAM = 5;
	public static final int PHASE_LAND_POSE = 6;

	public static final int GRAB_TICKS = 6;
	public static final int KICK_LAUNCH_TICKS = 13;
	public static final int VAULT_OVER_TICKS = 8;
	public static final int WEB_YANK_TICKS = 12;
	public static final int MAX_SLAM_TICKS = 22;
	public static final int LAND_POSE_TICKS = 8;

	public static final float SLAM_DAMAGE = 10.0F;
	public static final int DEBUFF_DURATION_TICKS = 100; // 5 seconds of Slowness I + Weakness I
	public static final int DEBUFF_AMPLIFIER = 0;        // Level I (0-indexed amplifier)
	public static final double DEFAULT_TARGET_APEX = 5.4D;
	public static final double PLAYER_OVERHEAD_OFFSET = 2.25D;
	public static final double SLAM_DROP_STEP = 1.05D;
	private static final double EMERGENCY_RESYNC_DIST_SQ = 36.0D; // 6.0 blocks extreme lag guard

	private static final Map<UUID, ActiveCombo> ACTIVE_BY_PLAYER = new HashMap<>();
	private static final Map<UUID, UUID> TARGET_TO_PLAYER = new HashMap<>();
	private static IntPredicate clientComboEntityCheck = entityId -> false;

	private MJAerialComboManager() {
	}

	/**
	 * Registered by client entrypoint so common {@code EntityCobwebMixin} knows when a client-side
	 * entity is participating in an aerial combo even on dedicated multiplayer servers.
	 */
	public static void registerClientComboEntityCheck(IntPredicate predicate) {
		clientComboEntityCheck = predicate != null ? predicate : entityId -> false;
	}

	public static boolean isPlayerInCombo(UUID playerUuid) {
		return ACTIVE_BY_PLAYER.containsKey(playerUuid);
	}

	public static boolean isTargetInCombo(UUID targetUuid) {
		return TARGET_TO_PLAYER.containsKey(targetUuid);
	}

	public static boolean isEntityInCombo(Entity entity) {
		if (entity == null) {
			return false;
		}
		if (entity.level().isClientSide()) {
			return clientComboEntityCheck.test(entity.getId());
		}
		UUID uuid = entity.getUUID();
		return ACTIVE_BY_PLAYER.containsKey(uuid) || TARGET_TO_PLAYER.containsKey(uuid);
	}

	/**
	 * Deterministic choreographed player position shared between server & client for silky-smooth 3rd-person motion.
	 */
	public static Vec3 computePlayerPos(
		Vec3 origin,
		float facingYawDeg,
		float targetApex,
		int phase,
		float phaseProgress,
		double currentTargetY,
		double targetHeight
	) {
		double rad = Math.toRadians(facingYawDeg);
		// Forward vector faces from player toward target; back vector is opposite
		Vec3 back = new Vec3(Math.sin(rad), 0.0D, -Math.cos(rad));
		float t = Math.clamp(phaseProgress, 0.0F, 1.0F);

		return switch (phase) {
			case PHASE_GRAB -> origin.add(back.scale(1.30D)).add(0.0D, 0.08D, 0.0D);
			case PHASE_KICK_LAUNCH -> {
				double ease = 1.0D - Math.pow(1.0D - t, 2.4D);
				double horiz = Mth.lerp(ease, 1.30D, 0.65D);
				double y = origin.y + ease * (targetApex + 1.05D);
				yield new Vec3(origin.x + back.x * horiz, y, origin.z + back.z * horiz);
			}
			case PHASE_VAULT_OVER -> {
				double ease = t * t * (3.0D - 2.0D * t);
				double horiz = Mth.lerp(ease, 0.65D, 0.15D);
				double y = Mth.lerp(ease, origin.y + targetApex + 1.05D, origin.y + targetApex + PLAYER_OVERHEAD_OFFSET);
				yield new Vec3(origin.x + back.x * horiz, y, origin.z + back.z * horiz);
			}
			case PHASE_WEB_YANK -> {
				// Slight dramatic recoil rise while yanking target upward with dual silk strands
				double recoil = Math.sin(t * Math.PI) * 0.35D;
				double y = origin.y + targetApex + PLAYER_OVERHEAD_OFFSET + recoil;
				yield new Vec3(origin.x + back.x * 0.15D, y, origin.z + back.z * 0.15D);
			}
			case PHASE_METEOR_SLAM -> {
				// Boots locked directly above target's head/back driving straight into the floor!
				double y = currentTargetY + Math.max(1.05D, targetHeight * 0.78D);
				yield new Vec3(origin.x + back.x * 0.25D, y, origin.z + back.z * 0.25D);
			}
			case PHASE_LAND_POSE -> {
				double ease = 1.0D - Math.pow(1.0D - t, 2.0D);
				double horiz = Mth.lerp(ease, 0.55D, 1.75D);
				double hop = Math.sin(t * Math.PI) * 0.42D;
				yield new Vec3(origin.x + back.x * horiz, currentTargetY + hop, origin.z + back.z * horiz);
			}
			default -> origin;
		};
	}

	/**
	 * Deterministic target Y height during aerial launch, hangtime, and dual-web yank.
	 */
	public static double computeTargetY(double originY, float targetApex, int phase, float phaseProgress) {
		float t = Math.clamp(phaseProgress, 0.0F, 1.0F);
		return switch (phase) {
			case PHASE_GRAB -> originY;
			case PHASE_KICK_LAUNCH -> {
				double ease = 1.0D - Math.pow(1.0D - t, 2.8D);
				yield originY + ease * targetApex;
			}
			case PHASE_VAULT_OVER -> originY + targetApex + Math.sin(t * Math.PI) * 0.18D;
			case PHASE_WEB_YANK -> {
				// Violently yanked upward ~0.85 blocks right beneath Spider-Man's feet!
				double yankEase = t < 0.70F ? (t / 0.70F) : 1.0D;
				yield originY + targetApex + Math.sin(yankEase * Math.PI * 0.5D) * 0.85D;
			}
			default -> originY;
		};
	}

	public static boolean startCombo(ServerLevel level, ServerPlayer player, LivingEntity target) {
		if (!player.isAlive() || player.isSpectator() || !target.isAlive() || target.isSpectator()) {
			return false;
		}
		if (ACTIVE_BY_PLAYER.containsKey(player.getUUID()) || TARGET_TO_PLAYER.containsKey(target.getUUID())) {
			return false;
		}

		// Disembark mounts/vehicles so combo motion is never blocked
		if (player.isPassenger()) {
			player.stopRiding();
		}
		if (target.isPassenger()) {
			target.stopRiding();
		}

		// Cleanly detach active grapple hook without triggering premature cooldown
		MJGrappleManager.detachHookSilently(player);

		// Compute safe vertical headroom so indoors/caves never clip player or target into a ceiling
		Vec3 origin = target.position();
		BlockHitResult roofHit = level.clip(
			new ClipContext(
				origin.add(0.0D, 0.5D, 0.0D),
				origin.add(0.0D, DEFAULT_TARGET_APEX + PLAYER_OVERHEAD_OFFSET + 2.4D, 0.0D),
				ClipContext.Block.COLLIDER,
				ClipContext.Fluid.NONE,
				target
			)
		);
		double ceilingY = roofHit.getType() == HitResult.Type.BLOCK
			? roofHit.getLocation().y
			: origin.y + DEFAULT_TARGET_APEX + PLAYER_OVERHEAD_OFFSET + 2.4D;
		double headroom = ceilingY - origin.y;
		float safeApex = (float) Math.clamp(headroom - PLAYER_OVERHEAD_OFFSET - 2.0D, 1.8D, DEFAULT_TARGET_APEX);

		// Pick a wall-free facing yaw (preferring player -> target, rotating if a solid wall is right behind)
		double dx = origin.x - player.getX();
		double dz = origin.z - player.getZ();
		float baseYaw = (dx * dx + dz * dz) > 1.0E-4D
			? (float) (Math.toDegrees(Math.atan2(-dx, dz)))
			: player.getYRot();
		float facingYaw = pickClearFacingYaw(level, player, origin, baseYaw);

		// Capture prior physics states BEFORE modifying them!
		boolean targetWasNoGravity = target.isNoGravity();
		boolean playerWasNoGravity = player.isNoGravity();
		boolean playerWasFlying = player.getAbilities().flying;

		// Immediately wrap target in "蛛丝围困" (Web Bound)
		WebBoundHelper.apply(level, target, 160);
		if (target instanceof Mob mob) {
			mob.getNavigation().stop();
		}
		target.setNoGravity(true);
		target.setDeltaMovement(Vec3.ZERO);
		target.setOnGround(false);
		target.resetFallDistance();
		((EntityAccessor) target).mindcontroldog$setStuckSpeedMultiplier(Vec3.ZERO);

		// Disable player gravity & Creative flight drag cleanly for the duration of the choreography
		player.setNoGravity(true);
		player.setOnGround(false);
		player.resetFallDistance();
		player.applyPostImpulseGraceTime(25);
		((EntityAccessor) player).mindcontroldog$setStuckSpeedMultiplier(Vec3.ZERO);
		((ServerGamePacketListenerImplAccessor) player.connection).mindcontroldog$setAboveGroundTickCount(0);
		if (playerWasFlying) {
			player.getAbilities().flying = false;
			player.onUpdateAbilities();
		}

		ActiveCombo combo = new ActiveCombo(
			level.dimension(),
			player.getUUID(),
			target.getUUID(),
			player.getId(),
			target.getId(),
			origin,
			facingYaw,
			safeApex,
			targetWasNoGravity,
			playerWasNoGravity,
			playerWasFlying
		);
		ACTIVE_BY_PLAYER.put(player.getUUID(), combo);
		TARGET_TO_PLAYER.put(target.getUUID(), player.getUUID());

		// Play dramatic web-grab sound + silk burst
		level.playSound(null, origin.x, origin.y + 1.0D, origin.z, SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 1.1F, 1.35F);
		level.sendParticles(ParticleTypes.CLOUD, origin.x, origin.y + target.getBbHeight() * 0.5D, origin.z, 10, 0.35D, 0.35D, 0.35D, 0.04D);

		broadcast(level, combo);
		return true;
	}

	private static float pickClearFacingYaw(ServerLevel level, ServerPlayer player, Vec3 origin, float baseYaw) {
		float[] offsets = {0.0F, 90.0F, -90.0F, 180.0F};
		float bestYaw = baseYaw;
		double bestClearance = -1.0D;
		Vec3 probeStart = origin.add(0.0D, 0.95D, 0.0D);
		for (float offset : offsets) {
			float candidateYaw = Mth.wrapDegrees(baseYaw + offset);
			double rad = Math.toRadians(candidateYaw);
			Vec3 back = new Vec3(Math.sin(rad), 0.0D, -Math.cos(rad));
			Vec3 probeEnd = probeStart.add(back.scale(2.0D));
			BlockHitResult hit = level.clip(
				new ClipContext(probeStart, probeEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)
			);
			double clearance = hit.getType() == HitResult.Type.BLOCK
				? probeStart.distanceTo(hit.getLocation())
				: 2.0D;
			if (clearance >= 1.55D) {
				return candidateYaw;
			}
			if (clearance > bestClearance) {
				bestClearance = clearance;
				bestYaw = candidateYaw;
			}
		}
		return bestYaw;
	}

	public static void tick(ServerLevel level) {
		if (ACTIVE_BY_PLAYER.isEmpty()) {
			return;
		}
		ResourceKey<Level> currentDim = level.dimension();
		Iterator<Map.Entry<UUID, ActiveCombo>> it = ACTIVE_BY_PLAYER.entrySet().iterator();
		while (it.hasNext()) {
			ActiveCombo combo = it.next().getValue();
			// CRITICAL: END_LEVEL_TICK fires once per dimension (Overworld, Nether, End, Overbearing)!
			// Never process or abort a combo while ticking a different dimension!
			if (!combo.dimension.equals(currentDim)) {
				continue;
			}
			ServerPlayer player = level.getServer().getPlayerList().getPlayer(combo.playerUuid);
			Entity targetEntity = level.getEntity(combo.targetUuid);
			if (player == null || player.level() != level || !player.isAlive() || player.isSpectator()) {
				cleanupTarget(level, targetEntity, combo);
				TARGET_TO_PLAYER.remove(combo.targetUuid);
				if (player != null) {
					restorePlayerPhysics(player, combo);
					broadcastEnd(level, combo, player);
				}
				it.remove();
				continue;
			}

			// Allow LAND_POSE to finish cleanly even if the slam killed the target!
			LivingEntity target = targetEntity instanceof LivingEntity le ? le : null;
			if (combo.phase != PHASE_LAND_POSE && (target == null || !target.isAlive())) {
				cleanupTarget(level, targetEntity, combo);
				TARGET_TO_PLAYER.remove(combo.targetUuid);
				finishPlayer(level, player, combo);
				it.remove();
				continue;
			}

			if (stepCombo(level, player, target, combo)) {
				TARGET_TO_PLAYER.remove(combo.targetUuid);
				finishPlayer(level, player, combo);
				it.remove();
			}
		}
	}

	private static boolean stepCombo(ServerLevel level, ServerPlayer player, LivingEntity target, ActiveCombo combo) {
		// Keep player weightless, cobweb-free, fall-safe, and exempt from vanilla moved-wrongly rubberbanding
		player.setNoGravity(true);
		player.resetFallDistance();
		player.applyPostImpulseGraceTime(20);
		((EntityAccessor) player).mindcontroldog$setStuckSpeedMultiplier(Vec3.ZERO);
		((ServerGamePacketListenerImplAccessor) player.connection).mindcontroldog$setAboveGroundTickCount(0);
		if (player.getAbilities().flying) {
			player.getAbilities().flying = false;
			player.onUpdateAbilities();
		}

		if (target != null && target.isAlive()) {
			target.resetFallDistance();
			((EntityAccessor) target).mindcontroldog$setStuckSpeedMultiplier(Vec3.ZERO);
			if (target instanceof Mob mob) {
				mob.getNavigation().stop();
			}
		}

		switch (combo.phase) {
			case PHASE_GRAB -> {
				float progress = combo.phaseTick / (float) GRAB_TICKS;
				combo.currentTargetY = combo.origin.y;
				holdTargetAt(level, target, combo.origin.x, combo.currentTargetY, combo.origin.z, false);
				validateServerPlayerSync(
					player,
					computePlayerPos(combo.origin, combo.facingYaw, combo.targetApex, PHASE_GRAB, progress, combo.currentTargetY, target.getBbHeight())
				);
				if (combo.phaseTick % 2 == 0) {
					emitSilkRing(level, target.getBoundingBox().getCenter(), Math.max(0.55D, target.getBbWidth() * 0.72D), 8);
				}
				combo.phaseTick++;
				if (combo.phaseTick >= GRAB_TICKS) {
					enterPhase(level, combo, PHASE_KICK_LAUNCH);
					return false;
				}
			}
			case PHASE_KICK_LAUNCH -> {
				if (combo.phaseTick == 0) {
					// Explosive upward Spider-Man rising kick VFX & SFX!
					Vec3 hitCenter = target.getBoundingBox().getCenter();
					level.playSound(null, hitCenter.x, hitCenter.y, hitCenter.z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.25F, 1.15F);
					level.playSound(null, hitCenter.x, hitCenter.y, hitCenter.z, SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.0F, 1.25F);
					level.playSound(null, hitCenter.x, hitCenter.y, hitCenter.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.1F, 1.3F);
					level.sendParticles(ParticleTypes.SWEEP_ATTACK, hitCenter.x, hitCenter.y + 0.3D, hitCenter.z, 3, 0.3D, 0.3D, 0.3D, 0.0D);
					level.sendParticles(ParticleTypes.CRIT, hitCenter.x, hitCenter.y, hitCenter.z, 18, 0.45D, 0.45D, 0.45D, 0.22D);
					emitSilkRing(level, hitCenter, 1.35D, 16);
				}
				float progress = combo.phaseTick / (float) KICK_LAUNCH_TICKS;
				combo.currentTargetY = computeTargetY(combo.origin.y, combo.targetApex, PHASE_KICK_LAUNCH, progress);
				holdTargetAt(level, target, combo.origin.x, combo.currentTargetY, combo.origin.z, true);
				validateServerPlayerSync(
					player,
					computePlayerPos(combo.origin, combo.facingYaw, combo.targetApex, PHASE_KICK_LAUNCH, progress, combo.currentTargetY, target.getBbHeight())
				);

				// Rising silk & wind trails on both player and airborne cocooned target
				level.sendParticles(WebShooter.THREAD, target.getX(), target.getY() + 0.5D, target.getZ(), 3, 0.25D, 0.25D, 0.25D, 0.02D);
				level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.4D, player.getZ(), 2, 0.2D, 0.15D, 0.2D, 0.02D);

				combo.phaseTick++;
				if (combo.phaseTick >= KICK_LAUNCH_TICKS) {
					enterPhase(level, combo, PHASE_VAULT_OVER);
					return false;
				}
			}
			case PHASE_VAULT_OVER -> {
				if (combo.phaseTick == 0) {
					level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 0.85F, 1.45F);
				}
				float progress = combo.phaseTick / (float) VAULT_OVER_TICKS;
				combo.currentTargetY = computeTargetY(combo.origin.y, combo.targetApex, PHASE_VAULT_OVER, progress);
				holdTargetAt(level, target, combo.origin.x, combo.currentTargetY, combo.origin.z, true);
				validateServerPlayerSync(
					player,
					computePlayerPos(combo.origin, combo.facingYaw, combo.targetApex, PHASE_VAULT_OVER, progress, combo.currentTargetY, target.getBbHeight())
				);
				if (combo.phaseTick % 2 == 0) {
					level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 0.4D, player.getZ(), 2, 0.25D, 0.15D, 0.25D, 0.01D);
				}
				combo.phaseTick++;
				if (combo.phaseTick >= VAULT_OVER_TICKS) {
					enterPhase(level, combo, PHASE_WEB_YANK);
					return false;
				}
			}
			case PHASE_WEB_YANK -> {
				if (combo.phaseTick == 0) {
					// THWIP! THWIP! Dual overhead spider-silk latch!
					level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 1.1F, 1.65F);
					level.playSound(null, target.getX(), target.getY() + 0.8D, target.getZ(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 1.2F, 1.15F);
					emitSilkRing(level, target.getBoundingBox().getCenter(), 1.1D, 14);
				}
				if (combo.phaseTick == 5) {
					// Violent upward yank tension burst!
					level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_RIPTIDE_2.value(), SoundSource.PLAYERS, 0.95F, 1.35F);
					Vec3 mid = player.position().lerp(target.getBoundingBox().getCenter(), 0.5D);
					emitSilkRing(level, mid, 0.85D, 12);
					level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + target.getBbHeight() * 0.6D, target.getZ(), 10, 0.35D, 0.35D, 0.35D, 0.15D);
				}
				float progress = combo.phaseTick / (float) WEB_YANK_TICKS;
				combo.currentTargetY = computeTargetY(combo.origin.y, combo.targetApex, PHASE_WEB_YANK, progress);
				holdTargetAt(level, target, combo.origin.x, combo.currentTargetY, combo.origin.z, true);
				validateServerPlayerSync(
					player,
					computePlayerPos(combo.origin, combo.facingYaw, combo.targetApex, PHASE_WEB_YANK, progress, combo.currentTargetY, target.getBbHeight())
				);

				// Silk tension particles streaking between Spider-Man's hands and the cocooned target
				Vec3 pHand = player.position().add(0.0D, 0.9D, 0.0D);
				Vec3 tMid = target.getBoundingBox().getCenter();
				for (int i = 1; i <= 3; i++) {
					Vec3 pt = pHand.lerp(tMid, i * 0.25D);
					level.sendParticles(WebShooter.THREAD, pt.x, pt.y, pt.z, 2, 0.08D, 0.05D, 0.08D, 0.0D);
				}

				combo.phaseTick++;
				if (combo.phaseTick >= WEB_YANK_TICKS) {
					enterPhase(level, combo, PHASE_METEOR_SLAM);
					return false;
				}
			}
			case PHASE_METEOR_SLAM -> {
				if (combo.phaseTick == 0) {
					// Overhead double-foot meteor axe-kick plunge!
					level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.MACE_SMASH_AIR, SoundSource.PLAYERS, 1.25F, 1.15F);
					level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.PLAYERS, 1.0F, 1.2F);
					level.sendParticles(ParticleTypes.SWEEP_ATTACK, player.getX(), player.getY() + 0.2D, player.getZ(), 2, 0.2D, 0.2D, 0.2D, 0.0D);
				}

				Vec3 startProbe = new Vec3(combo.origin.x, combo.currentTargetY + 0.25D, combo.origin.z);
				Vec3 endProbe = new Vec3(combo.origin.x, combo.currentTargetY - SLAM_DROP_STEP - 0.15D, combo.origin.z);
				BlockHitResult floorHit = level.clip(
					new ClipContext(startProbe, endProbe, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target)
				);

				boolean impacted = false;
				double nextTargetY;
				if (floorHit.getType() == HitResult.Type.BLOCK) {
					nextTargetY = floorHit.getLocation().y;
					impacted = true;
				} else {
					nextTargetY = combo.currentTargetY - SLAM_DROP_STEP;
					if (nextTargetY <= combo.origin.y + 0.05D || combo.phaseTick >= MAX_SLAM_TICKS - 1) {
						nextTargetY = Math.min(nextTargetY, combo.origin.y);
						impacted = true;
					}
				}
				combo.currentTargetY = nextTargetY;
				holdTargetAt(level, target, combo.origin.x, nextTargetY, combo.origin.z, !impacted);
				validateServerPlayerSync(
					player,
					computePlayerPos(combo.origin, combo.facingYaw, combo.targetApex, PHASE_METEOR_SLAM, 0.5F, nextTargetY, target.getBbHeight())
				);

				// Spiraling meteor-dive silk & wind vortex cone
				double spiralAngle = combo.phaseTick * 1.45D;
				for (int k = 0; k < 2; k++) {
					double a = spiralAngle + k * Math.PI;
					double r = 0.72D;
					level.sendParticles(
						WebShooter.THREAD,
						combo.origin.x + Math.cos(a) * r,
						nextTargetY + 1.0D,
						combo.origin.z + Math.sin(a) * r,
						2,
						0.05D,
						0.12D,
						0.05D,
						0.02D
					);
				}
				level.sendParticles(ParticleTypes.CLOUD, combo.origin.x, nextTargetY + 1.4D, combo.origin.z, 3, 0.25D, 0.25D, 0.25D, 0.04D);

				combo.phaseTick++;
				if (impacted) {
					executeGroundSlamImpact(level, player, target, combo, nextTargetY);
					enterPhase(level, combo, PHASE_LAND_POSE);
					return false;
				}
			}
			case PHASE_LAND_POSE -> {
				float progress = combo.phaseTick / (float) LAND_POSE_TICKS;
				validateServerPlayerSync(
					player,
					computePlayerPos(combo.origin, combo.facingYaw, combo.targetApex, PHASE_LAND_POSE, progress, combo.currentTargetY, 1.8D)
				);
				combo.phaseTick++;
				if (combo.phaseTick >= LAND_POSE_TICKS) {
					return true;
				}
			}
			default -> {
				return true;
			}
		}

		broadcast(level, combo);
		return false;
	}

	private static void executeGroundSlamImpact(
		ServerLevel level,
		ServerPlayer player,
		LivingEntity target,
		ActiveCombo combo,
		double floorY
	) {
		// Restore target gravity before impact knockback/damage
		target.setNoGravity(combo.targetWasNoGravity);
		target.setDeltaMovement(0.0D, -0.35D, 0.0D);
		target.syncVelocity = true;

		// 1. Cancel "蛛丝围困" (Web Bound) and shatter the 3D silk cocoon!
		WebBoundHelper.clear(level, target, true);

		// 2. Deal exact 10.0 damage attributed to the player (clear brief i-frames so slam never fizzles)
		target.setInvulnerableTime(0);
		target.hurtServer(level, WebShooter.damage(level, WebShooter.PUNCH, player), SLAM_DAMAGE);

		// 3. Inflict Slowness I (amplifier 0) and Weakness I (amplifier 0)
		if (target.isAlive()) {
			target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, DEBUFF_DURATION_TICKS, DEBUFF_AMPLIFIER), player);
			target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, DEBUFF_DURATION_TICKS, DEBUFF_AMPLIFIER), player);
		}

		// 4. Cinematic Spider-Man ground crater shockwave VFX + SFX!
		Vec3 impact = new Vec3(combo.origin.x, floorY + 0.15D, combo.origin.z);
		level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.45F, 0.92F);
		level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.95F, 1.15F);
		level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.SPIDER_STEP, SoundSource.PLAYERS, 1.25F, 0.65F);

		level.sendParticles(ParticleTypes.EXPLOSION, impact.x, impact.y + 0.2D, impact.z, 2, 0.25D, 0.15D, 0.25D, 0.0D);
		level.sendParticles(ParticleTypes.SWEEP_ATTACK, impact.x, impact.y + 0.45D, impact.z, 4, 0.85D, 0.15D, 0.85D, 0.0D);
		level.sendParticles(ParticleTypes.CRIT, impact.x, impact.y + 0.35D, impact.z, 28, 0.85D, 0.4D, 0.85D, 0.32D);

		// Dual expanding shockwave rings of white silk + cloud dust
		emitSilkRing(level, impact, 1.8D, 24);
		emitSilkRing(level, impact.add(0.0D, 0.12D, 0.0D), 3.1D, 32);
		for (int i = 0; i < 20; i++) {
			double a = (Math.PI * 2.0D * i) / 20.0D;
			level.sendParticles(
				ParticleTypes.CLOUD,
				impact.x + Math.cos(a) * 1.4D,
				impact.y + 0.15D,
				impact.z + Math.sin(a) * 1.4D,
				1,
				Math.cos(a) * 0.22D,
				0.08D,
				Math.sin(a) * 0.22D,
				0.12D
			);
		}

		// Shattered floor-block debris particles
		BlockPos floorPos = BlockPos.containing(combo.origin.x, floorY - 0.5D, combo.origin.z);
		BlockState floorState = level.getBlockState(floorPos);
		if (floorState.isAir()) {
			floorState = Blocks.STONE.defaultBlockState();
		}
		level.sendParticles(
			new BlockParticleOption(ParticleTypes.BLOCK, floorState),
			impact.x,
			impact.y + 0.2D,
			impact.z,
			36,
			1.1D,
			0.25D,
			1.1D,
			0.25D
		);
	}

	private static void enterPhase(ServerLevel level, ActiveCombo combo, int nextPhase) {
		combo.phase = nextPhase;
		combo.phaseTick = 0;
		broadcast(level, combo);
	}

	private static void holdTargetAt(
		ServerLevel level,
		LivingEntity target,
		double x,
		double y,
		double z,
		boolean airborne
	) {
		if (target == null || !target.isAlive()) {
			return;
		}
		// Place cleanly with ZERO residual deltaMovement so target.tick() never double-steps!
		target.setPos(x, y, z);
		target.setDeltaMovement(Vec3.ZERO);
		target.setOnGround(!airborne);
		target.resetFallDistance();
		((EntityAccessor) target).mindcontroldog$setStuckSpeedMultiplier(Vec3.ZERO);
		target.syncVelocity = true;
		if (target instanceof ServerPlayer targetSp) {
			targetSp.connection.teleport(x, y, z, targetSp.getYRot(), targetSp.getXRot());
		} else {
			level.getChunkSource().sendToTrackingPlayers(target, ClientboundEntityPositionSyncPacket.of(target));
		}
	}

	/**
	 * Client drives the local player's smooth 60-FPS trajectory at START_CLIENT_TICK without server
	 * motion-packet fights; server only intervenes with a snap if extreme lag causes >6 block drift.
	 */
	private static void validateServerPlayerSync(ServerPlayer player, Vec3 desired) {
		if (player.position().distanceToSqr(desired) > EMERGENCY_RESYNC_DIST_SQ) {
			player.teleportTo(desired.x, desired.y, desired.z);
			player.setDeltaMovement(Vec3.ZERO);
		}
	}

	private static void emitSilkRing(ServerLevel level, Vec3 center, double radius, int count) {
		for (int i = 0; i < count; i++) {
			double a = (Math.PI * 2.0D * i) / count;
			level.sendParticles(
				WebShooter.THREAD,
				center.x + Math.cos(a) * radius,
				center.y,
				center.z + Math.sin(a) * radius,
				1,
				0.04D,
				0.04D,
				0.04D,
				0.01D
			);
		}
	}

	private static void restorePlayerPhysics(ServerPlayer player, ActiveCombo combo) {
		player.setNoGravity(combo.playerWasNoGravity);
		if (combo.playerWasFlying && player.getAbilities().mayfly) {
			player.getAbilities().flying = true;
			player.onUpdateAbilities();
		}
		player.resetFallDistance();
		player.applyPostImpulseGraceTime(25);
		((ServerGamePacketListenerImplAccessor) player.connection).mindcontroldog$setAboveGroundTickCount(0);
	}

	private static void finishPlayer(ServerLevel level, ServerPlayer player, ActiveCombo combo) {
		restorePlayerPhysics(player, combo);
		MJGrappleManager.applyPostComboCooldown(player, level);
		broadcastEnd(level, combo, player);
	}

	private static void cleanupTarget(ServerLevel level, Entity targetEntity, ActiveCombo combo) {
		if (targetEntity instanceof LivingEntity living) {
			living.setNoGravity(combo.targetWasNoGravity);
			if (living.isAlive()) {
				WebBoundHelper.clear(level, living, false);
			}
		}
	}

	private static void broadcast(ServerLevel level, ActiveCombo combo) {
		MJGrapplePayload.ComboSync msg = new MJGrapplePayload.ComboSync(
			combo.playerId,
			combo.targetId,
			combo.phase,
			combo.phaseTick,
			combo.origin.x,
			combo.origin.y,
			combo.origin.z,
			combo.currentTargetY,
			combo.facingYaw,
			combo.targetApex
		);
		for (ServerPlayer viewer : level.players()) {
			if (viewer.getId() == combo.playerId || viewer.position().distanceToSqr(combo.origin) <= 64.0D * 64.0D) {
				ServerPlayNetworking.send(viewer, msg);
			}
		}
	}

	private static void broadcastEnd(ServerLevel level, ActiveCombo combo, ServerPlayer owner) {
		MJGrapplePayload.ComboSync endMsg = new MJGrapplePayload.ComboSync(
			combo.playerId,
			-1,
			PHASE_NONE,
			0,
			combo.origin.x,
			combo.origin.y,
			combo.origin.z,
			combo.currentTargetY,
			combo.facingYaw,
			combo.targetApex
		);
		boolean sentToOwner = false;
		for (ServerPlayer viewer : level.players()) {
			if (viewer == owner || viewer.position().distanceToSqr(combo.origin) <= 72.0D * 72.0D) {
				ServerPlayNetworking.send(viewer, endMsg);
				if (viewer == owner) {
					sentToOwner = true;
				}
			}
		}
		if (!sentToOwner && owner != null) {
			ServerPlayNetworking.send(owner, endMsg);
		}
	}

	public static void clearPlayer(ServerPlayer player) {
		ActiveCombo combo = ACTIVE_BY_PLAYER.remove(player.getUUID());
		if (combo != null) {
			TARGET_TO_PLAYER.remove(combo.targetUuid);
			restorePlayerPhysics(player, combo);
			ServerLevel originLevel = player.level().getServer() != null
				? player.level().getServer().getLevel(combo.dimension)
				: (player.level() instanceof ServerLevel sl ? sl : null);
			if (originLevel != null) {
				cleanupTarget(originLevel, originLevel.getEntity(combo.targetUuid), combo);
			}
		}
	}

	public static void clearPlayer(UUID playerUuid) {
		ActiveCombo combo = ACTIVE_BY_PLAYER.remove(playerUuid);
		if (combo != null) {
			TARGET_TO_PLAYER.remove(combo.targetUuid);
		}
	}

	public static void clearAll() {
		ACTIVE_BY_PLAYER.clear();
		TARGET_TO_PLAYER.clear();
	}

	private static final class ActiveCombo {
		final ResourceKey<Level> dimension;
		final UUID playerUuid;
		final UUID targetUuid;
		final int playerId;
		final int targetId;
		final Vec3 origin;
		final float facingYaw;
		final float targetApex;
		final boolean targetWasNoGravity;
		final boolean playerWasNoGravity;
		final boolean playerWasFlying;
		int phase = PHASE_GRAB;
		int phaseTick = 0;
		double currentTargetY;

		ActiveCombo(
			ResourceKey<Level> dimension,
			UUID playerUuid,
			UUID targetUuid,
			int playerId,
			int targetId,
			Vec3 origin,
			float facingYaw,
			float targetApex,
			boolean targetWasNoGravity,
			boolean playerWasNoGravity,
			boolean playerWasFlying
		) {
			this.dimension = dimension;
			this.playerUuid = playerUuid;
			this.targetUuid = targetUuid;
			this.playerId = playerId;
			this.targetId = targetId;
			this.origin = origin;
			this.facingYaw = facingYaw;
			this.targetApex = targetApex;
			this.targetWasNoGravity = targetWasNoGravity;
			this.playerWasNoGravity = playerWasNoGravity;
			this.playerWasFlying = playerWasFlying;
			this.currentTargetY = origin.y;
		}
	}
}
