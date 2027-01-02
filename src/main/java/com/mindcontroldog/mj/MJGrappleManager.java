package com.mindcontroldog.mj;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Server-side controller for MJ's Dominant Hand (`mj_hand`) left-click spider-silk tether:
 * - Block latch: anchors the player to the block with Spider-Man pendulum swing physics and block clinging
 *   (never auto-disconnects when reaching the block; stays attached until left-click is released).
 * - Entity latch: zips toward the living target and triggers the cinematic 3rd-person Spider-Man
 *   Aerial Slam Combo ({@link MJAerialComboManager}) when approaching the target.
 */
public final class MJGrappleManager {
	public static final int COOLDOWN_TICKS = 20; // exact 1-second cooldown after disconnecting silk
	public static final double MAX_RANGE = 48.0D;
	private static final int FALL_PROTECT_TICKS = 45;

	private static final Map<UUID, MJGrappleHookEntity> ACTIVE = new HashMap<>();
	private static final Map<UUID, Long> COOLDOWN_UNTIL = new HashMap<>();
	private static final Map<UUID, Long> FALL_PROTECT_UNTIL = new HashMap<>();

	private MJGrappleManager() {
	}

	public static void handleAction(ServerPlayer player, boolean startHold) {
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		if (MJAerialComboManager.isPlayerInCombo(player.getUUID())) {
			return;
		}
		if (!startHold) {
			finishGrapple(player, false);
			return;
		}
		if (player.isSpectator() || !player.isAlive() || !player.getMainHandItem().is(MJPack.HAND)) {
			ServerPlayNetworking.send(player, new MJGrapplePayload.Sync(false, 0));
			return;
		}

		long now = level.getGameTime();
		long readyAt = COOLDOWN_UNTIL.getOrDefault(player.getUUID(), 0L);
		if (now < readyAt) {
			int left = (int) Math.min(Integer.MAX_VALUE, readyAt - now);
			ServerPlayNetworking.send(player, new MJGrapplePayload.Sync(false, left));
			return;
		}

		detachHookSilently(player);

		Vec3 eye = player.getEyePosition();
		Vec3 reachEnd = eye.add(player.getLookAngle().normalize().scale(MAX_RANGE));
		BlockHitResult blockHit = level.clip(
			new ClipContext(eye, reachEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)
		);
		Vec3 bestPos = blockHit.getType() == HitResult.Type.BLOCK ? blockHit.getLocation() : null;
		double bestDistSq = bestPos != null ? eye.distanceToSqr(bestPos) : (MAX_RANGE * MAX_RANGE + 1.0D);

		LivingEntity hookedMob = null;
		double hookedClipDistSq = Double.MAX_VALUE;
		Vec3 entitySearchEnd = bestPos != null ? bestPos : reachEnd;
		for (LivingEntity candidate : level.getEntitiesOfClass(
			LivingEntity.class,
			new AABB(eye, entitySearchEnd).inflate(1.0D),
			e -> e != player && e.isAlive() && !e.isSpectator() && e.isPickable()
		)) {
			AABB box = candidate.getBoundingBox().inflate(0.55D);
			Vec3 clip = box.contains(eye) ? eye : box.clip(eye, entitySearchEnd).orElse(null);
			if (clip != null) {
				double dSq = eye.distanceToSqr(clip);
				if (dSq < bestDistSq) {
					bestDistSq = dSq;
					hookedClipDistSq = dSq;
					bestPos = candidate.getBoundingBox().getCenter();
					hookedMob = candidate;
				}
			}
		}

		if (bestPos == null) {
			ServerPlayNetworking.send(player, new MJGrapplePayload.Sync(false, 0));
			return;
		}

		// If latching onto a living entity within melee/combo proximity, launch the Spider-Man combo immediately!
		Vec3 playerChest = player.position().add(0.0D, 1.35D, 0.0D);
		if (hookedMob != null) {
			double distToMob = playerChest.distanceTo(bestPos);
			if (distToMob <= MJGrappleHookEntity.ARRIVAL_DISTANCE
				|| hookedClipDistSq <= 3.5D * 3.5D
				|| player.getBoundingBox().inflate(1.40D).intersects(hookedMob.getBoundingBox())) {
				if (MJAerialComboManager.startCombo(level, player, hookedMob)) {
					return;
				}
			}
		}

		MJGrappleHookEntity hook = MJPack.HOOK.create(level, EntitySpawnReason.MOB_SUMMONED);
		if (hook == null) {
			ServerPlayNetworking.send(player, new MJGrapplePayload.Sync(false, 0));
			return;
		}

		double initialDist = playerChest.distanceTo(bestPos);
		// Slightly tighten initial rope when shooting upward from ground so player lifts cleanly into a swing arc
		double initialRope = hookedMob == null && player.onGround() && bestPos.y > playerChest.y + 1.2D
			? Math.max(MJSwingPhysics.MIN_ROPE_LENGTH, initialDist - 0.65D)
			: Math.max(MJSwingPhysics.MIN_ROPE_LENGTH, initialDist - 0.12D);

		hook.setPos(bestPos);
		hook.configure(player, hookedMob, (float) initialRope);
		level.addFreshEntity(hook);
		ACTIVE.put(player.getUUID(), hook);
		FALL_PROTECT_UNTIL.put(player.getUUID(), now + FALL_PROTECT_TICKS);

		// Give a subtle upward swing-launch kick if taking off from ground toward an overhead block
		if (hookedMob == null && player.onGround() && bestPos.y > playerChest.y + 1.2D) {
			Vec3 cur = player.getDeltaMovement();
			Vec3 toward = bestPos.subtract(playerChest);
			Vec3 horiz = new Vec3(toward.x, 0.0D, toward.z);
			Vec3 horizDir = horiz.lengthSqr() > 1.0E-4D ? horiz.normalize().scale(0.18D) : Vec3.ZERO;
			player.setDeltaMovement(cur.x + horizDir.x, Math.max(cur.y, 0.34D), cur.z + horizDir.z);
			player.syncVelocity = true;
			player.connection.send(new ClientboundSetEntityMotionPacket(player));
		}

		// Play MJ's crisp silk-launch sound + burst particles at anchor
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.85F, 0.68F);
		level.playSound(null, bestPos.x, bestPos.y, bestPos.z, SoundEvents.SPIDER_STEP, SoundSource.PLAYERS, 0.9F, 1.3F);
		level.sendParticles(ParticleTypes.CLOUD, bestPos.x, bestPos.y, bestPos.z, 6, 0.14D, 0.14D, 0.14D, 0.02D);
		ServerPlayNetworking.send(player, new MJGrapplePayload.Sync(true, 0));
	}

	public static void detachHookSilently(ServerPlayer player) {
		MJGrappleHookEntity existing = ACTIVE.remove(player.getUUID());
		if (existing != null && !existing.isRemoved()) {
			existing.discard();
		}
	}

	public static void applyPostComboCooldown(ServerPlayer player, ServerLevel level) {
		long now = level.getGameTime();
		COOLDOWN_UNTIL.put(player.getUUID(), now + COOLDOWN_TICKS);
		FALL_PROTECT_UNTIL.put(player.getUUID(), now + FALL_PROTECT_TICKS);
		ServerPlayNetworking.send(player, new MJGrapplePayload.Sync(false, COOLDOWN_TICKS));
	}

	public static void finishGrapple(ServerPlayer player, boolean arrived) {
		MJGrappleHookEntity hook = ACTIVE.remove(player.getUUID());
		if (hook == null) {
			return;
		}
		if (!hook.isRemoved()) {
			hook.discard();
		}
		if (player.level() instanceof ServerLevel level) {
			long now = level.getGameTime();
			COOLDOWN_UNTIL.put(player.getUUID(), now + COOLDOWN_TICKS);
			FALL_PROTECT_UNTIL.put(player.getUUID(), now + FALL_PROTECT_TICKS);
			player.resetFallDistance();
			level.playSound(
				null,
				player.getX(),
				player.getY(),
				player.getZ(),
				SoundEvents.LEAD_BREAK,
				SoundSource.PLAYERS,
				0.45F,
				1.45F
			);
			ServerPlayNetworking.send(player, new MJGrapplePayload.Sync(false, COOLDOWN_TICKS));
		}
	}

	public static void tick(ServerLevel level) {
		long now = level.getGameTime();
		if (!FALL_PROTECT_UNTIL.isEmpty()) {
			Iterator<Map.Entry<UUID, Long>> it = FALL_PROTECT_UNTIL.entrySet().iterator();
			while (it.hasNext()) {
				Map.Entry<UUID, Long> entry = it.next();
				if (now >= entry.getValue()) {
					it.remove();
					continue;
				}
				ServerPlayer player = level.getServer().getPlayerList().getPlayer(entry.getKey());
				if (player != null && player.level() == level) {
					player.resetFallDistance();
				}
			}
		}
		if (!ACTIVE.isEmpty()) {
			ACTIVE.entrySet().removeIf(entry -> {
				MJGrappleHookEntity hook = entry.getValue();
				return hook == null || hook.isRemoved();
			});
		}
	}

	public static void clearPlayer(ServerPlayer player) {
		UUID uuid = player.getUUID();
		MJGrappleHookEntity hook = ACTIVE.remove(uuid);
		if (hook != null && !hook.isRemoved()) {
			hook.discard();
		}
		COOLDOWN_UNTIL.remove(uuid);
		FALL_PROTECT_UNTIL.remove(uuid);
		MJAerialComboManager.clearPlayer(player);
	}

	public static void clearPlayer(UUID uuid) {
		MJGrappleHookEntity hook = ACTIVE.remove(uuid);
		if (hook != null && !hook.isRemoved()) {
			hook.discard();
		}
		COOLDOWN_UNTIL.remove(uuid);
		FALL_PROTECT_UNTIL.remove(uuid);
		MJAerialComboManager.clearPlayer(uuid);
	}

	public static void clearAll() {
		for (MJGrappleHookEntity hook : ACTIVE.values()) {
			if (hook != null && !hook.isRemoved()) {
				hook.discard();
			}
		}
		ACTIVE.clear();
		COOLDOWN_UNTIL.clear();
		FALL_PROTECT_UNTIL.clear();
		MJAerialComboManager.clearAll();
	}
}
