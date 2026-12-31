package com.mindcontroldog.mj;

import com.mindcontroldog.mixin.EntityAccessor;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Client-side state, pre-tick physics choreographer, and 3rd-person camera controller for the
 * Spider-Man Aerial Slam Combo. Runs at START_CLIENT_TICK (before LocalPlayer.aiStep/travel)
 * with synced {@code currentTargetY} so player movement is silky-smooth with zero server packet fights.
 */
public final class MJClientCombo {
	private static final double MAX_STEP_PER_TICK = 2.25D;

	public static final class Entry {
		public final int playerId;
		public int targetId;
		public int phase;
		public int phaseTick;
		public Vec3 origin;
		public double currentTargetY;
		public float facingYaw;
		public float targetApex;
		public int staleTicks;

		Entry(MJGrapplePayload.ComboSync msg) {
			this.playerId = msg.playerId();
			update(msg);
		}

		void update(MJGrapplePayload.ComboSync msg) {
			this.targetId = msg.targetId();
			this.phase = msg.phase();
			this.phaseTick = msg.phaseTick();
			this.origin = new Vec3(msg.originX(), msg.originY(), msg.originZ());
			this.currentTargetY = msg.currentTargetY();
			this.facingYaw = msg.facingYaw();
			this.targetApex = msg.targetApex();
			this.staleTicks = 0;
		}

		public int phaseDuration() {
			return switch (this.phase) {
				case MJAerialComboManager.PHASE_GRAB -> MJAerialComboManager.GRAB_TICKS;
				case MJAerialComboManager.PHASE_KICK_LAUNCH -> MJAerialComboManager.KICK_LAUNCH_TICKS;
				case MJAerialComboManager.PHASE_VAULT_OVER -> MJAerialComboManager.VAULT_OVER_TICKS;
				case MJAerialComboManager.PHASE_WEB_YANK -> MJAerialComboManager.WEB_YANK_TICKS;
				case MJAerialComboManager.PHASE_METEOR_SLAM -> MJAerialComboManager.MAX_SLAM_TICKS;
				case MJAerialComboManager.PHASE_LAND_POSE -> MJAerialComboManager.LAND_POSE_TICKS;
				default -> 1;
			};
		}

		public float progress(float partialTick) {
			int dur = Math.max(1, phaseDuration());
			return Math.clamp((this.phaseTick + partialTick) / (float) dur, 0.0F, 1.0F);
		}
	}

	private static final Map<Integer, Entry> ACTIVE = new HashMap<>();
	@Nullable
	private static CameraType savedCameraType;
	private static boolean savedLocalPhysics;
	private static boolean savedLocalNoGravity;
	private static boolean savedLocalFlying;

	private MJClientCombo() {
	}

	public static void onComboSync(MJGrapplePayload.ComboSync msg) {
		Minecraft mc = Minecraft.getInstance();
		boolean isLocal = mc.player != null && mc.player.getId() == msg.playerId();

		if (msg.phase() == MJAerialComboManager.PHASE_NONE) {
			ACTIVE.remove(msg.playerId());
			if (isLocal) {
				restoreLocalState(mc);
				MJClientGrapple.onComboEnded();
			}
			return;
		}

		Entry existing = ACTIVE.get(msg.playerId());
		if (existing == null) {
			ACTIVE.put(msg.playerId(), new Entry(msg));
		} else {
			existing.update(msg);
		}

		if (isLocal && mc.player != null) {
			MJClientGrapple.onComboStarted();
			if (savedCameraType == null) {
				savedCameraType = mc.options.getCameraType();
			}
			if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) {
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			}
			if (!savedLocalPhysics) {
				savedLocalPhysics = true;
				savedLocalNoGravity = mc.player.isNoGravity();
				savedLocalFlying = mc.player.getAbilities().flying;
			}
			mc.player.setNoGravity(true);
			mc.player.setOnGround(false);
			mc.player.getAbilities().flying = false;
			((EntityAccessor) mc.player).mindcontroldog$setStuckSpeedMultiplier(Vec3.ZERO);
		}
	}

	@Nullable
	public static Entry get(int playerId) {
		return ACTIVE.get(playerId);
	}

	public static boolean isPlayerInCombo(int playerId) {
		return ACTIVE.containsKey(playerId);
	}

	public static boolean isEntityInCombo(int entityId) {
		if (ACTIVE.containsKey(entityId)) {
			return true;
		}
		for (Entry entry : ACTIVE.values()) {
			if (entry.targetId == entityId) {
				return true;
			}
		}
		return false;
	}

	public static boolean isLocalPlayerInCombo() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && ACTIVE.containsKey(mc.player.getId());
	}

	@Nullable
	public static Entry getLocalEntry() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null ? ACTIVE.get(mc.player.getId()) : null;
	}

	/**
	 * Runs at START_CLIENT_TICK BEFORE {@code LocalPlayer.aiStep()} and {@code Player.travel()}
	 * so the choreographed movement executes cleanly with zero gravity/friction/input conflicts.
	 */
	public static void preTick(Minecraft mc) {
		if (mc.level == null || mc.player == null) {
			clear(mc);
			return;
		}
		Entry local = ACTIVE.get(mc.player.getId());
		if (local != null) {
			driveLocalPlayerMotion(mc, mc.player, local);
		}
	}

	/**
	 * Runs at END_CLIENT_TICK to expire stale combo entries if server updates stop arriving.
	 */
	public static void postTick(Minecraft mc) {
		if (mc.level == null || mc.player == null) {
			clear(mc);
			return;
		}
		if (ACTIVE.isEmpty()) {
			return;
		}
		Iterator<Map.Entry<Integer, Entry>> it = ACTIVE.entrySet().iterator();
		while (it.hasNext()) {
			Entry entry = it.next().getValue();
			entry.staleTicks++;
			if (entry.staleTicks > 25) {
				boolean wasLocal = mc.player.getId() == entry.playerId;
				it.remove();
				if (wasLocal) {
					restoreLocalState(mc);
					MJClientGrapple.onComboEnded();
				}
			}
		}
	}

	private static void driveLocalPlayerMotion(Minecraft mc, LocalPlayer player, Entry entry) {
		if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) {
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		}

		player.setNoGravity(true);
		player.setOnGround(false);
		player.setSprinting(false);
		player.getAbilities().flying = false;
		((EntityAccessor) player).mindcontroldog$setStuckSpeedMultiplier(Vec3.ZERO);
		player.resetFallDistance();

		double targetHeight = 1.8D;
		Entity targetEntity = mc.level != null ? mc.level.getEntity(entry.targetId) : null;
		if (targetEntity instanceof LivingEntity living) {
			targetHeight = living.getBbHeight();
		}

		Vec3 desired = MJAerialComboManager.computePlayerPos(
			entry.origin,
			entry.facingYaw,
			entry.targetApex,
			entry.phase,
			entry.progress(0.0F),
			entry.currentTargetY,
			targetHeight
		);
		Vec3 diff = desired.subtract(player.position());
		double lenSq = diff.lengthSqr();
		if (lenSq > MAX_STEP_PER_TICK * MAX_STEP_PER_TICK) {
			diff = diff.scale(MAX_STEP_PER_TICK / Math.sqrt(lenSq));
		}
		// Because this executes before LocalPlayer.aiStep()/travel() with noGravity=true & zero input,
		// LocalPlayer.move() glides directly onto `desired` in one smooth interpolated frame!
		player.setDeltaMovement(diff);

		// Smoothly align body yaw toward the target for cinematic framing
		player.yBodyRot = Mth.rotLerp(0.45F, player.yBodyRot, entry.facingYaw);
	}

	private static void restoreLocalState(Minecraft mc) {
		if (savedCameraType != null && mc != null && mc.options != null) {
			mc.options.setCameraType(savedCameraType);
		}
		savedCameraType = null;
		if (savedLocalPhysics && mc != null && mc.player != null) {
			mc.player.setNoGravity(savedLocalNoGravity);
			if (savedLocalFlying && mc.player.getAbilities().mayfly) {
				mc.player.getAbilities().flying = true;
			}
			mc.player.resetFallDistance();
		}
		savedLocalPhysics = false;
		savedLocalNoGravity = false;
		savedLocalFlying = false;
	}

	public static void clear(@Nullable Minecraft mc) {
		ACTIVE.clear();
		restoreLocalState(mc != null ? mc : Minecraft.getInstance());
	}
}
