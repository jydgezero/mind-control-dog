package com.mindcontroldog.mj;

import java.util.UUID;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Anchored spider-silk grapple point spawned when a player holds left-click with MJ's Dominant Hand
 * (`mj_hand`). Continuously pulls the player toward the latched block/entity until arrival or release.
 */
public final class MJGrappleHookEntity extends Entity {
	public static final double ARRIVAL_DISTANCE = 2.15D;
	private static final int MAX_LIFETIME_TICKS = 20 * 12; // safety cap (12 seconds)

	private static final EntityDataAccessor<Integer> DATA_OWNER_ID =
		SynchedEntityData.defineId(MJGrappleHookEntity.class, EntityDataSerializers.INT);

	@Nullable
	private UUID ownerUuid;
	@Nullable
	private UUID hookedEntityUuid;
	private int ageTicks;

	public MJGrappleHookEntity(EntityType<? extends MJGrappleHookEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_OWNER_ID, -1);
	}

	public int getOwnerEntityId() {
		return this.entityData.get(DATA_OWNER_ID);
	}

	public void configure(ServerPlayer owner, @Nullable LivingEntity hookedEntity) {
		this.ownerUuid = owner.getUUID();
		this.hookedEntityUuid = hookedEntity != null ? hookedEntity.getUUID() : null;
		this.entityData.set(DATA_OWNER_ID, owner.getId());
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			return;
		}
		ServerLevel level = (ServerLevel) this.level();
		this.ageTicks++;
		if (this.ageTicks > MAX_LIFETIME_TICKS || this.ownerUuid == null) {
			this.discard();
			return;
		}

		ServerPlayer owner = level.getServer().getPlayerList().getPlayer(this.ownerUuid);
		if (owner == null || !owner.isAlive() || owner.level() != level || owner.isSpectator()
			|| !owner.getMainHandItem().is(MJPack.HAND)) {
			if (owner != null) {
				MJGrappleManager.finishGrapple(owner, false);
			} else {
				this.discard();
			}
			return;
		}

		if (this.hookedEntityUuid != null) {
			Entity target = level.getEntity(this.hookedEntityUuid);
			if (target instanceof LivingEntity living && living.isAlive()) {
				this.setPos(living.getBoundingBox().getCenter());
			} else {
				this.hookedEntityUuid = null;
			}
		}

		Vec3 anchor = this.position();
		Vec3 playerEye = owner.getEyePosition();
		Vec3 toAnchor = anchor.subtract(playerEye);
		double dist = toAnchor.length();

		// Arrived at the grapple anchor point -> stop pulling, keep player safely there, start 1s CD
		if (dist <= ARRIVAL_DISTANCE || owner.getBoundingBox().inflate(0.75D).contains(anchor)) {
			MJGrappleManager.finishGrapple(owner, true);
			return;
		}

		// Pull continuously along the silk line toward the grapple point (inspired by MJ's silk swing!)
		Vec3 dir = toAnchor.scale(1.0D / dist);
		double speed = Math.min(1.18D, Math.max(0.72D, dist * 0.30D));
		double gravityComp = dir.y > -0.35D ? 0.075D : 0.02D;
		Vec3 pullVel = new Vec3(
			dir.x * speed,
			Math.clamp(dir.y * speed + gravityComp, -0.95D, 1.15D),
			dir.z * speed
		);

		// Smooth blend with existing momentum so turning & soaring feel buttery smooth
		Vec3 blended = owner.getDeltaMovement().lerp(pullVel, 0.58D);
		owner.setDeltaMovement(blended);
		owner.syncVelocity = true;
		owner.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(owner));
		owner.resetFallDistance();

		// Subtle silk shimmer particles along the taut spider thread
		if (this.ageTicks % 2 == 0) {
			for (int i = 1; i <= 3; i++) {
				Vec3 p = playerEye.lerp(anchor, i * 0.25D);
				level.sendParticles(WebShooter.THREAD, p.x, p.y, p.z, 1, 0.02D, 0.02D, 0.02D, 0.0D);
			}
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		// Transient grapple entity; never persisted across saves
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		// Transient grapple entity; never persisted across saves
	}
}
