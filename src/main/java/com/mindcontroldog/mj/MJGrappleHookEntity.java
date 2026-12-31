package com.mindcontroldog.mj;

import com.mindcontroldog.mixin.ServerGamePacketListenerImplAccessor;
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
 * Anchored spider-silk tether entity spawned when a player holds left-click with MJ's Dominant Hand (`mj_hand`):
 * - Block anchor: fixes the player to the latched block with movie-style Spider-Man pendulum physics,
 *   Space reel-in, Shift rappel, and clinging. NEVER auto-disconnects when the player reaches the block!
 * - Living entity anchor: zips toward the target and automatically launches the 3rd-person Spider-Man
 *   Aerial Slam Combo ({@link MJAerialComboManager}) upon approaching within {@link #ARRIVAL_DISTANCE}.
 */
public final class MJGrappleHookEntity extends Entity {
	/** Proximity threshold (blocks) for triggering the Spider-Man aerial combo on a hooked living entity. */
	public static final double ARRIVAL_DISTANCE = 3.0D;

	private static final EntityDataAccessor<Integer> DATA_OWNER_ID =
		SynchedEntityData.defineId(MJGrappleHookEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_HOOKED_ENTITY_ID =
		SynchedEntityData.defineId(MJGrappleHookEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> DATA_ROPE_LENGTH =
		SynchedEntityData.defineId(MJGrappleHookEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Boolean> DATA_IS_BLOCK_ANCHOR =
		SynchedEntityData.defineId(MJGrappleHookEntity.class, EntityDataSerializers.BOOLEAN);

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
		builder.define(DATA_HOOKED_ENTITY_ID, -1);
		builder.define(DATA_ROPE_LENGTH, 6.0F);
		builder.define(DATA_IS_BLOCK_ANCHOR, true);
	}

	public int getOwnerEntityId() {
		return this.entityData.get(DATA_OWNER_ID);
	}

	public int getHookedEntityId() {
		return this.entityData.get(DATA_HOOKED_ENTITY_ID);
	}

	public float getRopeLength() {
		return this.entityData.get(DATA_ROPE_LENGTH);
	}

	public boolean isBlockAnchor() {
		return this.entityData.get(DATA_IS_BLOCK_ANCHOR);
	}

	public void configure(ServerPlayer owner, @Nullable LivingEntity hookedEntity, float initialRopeLength) {
		this.ownerUuid = owner.getUUID();
		this.hookedEntityUuid = hookedEntity != null ? hookedEntity.getUUID() : null;
		this.entityData.set(DATA_OWNER_ID, owner.getId());
		this.entityData.set(DATA_HOOKED_ENTITY_ID, hookedEntity != null ? hookedEntity.getId() : -1);
		this.entityData.set(DATA_ROPE_LENGTH, Math.max((float) MJSwingPhysics.MIN_ROPE_LENGTH, initialRopeLength));
		this.entityData.set(DATA_IS_BLOCK_ANCHOR, hookedEntity == null);
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			return;
		}
		ServerLevel level = (ServerLevel) this.level();
		this.ageTicks++;
		if (this.ownerUuid == null) {
			this.discard();
			return;
		}

		ServerPlayer owner = level.getServer().getPlayerList().getPlayer(this.ownerUuid);
		if (owner == null || !owner.isAlive() || owner.level() != level || owner.isSpectator()
			|| !owner.getMainHandItem().is(MJPack.HAND) || MJAerialComboManager.isPlayerInCombo(this.ownerUuid)) {
			if (owner != null && !MJAerialComboManager.isPlayerInCombo(this.ownerUuid)) {
				MJGrappleManager.finishGrapple(owner, false);
			} else {
				this.discard();
			}
			return;
		}

		// Protect swinging/clinging/zipping players from fall damage, false floating kicks, and moved-wrongly checks
		owner.resetFallDistance();
		owner.applyPostImpulseGraceTime(10);
		((ServerGamePacketListenerImplAccessor) owner.connection).mindcontroldog$setAboveGroundTickCount(0);

		LivingEntity livingTarget = null;
		if (this.hookedEntityUuid != null) {
			Entity target = level.getEntity(this.hookedEntityUuid);
			if (target instanceof LivingEntity living && living.isAlive() && !living.isSpectator()) {
				livingTarget = living;
				this.setPos(living.getBoundingBox().getCenter());
			} else {
				MJGrappleManager.finishGrapple(owner, false);
				return;
			}
		}

		Vec3 anchor = this.position();
		Vec3 playerChest = owner.position().add(0.0D, 1.35D, 0.0D);
		double dist = anchor.distanceTo(playerChest);

		// Entity anchor: approaching the living target launches the Spider-Man Aerial Slam Combo!
		if (livingTarget != null) {
			boolean closeEnough = dist <= ARRIVAL_DISTANCE
				|| owner.getBoundingBox().inflate(1.40D).intersects(livingTarget.getBoundingBox());
			if (closeEnough) {
				MJAerialComboManager.startCombo(level, owner, livingTarget);
				return;
			}
		}

		// Block anchor: NEVER auto-disconnect upon reaching the block!
		// Client predicts buttery-smooth Spider-Man pendulum/reel/cling physics; emit subtle silk shimmer particles.
		if (this.ageTicks % 3 == 0) {
			for (int i = 1; i <= 3; i++) {
				Vec3 p = playerChest.lerp(anchor, i * 0.25D);
				level.sendParticles(WebShooter.THREAD, p.x, p.y, p.z, 1, 0.015D, 0.015D, 0.015D, 0.0D);
			}
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		// Transient tether entity; never persisted across saves
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		// Transient tether entity; never persisted across saves
	}
}
