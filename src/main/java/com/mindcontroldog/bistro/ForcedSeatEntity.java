package com.mindcontroldog.bistro;

import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Invisible ground seat used by Ming Mao's Skill 2 ("欣赏女装照") to force a captured player
 * into a sitting pose directly on the ground, unable to move or dismount for 7 seconds (140 ticks).
 */
public class ForcedSeatEntity extends Entity {
	@Nullable
	private UUID lockedPlayerUuid;
	@Nullable
	private UUID casterUuid;
	private int remainingTicks;

	public ForcedSeatEntity(EntityType<? extends ForcedSeatEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setInvisible(true);
		this.setNoGravity(true);
		this.setSilent(true);
	}

	public void configure(ServerPlayer victim, Actor caster, int durationTicks) {
		this.lockedPlayerUuid = victim.getUUID();
		this.casterUuid = caster.getUUID();
		this.remainingTicks = durationTicks;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float partialTick) {
		// Places the sitting player flush on the ground surface.
		return new Vec3(0.0D, 0.05D, 0.0D);
	}

	@Override
	public boolean dismountsUnderwater() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			return;
		}
		ServerLevel level = (ServerLevel) this.level();
		ServerPlayer victim = this.lockedPlayerUuid != null
			? level.getServer().getPlayerList().getPlayer(this.lockedPlayerUuid)
			: null;
		Entity caster = this.casterUuid != null ? level.getEntity(this.casterUuid) : null;

		if (--this.remainingTicks <= 0
			|| victim == null
			|| !victim.isAlive()
			|| victim.level() != level
			|| caster == null
			|| !caster.isAlive()) {
			if (victim != null && victim.isAlive()) {
				if (victim.getVehicle() == this) {
					victim.stopRiding();
				}
				ServerPlayNetworking.send(victim, new MingMaoPhotoPayload(0));
			}
			this.ejectPassengers();
			this.discard();
			return;
		}

		// Force the player to stay seated on the ground even if they press Sneak (Shift) to dismount!
		if (victim.getVehicle() != this) {
			victim.startRiding(this, true, false);
		}
		victim.setDeltaMovement(Vec3.ZERO);
		victim.fallDistance = 0.0D;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		this.lockedPlayerUuid = input.read("LockedPlayer", UUIDUtil.CODEC).orElse(null);
		this.casterUuid = input.read("Caster", UUIDUtil.CODEC).orElse(null);
		this.remainingTicks = input.getIntOr("RemainingTicks", 0);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		output.storeNullable("LockedPlayer", UUIDUtil.CODEC, this.lockedPlayerUuid);
		output.storeNullable("Caster", UUIDUtil.CODEC, this.casterUuid);
		output.putInt("RemainingTicks", this.remainingTicks);
	}
}
