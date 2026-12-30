package com.mindcontroldog.bistro;

import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

/**
 * Entity "67餐厅小丑" (`mindcontroldog:clown_67`):
 * - Neutral mob sharing the exact model and skin of "67餐厅厨师" (`chef_67`).
 * - When attacked by a player, briskly approaches that player; once within 3 blocks, triggers
 *   "领域展开，67餐厅" in the exact specified sequence and discards itself!
 */
public class Clown67Entity extends PathfinderMob {
	public static final double TRIGGER_RADIUS = 3.0D;

	@Nullable
	private UUID provokedPlayerUuid;
	private int pursuitTicks;
	private int repathTicks;
	private boolean domainTriggered;

	public Clown67Entity(EntityType<? extends Clown67Entity> entityType, Level level) {
		super(entityType, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
			.add(Attributes.MAX_HEALTH, 20.0D)
			.add(Attributes.MOVEMENT_SPEED, 0.34D)
			.add(Attributes.ATTACK_DAMAGE, 4.0D)
			.add(Attributes.FOLLOW_RANGE, 40.0D);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 0.8D));
		this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 10.0F));
		this.goalSelector.addGoal(4, new RandomLookAroundGoal(this));
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && this.isAlive() && !this.domainTriggered) {
			if (source.getEntity() instanceof ServerPlayer player && !player.isSpectator()) {
				this.provokedPlayerUuid = player.getUUID();
				this.pursuitTicks = 1200;
				this.repathTicks = 0;
				if (this.distanceToSqr(player) <= TRIGGER_RADIUS * TRIGGER_RADIUS) {
					this.domainTriggered = true;
					DomainChallengeManager.triggerDomainExpansion(level, this, player);
				}
			}
		}
		return hurt;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (this.domainTriggered || this.provokedPlayerUuid == null) {
			return;
		}
		ServerPlayer target = level.getServer().getPlayerList().getPlayer(this.provokedPlayerUuid);
		if (target == null
			|| !target.isAlive()
			|| target.level() != level
			|| target.isSpectator()
			|| --this.pursuitTicks <= 0) {
			this.provokedPlayerUuid = null;
			this.getNavigation().stop();
			return;
		}

		this.getLookControl().setLookAt(target, 30.0F, 30.0F);
		if (--this.repathTicks <= 0 || this.getNavigation().isDone()) {
			this.repathTicks = 6;
			this.getNavigation().moveTo(target, 1.35D);
		}

		if (this.distanceToSqr(target) <= TRIGGER_RADIUS * TRIGGER_RADIUS) {
			this.domainTriggered = true;
			DomainChallengeManager.triggerDomainExpansion(level, this, target);
		}
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.storeNullable("ProvokedPlayer", UUIDUtil.CODEC, this.provokedPlayerUuid);
		output.putInt("PursuitTicks", this.pursuitTicks);
		output.putBoolean("DomainTriggered", this.domainTriggered);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.provokedPlayerUuid = input.read("ProvokedPlayer", UUIDUtil.CODEC).orElse(null);
		this.pursuitTicks = input.getIntOr("PursuitTicks", 0);
		this.domainTriggered = input.getBooleanOr("DomainTriggered", false);
	}
}
