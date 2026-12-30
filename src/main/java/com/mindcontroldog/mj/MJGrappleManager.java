package com.mindcontroldog.mj;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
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
 * Server-side controller for MJ's Dominant Hand (`mj_hand`) left-click spider-silk grapple:
 * - Hold left-click to shoot silk up to 48 blocks and pull yourself continuously until reaching the point.
 * - Release left-click (or arrive at the anchor) to sever the silk and start a 1-second (20-tick) cooldown.
 */
public final class MJGrappleManager {
	public static final int COOLDOWN_TICKS = 20; // exact 1-second cooldown after disconnecting silk
	public static final double MAX_RANGE = 48.0D;
	private static final int FALL_PROTECT_TICKS = 35;

	private static final Map<UUID, MJGrappleHookEntity> ACTIVE = new HashMap<>();
	private static final Map<UUID, Long> COOLDOWN_UNTIL = new HashMap<>();
	private static final Map<UUID, Long> FALL_PROTECT_UNTIL = new HashMap<>();

	private MJGrappleManager() {
	}

	public static void handleAction(ServerPlayer player, boolean startHold) {
		if (!(player.level() instanceof ServerLevel level)) {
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

		// If an old hook somehow lingers, clear it cleanly first
		MJGrappleHookEntity existing = ACTIVE.remove(player.getUUID());
		if (existing != null && !existing.isRemoved()) {
			existing.discard();
		}

		Vec3 eye = player.getEyePosition();
		Vec3 reachEnd = eye.add(player.getLookAngle().normalize().scale(MAX_RANGE));
		BlockHitResult blockHit = level.clip(
			new ClipContext(eye, reachEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)
		);
		Vec3 bestPos = blockHit.getType() == HitResult.Type.BLOCK ? blockHit.getLocation() : null;
		double bestDistSq = bestPos != null ? eye.distanceToSqr(bestPos) : (MAX_RANGE * MAX_RANGE + 1.0D);

		LivingEntity hookedMob = null;
		Vec3 entitySearchEnd = bestPos != null ? bestPos : reachEnd;
		for (LivingEntity candidate : level.getEntitiesOfClass(
			LivingEntity.class,
			new AABB(eye, entitySearchEnd).inflate(0.65D),
			e -> e != player && e.isAlive() && !e.isSpectator() && e.isPickable()
		)) {
			AABB box = candidate.getBoundingBox().inflate(0.25D);
			Vec3 clip = box.contains(eye) ? eye : box.clip(eye, entitySearchEnd).orElse(null);
			if (clip != null) {
				double dSq = eye.distanceToSqr(clip);
				if (dSq < bestDistSq) {
					bestDistSq = dSq;
					bestPos = candidate.getBoundingBox().getCenter();
					hookedMob = candidate;
				}
			}
		}

		if (bestPos == null) {
			ServerPlayNetworking.send(player, new MJGrapplePayload.Sync(false, 0));
			return;
		}

		MJGrappleHookEntity hook = MJPack.HOOK.create(level, EntitySpawnReason.MOB_SUMMONED);
		if (hook == null) {
			ServerPlayNetworking.send(player, new MJGrapplePayload.Sync(false, 0));
			return;
		}

		hook.setPos(bestPos);
		hook.configure(player, hookedMob);
		level.addFreshEntity(hook);
		ACTIVE.put(player.getUUID(), hook);
		FALL_PROTECT_UNTIL.put(player.getUUID(), now + FALL_PROTECT_TICKS);

		// Play MJ's signature silk launch sound + burst particles at anchor
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.85F, 0.68F);
		level.playSound(null, bestPos.x, bestPos.y, bestPos.z, SoundEvents.SPIDER_STEP, SoundSource.PLAYERS, 0.9F, 1.3F);
		level.sendParticles(ParticleTypes.CLOUD, bestPos.x, bestPos.y, bestPos.z, 6, 0.14D, 0.14D, 0.14D, 0.02D);
		ServerPlayNetworking.send(player, new MJGrapplePayload.Sync(true, 0));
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
			if (arrived) {
				// Gentle landing damp at grapple anchor (mirrors MJ.release())
				player.setDeltaMovement(player.getDeltaMovement().multiply(0.22D, 0.30D, 0.22D));
			} else {
				// Slight release damp while preserving smooth swing carry
				player.setDeltaMovement(player.getDeltaMovement().multiply(0.68D, 0.72D, 0.68D));
			}
			player.syncVelocity = true;
			player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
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

	public static void clearPlayer(UUID uuid) {
		MJGrappleHookEntity hook = ACTIVE.remove(uuid);
		if (hook != null && !hook.isRemoved()) {
			hook.discard();
		}
		COOLDOWN_UNTIL.remove(uuid);
		FALL_PROTECT_UNTIL.remove(uuid);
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
	}
}
