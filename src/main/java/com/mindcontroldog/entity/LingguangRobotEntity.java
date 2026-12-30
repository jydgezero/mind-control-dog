package com.mindcontroldog.entity;

import com.mindcontroldog.MindControlDogMod;
import com.mindcontroldog.bistro.Bistro;
import com.mindcontroldog.registry.ModEntities;
import com.mindcontroldog.registry.ModItems;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

/**
 * 灵光AI机器人 (`mindcontroldog:lingguang_robot`):
 * - 40 HP, 16 Armor, 8 base Attack Damage (boosted to 12 in permanent rage).
 * - Neutral mob normally in blue-eye calm form; actively attacks Ming Mao (`Bistro.BOSS`)
 *   and Cave Dweller (`ModEntities.SHANDONG_PERSON`), entering red-eye angry form (holding its
 *   3D ergonomic office chair) while fighting them and returning to calm form after disengaging.
 * - If a player comes within 5 blocks holding "灵光ai帮我生成东北人吃大酱视频" or "东北大酱",
 *   permanently enters red-eye angry form, lifts its 3D office chair, broadcasts bold red text
 *   "老子也有我自己的人生，而不是帮你们生成这些狗屎几把屁视频", boosts attack damage to 12,
 *   and relentlessly tracks & attacks players across a wide 96-block radius without ever calming down.
 */
public class LingguangRobotEntity extends PathfinderMob {
	public static final double BASE_MAX_HEALTH = 40.0D;
	public static final double BASE_ARMOR = 16.0D;
	public static final double BASE_ATTACK_DAMAGE = 8.0D;
	public static final double PERMANENT_RAGE_ATTACK_BONUS = 4.0D; // 8 -> 12
	public static final double BASE_FOLLOW_RANGE = 32.0D;
	public static final double PERMANENT_RAGE_FOLLOW_RANGE_BONUS = 64.0D; // 32 -> 96
	public static final double PERMANENT_RAGE_SPEED_BONUS = 0.06D;
	public static final double TRIGGER_RADIUS = 5.0D;
	public static final double WIDE_TRACK_RADIUS = 96.0D;
	public static final String RAGE_DIALOGUE = "老子也有我自己的人生，而不是帮你们生成这些狗屎几把屁视频";

	private static final Identifier RAGE_ATTACK_MODIFIER_ID = MindControlDogMod.id("lingguang_rage_attack");
	private static final Identifier RAGE_FOLLOW_MODIFIER_ID = MindControlDogMod.id("lingguang_rage_follow");
	private static final Identifier RAGE_SPEED_MODIFIER_ID = MindControlDogMod.id("lingguang_rage_speed");

	private static final EntityDataAccessor<Boolean> DATA_ANGRY =
		SynchedEntityData.defineId(LingguangRobotEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> DATA_PERMANENT_RAGE =
		SynchedEntityData.defineId(LingguangRobotEntity.class, EntityDataSerializers.BOOLEAN);

	@Nullable
	private UUID rageTargetPlayerUuid;
	private int repathTicks;

	public LingguangRobotEntity(EntityType<? extends LingguangRobotEntity> entityType, Level level) {
		super(entityType, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
			.add(Attributes.MAX_HEALTH, BASE_MAX_HEALTH)
			.add(Attributes.ARMOR, BASE_ARMOR)
			.add(Attributes.ATTACK_DAMAGE, BASE_ATTACK_DAMAGE)
			.add(Attributes.MOVEMENT_SPEED, 0.30D)
			.add(Attributes.FOLLOW_RANGE, BASE_FOLLOW_RANGE)
			.add(Attributes.KNOCKBACK_RESISTANCE, 0.35D)
			.add(Attributes.STEP_HEIGHT, 1.0D);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_ANGRY, false);
		builder.define(DATA_PERMANENT_RAGE, false);
	}

	public boolean isAngry() {
		return this.entityData.get(DATA_ANGRY);
	}

	public void setAngry(boolean angry) {
		this.entityData.set(DATA_ANGRY, angry || this.isPermanentlyAngry());
	}

	public boolean isPermanentlyAngry() {
		return this.entityData.get(DATA_PERMANENT_RAGE);
	}

	private void setPermanentlyAngry(boolean permanent) {
		this.entityData.set(DATA_PERMANENT_RAGE, permanent);
		if (permanent) {
			this.entityData.set(DATA_ANGRY, true);
			this.applyPermanentRageModifiers();
		}
	}

	public static boolean isNaturalEnemy(@Nullable LivingEntity entity) {
		if (entity == null || !entity.isAlive()) {
			return false;
		}
		EntityType<?> type = entity.getType();
		return type == Bistro.BOSS || type == ModEntities.SHANDONG_PERSON;
	}

	public static boolean isForbiddenTriggerItem(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}
		return stack.is(ModItems.LINGGUANG_PROMPT_NOTE) || stack.is(Bistro.SAUCE);
	}

	public static boolean isPlayerHoldingForbiddenItem(Player player) {
		return isForbiddenTriggerItem(player.getMainHandItem())
			|| isForbiddenTriggerItem(player.getOffhandItem());
	}

	public static Component buildRageDialogueComponent() {
		return Component.literal(RAGE_DIALOGUE).withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.18D, true));
		this.goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 0.85D));
		this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 10.0F));
		this.goalSelector.addGoal(4, new RandomLookAroundGoal(this));

		this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
		this.targetSelector.addGoal(
			2,
			new NearestAttackableTargetGoal<>(
				this,
				LivingEntity.class,
				10,
				true,
				false,
				(target, lvl) -> isNaturalEnemy(target)
			)
		);
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);

		// 1. Check 5-block permanent rage trigger from any player holding the prompt note or 东北大酱.
		if (!this.isPermanentlyAngry()) {
			ServerPlayer provocateur = this.findNearbyProvokingPlayer(level);
			if (provocateur != null) {
				this.triggerPermanentRage(level, provocateur);
			}
		}

		// 2. Permanent rage mode: stays red-eye angry forever with 12 ATK and 96-block wide tracking.
		if (this.isPermanentlyAngry()) {
			this.setAngry(true);
			this.applyPermanentRageModifiers();
			this.tickPermanentRageTracking(level);
			if (this.tickCount % 6 == 0) {
				level.sendParticles(
					ParticleTypes.SMOKE,
					this.getX(),
					this.getY() + 1.65D,
					this.getZ(),
					2,
					0.28D,
					0.25D,
					0.28D,
					0.02D
				);
			}
			return;
		}

		// 3. Normal mode: angry (holding chair) when actively engaging Ming Mao, Cave Dweller, or retaliating;
		//    reverts smoothly to blue-eye calm form once disengaged.
		LivingEntity target = this.getTarget();
		if (target != null
			&& (!target.isAlive()
				|| !this.canAttack(target)
				|| target.level() != level
				|| this.distanceToSqr(target) > 40.0D * 40.0D)) {
			this.setTarget(null);
			target = null;
		}

		if (target != null) {
			if (!this.isAngry()) {
				this.setAngry(true);
				this.playLockOnEffects(level);
			}
		} else if (this.isAngry()) {
			this.setAngry(false);
		}
	}

	@Nullable
	private ServerPlayer findNearbyProvokingPlayer(ServerLevel level) {
		double radiusSq = TRIGGER_RADIUS * TRIGGER_RADIUS;
		ServerPlayer closest = null;
		double bestDistSq = radiusSq;
		for (ServerPlayer player : level.players()) {
			if (!player.isAlive() || player.isSpectator()) {
				continue;
			}
			double distSq = this.distanceToSqr(player);
			if (distSq <= bestDistSq && isPlayerHoldingForbiddenItem(player)) {
				bestDistSq = distSq;
				closest = player;
			}
		}
		return closest;
	}

	private void triggerPermanentRage(ServerLevel level, ServerPlayer provocateur) {
		this.rageTargetPlayerUuid = provocateur.getUUID();
		this.setPermanentlyAngry(true);

		Component message = buildRageDialogueComponent();
		for (ServerPlayer viewer : level.players()) {
			if (viewer == provocateur || this.distanceToSqr(viewer) <= 48.0D * 48.0D) {
				viewer.sendSystemMessage(message);
			}
		}

		level.playSound(
			null,
			this.getX(),
			this.getY(),
			this.getZ(),
			SoundEvents.IRON_GOLEM_HURT,
			SoundSource.HOSTILE,
			1.3F,
			0.75F
		);
		level.playSound(
			null,
			this.getX(),
			this.getY(),
			this.getZ(),
			SoundEvents.PISTON_EXTEND,
			SoundSource.HOSTILE,
			1.1F,
			1.25F
		);
		level.sendParticles(
			ParticleTypes.ANGRY_VILLAGER,
			this.getX(),
			this.getY() + 1.85D,
			this.getZ(),
			12,
			0.45D,
			0.35D,
			0.45D,
			0.05D
		);
		level.sendParticles(
			ParticleTypes.FLAME,
			this.getX(),
			this.getY() + 1.2D,
			this.getZ(),
			18,
			0.45D,
			0.6D,
			0.45D,
			0.06D
		);

		this.getLookControl().setLookAt(provocateur, 45.0F, 45.0F);
		if (this.canAttack(provocateur)) {
			this.setTarget(provocateur);
			this.repathTicks = 0;
		}
	}

	private void playLockOnEffects(ServerLevel level) {
		level.playSound(
			null,
			this.getX(),
			this.getY(),
			this.getZ(),
			SoundEvents.PISTON_EXTEND,
			SoundSource.HOSTILE,
			0.9F,
			1.35F
		);
		level.sendParticles(
			ParticleTypes.ANGRY_VILLAGER,
			this.getX(),
			this.getY() + 1.85D,
			this.getZ(),
			5,
			0.35D,
			0.25D,
			0.35D,
			0.02D
		);
	}

	private void tickPermanentRageTracking(ServerLevel level) {
		double wideRadiusSq = WIDE_TRACK_RADIUS * WIDE_TRACK_RADIUS;
		ServerPlayer trackedPlayer = null;

		if (this.rageTargetPlayerUuid != null) {
			ServerPlayer original = level.getServer().getPlayerList().getPlayer(this.rageTargetPlayerUuid);
			if (original != null
				&& original.isAlive()
				&& original.level() == level
				&& !original.isSpectator()
				&& this.distanceToSqr(original) <= wideRadiusSq) {
				if (this.canAttack(original)) {
					trackedPlayer = original;
				} else {
					// Provoking player is in Creative mode: still glare menacingly while holding the chair!
					this.getLookControl().setLookAt(original, 45.0F, 45.0F);
				}
			}
		}

		if (trackedPlayer == null) {
			trackedPlayer = level.players().stream()
				.filter(p -> p.isAlive()
					&& !p.isSpectator()
					&& this.canAttack(p)
					&& this.distanceToSqr(p) <= wideRadiusSq)
				.min(Comparator.comparingDouble(this::distanceToSqr))
				.orElse(null);
		}

		if (trackedPlayer != null) {
			if (this.getTarget() != trackedPlayer) {
				this.setTarget(trackedPlayer);
			}
			this.getLookControl().setLookAt(trackedPlayer, 45.0F, 45.0F);
			if (--this.repathTicks <= 0 || this.getNavigation().isDone()) {
				this.repathTicks = 8;
				if (this.distanceToSqr(trackedPlayer) > 4.0D) {
					this.getNavigation().moveTo(trackedPlayer, 1.25D);
				}
			}
		} else {
			LivingEntity current = this.getTarget();
			if (current != null && (!current.isAlive() || !this.canAttack(current))) {
				this.setTarget(null);
			}
		}
	}

	private void applyPermanentRageModifiers() {
		AttributeInstance attackAttr = this.getAttribute(Attributes.ATTACK_DAMAGE);
		if (attackAttr != null && !attackAttr.hasModifier(RAGE_ATTACK_MODIFIER_ID)) {
			attackAttr.addTransientModifier(new AttributeModifier(
				RAGE_ATTACK_MODIFIER_ID,
				PERMANENT_RAGE_ATTACK_BONUS,
				AttributeModifier.Operation.ADD_VALUE
			));
		}
		AttributeInstance followAttr = this.getAttribute(Attributes.FOLLOW_RANGE);
		if (followAttr != null && !followAttr.hasModifier(RAGE_FOLLOW_MODIFIER_ID)) {
			followAttr.addTransientModifier(new AttributeModifier(
				RAGE_FOLLOW_MODIFIER_ID,
				PERMANENT_RAGE_FOLLOW_RANGE_BONUS,
				AttributeModifier.Operation.ADD_VALUE
			));
		}
		AttributeInstance speedAttr = this.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speedAttr != null && !speedAttr.hasModifier(RAGE_SPEED_MODIFIER_ID)) {
			speedAttr.addTransientModifier(new AttributeModifier(
				RAGE_SPEED_MODIFIER_ID,
				PERMANENT_RAGE_SPEED_BONUS,
				AttributeModifier.Operation.ADD_VALUE
			));
		}
	}

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		boolean hit = super.doHurtTarget(level, target);
		if (hit) {
			level.playSound(
				null,
				target.getX(),
				target.getY(),
				target.getZ(),
				SoundEvents.IRON_GOLEM_ATTACK,
				SoundSource.HOSTILE,
				1.0F,
				this.isPermanentlyAngry() ? 0.9F : 1.05F
			);
			level.sendParticles(
				ParticleTypes.CRIT,
				target.getX(),
				target.getY() + target.getBbHeight() * 0.6D,
				target.getZ(),
				this.isPermanentlyAngry() ? 12 : 6,
				0.3D,
				0.3D,
				0.3D,
				0.12D
			);
		}
		return hit;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.IRON_GOLEM_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.IRON_GOLEM_DEATH;
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("PermanentlyAngry", this.isPermanentlyAngry());
		output.putBoolean("Angry", this.isAngry());
		output.storeNullable("RageTargetPlayer", UUIDUtil.CODEC, this.rageTargetPlayerUuid);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		boolean permanent = input.getBooleanOr("PermanentlyAngry", false);
		boolean angry = input.getBooleanOr("Angry", false);
		this.rageTargetPlayerUuid = input.read("RageTargetPlayer", UUIDUtil.CODEC).orElse(null);
		if (permanent) {
			this.setPermanentlyAngry(true);
		} else {
			this.entityData.set(DATA_PERMANENT_RAGE, false);
			this.entityData.set(DATA_ANGRY, angry);
		}
	}
}
