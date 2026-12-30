package com.mindcontroldog.bistro;

import com.mindcontroldog.entity.ShandongPersonEntity;
import com.mindcontroldog.entity.TanZhanEntity;
import com.mindcontroldog.entity.ZhangChenyuEntity;
import com.mindcontroldog.registry.ModItems;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

public class Actor extends PathfinderMob {
	public static final int PEARL_COOLDOWN_TICKS = 15 * 20;      // 15s Skill 1 cooldown ("流小珍珠")
	public static final int PHOTO_COOLDOWN_TICKS = 120 * 20;     // 120s Skill 2 cooldown ("欣赏女装照")
	public static final int PHOTO_HOLD_DURATION_TICKS = 3 * 20;  // 3s forced sit, debuffs & photo display
	public static final double PHOTO_GRAB_RADIUS = 3.0D;
	public static final String PEARL_SKILL_DIALOGUE = "想分裂东北是不可能的，坚持一个中国原则，谢谢";
	public static final String PHOTO_SKILL_DIALOGUE = "但肖像权可是有完整的法律条款不回击是为可能的据理力争做准备";

	private static final EntityDataAccessor<Boolean> SEATED =
		SynchedEntityData.defineId(Actor.class, EntityDataSerializers.BOOLEAN);
	private static final Set<EntityType<?>> FOOD = Set.of(
		EntityTypes.COW,
		EntityTypes.MOOSHROOM,
		EntityTypes.PIG,
		EntityTypes.SHEEP,
		EntityTypes.CHICKEN,
		EntityTypes.RABBIT,
		EntityTypes.COD,
		EntityTypes.SALMON,
		EntityTypes.TROPICAL_FISH,
		EntityTypes.PUFFERFISH,
		EntityTypes.POLAR_BEAR,
		EntityTypes.DOLPHIN,
		EntityTypes.HOGLIN
	);

	private UUID owner;
	private UUID quarry;
	private int anger;
	private int shield;
	private int callDelay;
	private boolean called;
	private ServerBossEvent bar;
	private Player patron;
	private int lastPatronAttackTick = -1;
	private int pearlCooldown;
	private int photoCooldown;
	private int photoHoldTicks;
	private UUID photoVictim;

	public Actor(EntityType<? extends Actor> type, Level level) {
		super(type, level);
		if (type == Bistro.BOSS) {
			this.bar = new ServerBossEvent(
				UUID.randomUUID(),
				this.getDisplayName(),
				BossEvent.BossBarColor.BLUE,
				BossEvent.BossBarOverlay.NOTCHED_10
			);
		}
		if (type == Bistro.DOG) {
			this.entityData.set(SEATED, true);
		}
		if (type == Bistro.CHEF || type == Bistro.DOG) {
			this.setPersistenceRequired();
		}
		this.gear();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(SEATED, false);
	}

	public boolean seated() {
		return this.entityData.get(SEATED);
	}

	private void gear() {
		if (this.getType() == Bistro.YANG) {
			this.equip(EquipmentSlot.OFFHAND, Items.SHIELD);
			if (this.getTarget() != null) {
				this.equip(EquipmentSlot.MAINHAND, Items.IRON_AXE);
			} else if (this.getMainHandItem().getItem() == Items.IRON_AXE) {
				this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
			}
		}
		if (this.getType() == Bistro.GUARD) {
			this.equip(EquipmentSlot.MAINHAND, Bistro.BATON);
		}
		if (this.getType() == Bistro.BOSS) {
			this.equip(EquipmentSlot.MAINHAND, Bistro.NORTHEAST_STAFF);
		}
	}

	private void equip(EquipmentSlot slot, Item item) {
		if (this.getItemBySlot(slot).getItem() == item) {
			return;
		}
		ItemStack stack = new ItemStack(item);
		stack.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		this.setItemSlot(slot, stack);
		this.setDropChance(slot, 0.0F);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		if (this.getType() == Bistro.YANG || this.getType() == Bistro.BOSS) {
			this.goalSelector.addGoal(1, new AvoidEntityGoal<>(this, TanZhanEntity.class, 16.0F, 1.45D, 1.65D));
		}
		if (this.getType() == Bistro.BOSS) {
			this.goalSelector.addGoal(1, new AvoidEntityGoal<>(this, ZhangChenyuEntity.class, 16.0F, 1.45D, 1.65D));
		}
		this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1D, true, this.getType() == Bistro.BOSS ? 13 : 20) {
			@Override
			public boolean canUse() {
				return Actor.this.photoHoldTicks <= 0 && super.canUse();
			}

			@Override
			public boolean canContinueToUse() {
				return Actor.this.photoHoldTicks <= 0 && super.canContinueToUse();
			}
		});
		this.goalSelector.addGoal(3, new Goal() {
			{
				this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
			}

			@Override
			public boolean canUse() {
				return Actor.this.patron != null
					&& Actor.this.patron.isAlive()
					&& Actor.this.getTarget() == null
					&& Actor.this.distanceToSqr(Actor.this.patron) > 10.0D;
			}

			@Override
			public void tick() {
				if (!this.canUse()) {
					return;
				}
				if (Actor.this.tickCount % 10 == 0 || Actor.this.getNavigation().isDone()) {
					Actor.this.getNavigation().moveTo(Actor.this.patron, 1.24D);
				}
				Actor.this.getLookControl().setLookAt(Actor.this.patron);
			}

			@Override
			public void stop() {
				Actor.this.getNavigation().stop();
			}
		});
		if (this.getType() != Bistro.DOG && this.getType() != Bistro.CHEF) {
			this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.76D) {
				@Override
				public boolean canUse() {
					return Actor.this.photoHoldTicks <= 0 && super.canUse();
				}

				@Override
				public boolean canContinueToUse() {
					return Actor.this.photoHoldTicks <= 0 && super.canContinueToUse();
				}
			});
		}
		this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0F));
		this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
	}

	@Override
	public boolean isPushable() {
		return !this.seated() && this.photoHoldTicks <= 0 && super.isPushable();
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return false;
	}

	@Override
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player);
		if (this.bar != null) {
			this.bar.addPlayer(player);
		}
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		if (this.bar != null) {
			this.bar.removePlayer(player);
		}
	}

	static int count(Player player, Item item) {
		int total = 0;
		Inventory inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack stack = inv.getItem(i);
			if (stack.getItem() == item) {
				total += stack.getCount();
			}
		}
		return total;
	}

	@Override
	public boolean canAttack(LivingEntity target) {
		if (target == null
			|| target == this
			|| !target.isAlive()
			|| target.isSpectator()
			|| (target instanceof Player p && p.isCreative())
			|| this.isAlliedTo(target)
			|| !super.canAttack(target)) {
			return false;
		}
		if (target.getUUID().equals(this.owner)
			|| (target instanceof Actor other && this.owner != null && this.owner.equals(other.owner))) {
			return false;
		}
		if (target.getUUID().equals(this.quarry)) {
			return true;
		}
		if (this.getType() == Bistro.YANG && target instanceof Player p) {
			return p.getOffhandItem().getItem() != Bistro.OIL && count(p, Bistro.OIL) == 0;
		}
		return true;
	}

	private boolean prey(LivingEntity target) {
		if (target instanceof com.mindcontroldog.entity.YiShuEntity) {
			return true;
		}
		if (this.getType() == Bistro.BOSS) {
			return target instanceof Player || target instanceof ShandongPersonEntity;
		}
		if (this.getType() == Bistro.CHEF) {
			return FOOD.contains(target.getType()) && !target.isBaby();
		}
		if (this.getType() == Bistro.GUARD) {
			if (this.owner == null) {
				return target instanceof Player;
			}
			return target instanceof Enemy
				|| (target instanceof Actor other && other.getType() == Bistro.GUARD && other.owner == null);
		}
		if (this.getType() == Bistro.YANG) {
			return target instanceof Player
				|| target instanceof Enemy
				|| (target instanceof Actor other
					&& ((other.getType() == Bistro.GUARD && other.owner == null)
						|| other.getType() == Bistro.BOSS));
		}
		return false;
	}

	private boolean threat(LivingEntity target) {
		if (this.patron == null
			|| target == this.patron
			|| (target instanceof Actor other
				&& (other.patron == this.patron || this.patron.getUUID().equals(other.owner)))) {
			return false;
		}
		if (this.getType() == Bistro.GUARD
			&& this.owner != null
			&& target == this.patron.getLastHurtMob()
			&& this.patron.tickCount - this.patron.getLastHurtMobTimestamp() < 200) {
			return true;
		}
		return (target == this.patron.getLastHurtByMob()
				&& this.patron.tickCount - this.patron.getLastHurtByMobTimestamp() < 160)
			|| (target instanceof Mob mob && mob.getTarget() == this.patron);
	}

	void hunt(LivingEntity target) {
		if (target == null || target.getUUID().equals(this.owner)) {
			return;
		}
		this.quarry = target.getUUID();
		this.anger = 1200;
		if (this.getType() == Bistro.DOG) {
			this.entityData.set(SEATED, false);
		}
		this.setTarget(target);
		this.getNavigation().stop();
		this.gear();
	}

	private void seek(ServerLevel level) {
		if (this.getType() == Bistro.YANG) {
			this.patron = level.players().stream()
				.filter(p -> !p.isSpectator()
					&& p.isAlive()
					&& p.getOffhandItem().getItem() == Bistro.OIL
					&& this.distanceToSqr(p) < 1600.0D
					&& !p.getUUID().equals(this.quarry))
				.min(Comparator.comparingDouble(this::distanceToSqr))
				.orElse(null);
		} else if (this.owner != null) {
			this.patron = level.getEntity(this.owner) instanceof Player p ? p : null;
		}

		if (this.quarry != null
			&& level.getEntity(this.quarry) instanceof LivingEntity target
			&& this.canAttack(target)
			&& this.distanceToSqr(target) < 9216.0D) {
			this.setTarget(target);
			return;
		}

		if (this.getType() == Bistro.DOG) {
			this.setTarget(null);
			if (this.quarry == null) {
				this.entityData.set(SEATED, true);
			}
			return;
		}

		LivingEntity best = null;
		double bestScore = Double.MAX_VALUE;
		for (LivingEntity candidate : level.getEntitiesOfClass(
			LivingEntity.class,
			this.getBoundingBox().inflate(28.0D, 12.0D, 28.0D)
		)) {
			if (!this.canAttack(candidate)) {
				continue;
			}
			boolean isThreat = this.threat(candidate);
			if (!isThreat && !this.prey(candidate)) {
				continue;
			}
			double dist = this.distanceToSqr(candidate);
			if (dist > 784.0D) {
				continue;
			}
			if (!isThreat && candidate != this.getTarget() && !this.hasLineOfSight(candidate)) {
				continue;
			}
			if (isThreat) {
				dist -= 1000.0D;
			}
			if (dist < bestScore) {
				best = candidate;
				bestScore = dist;
			}
		}
		this.setTarget(best);
	}

	private void raise(Entity source) {
		if (source != null) {
			this.lookAt(source, 180.0F, 90.0F);
		}
		if (!this.isUsingItem()) {
			this.startUsingItem(InteractionHand.OFF_HAND);
		}
		this.shield = 16;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (this.anger > 0 && --this.anger == 0) {
			this.quarry = null;
			if (this.getType() == Bistro.DOG || this.getType() == Bistro.CHEF) {
				this.setTarget(null);
			}
		}
		if (this.callDelay > 0) {
			this.callDelay--;
		}
		if (this.bar != null) {
			this.bar.setProgress(Math.clamp(this.getHealth() / this.getMaxHealth(), 0.0F, 1.0F));
			if (!this.called && this.getHealth() <= 50.0F) {
				this.alarm(level);
			}
		}
		if (this.getType() == Bistro.YANG) {
			if (this.shield > 0 && --this.shield == 0) {
				this.stopUsingItem();
			}
			for (Projectile proj : level.getEntitiesOfClass(Projectile.class, this.getBoundingBox().inflate(8.0D))) {
				if (proj.getOwner() != this
					&& proj.getDeltaMovement().dot(this.position().subtract(proj.position())) > 0.12D) {
					this.raise(proj);
					break;
				}
			}
		}
		if (this.getType() == Bistro.GUARD && this.owner != null) {
			if (this.patron == null || !this.patron.isAlive()) {
				this.patron = level.getEntity(this.owner) instanceof Player p ? p : null;
			}
			if (this.patron != null && this.patron.isAlive()) {
				LivingEntity victim = this.patron.getLastHurtMob();
				int attackTick = this.patron.getLastHurtMobTimestamp();
				if (victim != null
					&& attackTick > 0
					&& attackTick != this.lastPatronAttackTick
					&& this.patron.tickCount - attackTick <= 200
					&& victim != this.patron
					&& !(victim instanceof Actor other
						&& (other.patron == this.patron || this.patron.getUUID().equals(other.owner)))
					&& this.canAttack(victim)
					&& this.distanceToSqr(victim) < 2304.0D) {
					this.lastPatronAttackTick = attackTick;
					this.hunt(victim);
				}
			}
		}
		if (this.getTarget() != null && !this.canAttack(this.getTarget())) {
			this.setTarget(null);
		}
		if (this.tickCount % 5 == 0 || this.tickCount == 1) {
			this.seek(level);
		}
		if (this.getType() == Bistro.BOSS) {
			this.tickMingMaoSkills(level);
		}
		this.gear();
	}

	private void tickMingMaoSkills(ServerLevel level) {
		if (this.pearlCooldown > 0) {
			this.pearlCooldown--;
		}
		if (this.photoCooldown > 0) {
			this.photoCooldown--;
		}

		// During Skill 2 ("欣赏女装照"), Ming Mao stays immobilized for 3 seconds (60 ticks),
		// then immediately resumes normal melee combat while skills are on cooldown.
		if (this.photoHoldTicks > 0) {
			this.photoHoldTicks--;
			this.xxa = 0.0F;
			this.zza = 0.0F;
			this.setJumping(false);
			this.getNavigation().stop();
			this.setDeltaMovement(0.0D, Math.min(0.0D, this.getDeltaMovement().y), 0.0D);
			ServerPlayer victim = this.photoVictim != null
				? level.getServer().getPlayerList().getPlayer(this.photoVictim)
				: null;
			if (victim == null || !victim.isAlive() || victim.level() != level) {
				this.photoHoldTicks = 0;
				this.photoVictim = null;
			} else {
				this.getLookControl().setLookAt(victim, 180.0F, 90.0F);
				if (this.photoHoldTicks % 5 == 0) {
					level.sendParticles(
						ParticleTypes.HEART,
						this.getX(),
						this.getY() + 2.2D,
						this.getZ(),
						2,
						0.35D,
						0.25D,
						0.35D,
						0.02D
					);
				}
			}
			return;
		}

		LivingEntity target = this.getTarget();
		if (target == null || !target.isAlive() || !this.canAttack(target)) {
			return;
		}

		// Skill 2: "欣赏女装照" — when off cooldown, accelerate & sprint toward player;
		// within 3 blocks, force-grab player sitting on the ground for 3s + 5 debuffs + photo overlay!
		if (this.photoCooldown <= 0 && target instanceof ServerPlayer player && !player.isSpectator()) {
			double distSq = this.distanceToSqr(player);
			if (distSq <= PHOTO_GRAB_RADIUS * PHOTO_GRAB_RADIUS) {
				this.triggerPhotoSkill(level, player);
				return;
			}
			if (distSq <= 42.0D * 42.0D) {
				// Accelerate toward the player!
				this.addEffect(new MobEffectInstance(MobEffects.SPEED, 20, 2, false, false));
				if (this.tickCount % 4 == 0 || this.getNavigation().isDone()) {
					this.getNavigation().moveTo(player, 1.55D);
				}
				if (this.tickCount % 3 == 0) {
					level.sendParticles(
						ParticleTypes.SNOWFLAKE,
						this.getX(),
						this.getY() + 0.6D,
						this.getZ(),
						3,
						0.3D,
						0.3D,
						0.3D,
						0.03D
					);
				}
			}
		}

		// Skill 1: "流小珍珠" — 15s cooldown, swirl water particles, rise 8 floating water orbs,
		// pause 1s, then launch at Ghast-fireball speed for 6 damage + 2s Freezing!
		if (this.pearlCooldown <= 0 && this.distanceToSqr(target) <= 32.0D * 32.0D) {
			this.pearlCooldown = PEARL_COOLDOWN_TICKS;
			this.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
			for (ServerPlayer viewer : level.players()) {
				if (this.distanceToSqr(viewer) <= 48.0D * 48.0D) {
					viewer.sendSystemMessage(
						Component.literal("<茗猫> " + PEARL_SKILL_DIALOGUE).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
					);
				}
			}
			WaterPearlEntity.castPearlBarrage(level, this, target, false);
		}
	}

	private void triggerPhotoSkill(ServerLevel level, ServerPlayer player) {
		this.photoCooldown = PHOTO_COOLDOWN_TICKS;
		this.photoHoldTicks = PHOTO_HOLD_DURATION_TICKS;
		this.photoVictim = player.getUUID();
		this.removeEffect(MobEffects.SPEED);
		this.xxa = 0.0F;
		this.zza = 0.0F;
		this.setJumping(false);
		this.getNavigation().stop();
		this.setDeltaMovement(0.0D, Math.min(0.0D, this.getDeltaMovement().y), 0.0D);

		// Compute ground sitting spot right in front of Ming Mao
		Vec3 toward = player.position().subtract(this.position());
		double horiz = Math.hypot(toward.x, toward.z);
		double dx = horiz > 0.05D ? toward.x / horiz : Math.sin(-this.getYRot() * (Math.PI / 180.0D));
		double dz = horiz > 0.05D ? toward.z / horiz : Math.cos(-this.getYRot() * (Math.PI / 180.0D));
		double seatX = this.getX() + dx * 1.45D;
		double seatY = player.getY();
		double seatZ = this.getZ() + dz * 1.45D;

		ForcedSeatEntity seat = Bistro.FORCED_SEAT.create(level, EntitySpawnReason.MOB_SUMMONED);
		if (seat != null) {
			seat.setPos(seatX, seatY, seatZ);
			seat.configure(player, this, PHOTO_HOLD_DURATION_TICKS);
			level.addFreshEntity(seat);
			player.stopRiding();
			player.setDeltaMovement(Vec3.ZERO);
			player.startRiding(seat, true, false);
		}

		// Apply all 5 debuffs for 3 seconds (60 ticks): Blindness, Nausea, Slowness, Poison, Freezing!
		player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, PHOTO_HOLD_DURATION_TICKS, 0));
		player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, PHOTO_HOLD_DURATION_TICKS, 1));
		player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, PHOTO_HOLD_DURATION_TICKS, 4));
		player.addEffect(new MobEffectInstance(MobEffects.POISON, PHOTO_HOLD_DURATION_TICKS, 0));
		player.addEffect(new MobEffectInstance(MobEffects.FREEZING, PHOTO_HOLD_DURATION_TICKS, 0));
		player.setTicksFrozen(Math.max(player.getTicksFrozen(), PHOTO_HOLD_DURATION_TICKS));

		// Trigger 3-second HUD photo display on the captured player's client!
		ServerPlayNetworking.send(player, new MingMaoPhotoPayload(PHOTO_HOLD_DURATION_TICKS));

		for (ServerPlayer viewer : level.players()) {
			if (viewer == player || this.distanceToSqr(viewer) <= 48.0D * 48.0D) {
				viewer.sendSystemMessage(
					Component.literal("<茗猫> " + PHOTO_SKILL_DIALOGUE).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
				);
			}
		}
		level.playSound(
			null,
			this.getX(),
			this.getY(),
			this.getZ(),
			SoundEvents.ELDER_GUARDIAN_CURSE,
			SoundSource.HOSTILE,
			1.0F,
			1.15F
		);
	}

	private void alarm(ServerLevel level) {
		this.called = true;
		for (ServerPlayer player : level.players()) {
			if (this.distanceToSqr(player) < 6400.0D) {
				player.sendSystemMessage(Component.literal("<茗猫> 你们等着吧，我要用法律制裁你们"));
			}
		}
		guards(level, this, null, this.getTarget());
	}

	public static void guards(ServerLevel level, LivingEntity around, Player owner, LivingEntity quarry) {
		for (int i = 0; i < 2; i++) {
			Actor guard = Bistro.GUARD.create(level, EntitySpawnReason.MOB_SUMMONED);
			if (guard == null) {
				continue;
			}
			for (int j = 0; j < 10; j++) {
				double angle = i * Math.PI + j * 0.65D;
				guard.setPos(
					around.getX() + Math.cos(angle) * 1.5D,
					around.getY(),
					around.getZ() + Math.sin(angle) * 1.5D
				);
				if (level.noCollision(guard) && !level.getBlockState(guard.blockPosition().below()).isAir()) {
					break;
				}
				guard.setPos(around.position());
			}
			if (owner != null) {
				guard.owner = owner.getUUID();
				guard.patron = owner;
				guard.setPersistenceRequired();
			}
			if (quarry != null) {
				guard.hunt(quarry);
			}
			level.addFreshEntity(guard);
			level.sendParticles(
				ParticleTypes.ELECTRIC_SPARK,
				guard.getX(),
				guard.getY() + 1.0D,
				guard.getZ(),
				20,
				0.35D,
				0.7D,
				0.35D,
				0.04D
			);
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		Entity attacker = source.getEntity();
		if (this.getType() == Bistro.YANG
			&& this.getOffhandItem().getItem() == Items.SHIELD
			&& (source.is(DamageTypeTags.IS_PROJECTILE) || source.getDirectEntity() instanceof Projectile)) {
			this.raise(attacker);
			this.playSound(SoundEvents.SHIELD_BLOCK.value(), 1.0F, 1.0F);
			if (attacker instanceof LivingEntity living) {
				this.hunt(living);
			}
			return false;
		}
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && attacker instanceof LivingEntity living && living != this) {
			if (this.getType() == Bistro.CHEF && living instanceof Player && this.callDelay == 0) {
				guards(level, this, null, living);
				this.callDelay = 200;
			}
			if (this.isAlive()
				&& (this.getType() != Bistro.DOG || living instanceof Player)
				&& !(living instanceof Actor other
					&& other.getType() == Bistro.GUARD
					&& this.getType() == Bistro.GUARD)) {
				this.hunt(living);
			}
		}
		if (hurt && this.bar != null && !this.called && this.getHealth() <= 50.0F) {
			this.alarm(level);
		}
		return hurt;
	}

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		if (this.seated() || this.photoHoldTicks > 0 || (target instanceof LivingEntity living && !this.canAttack(living))) {
			return false;
		}
		boolean hit = super.doHurtTarget(level, target);
		if (hit && target instanceof LivingEntity living) {
			if (this.getType() == Bistro.GUARD) {
				Bistro.shock(living);
			}
			if (this.getType() == Bistro.BOSS) {
				living.addEffect(new MobEffectInstance(Bistro.FROST, 100));
				level.sendParticles(
					ParticleTypes.SNOWFLAKE,
					living.getX(),
					living.getY() + 1.0D,
					living.getZ(),
					16,
					0.4D,
					0.7D,
					0.4D,
					0.05D
				);
			}
		}
		return hit;
	}

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (this.getType() != Bistro.CHEF) {
			return super.mobInteract(player, hand);
		}
		if (!this.level().isClientSide()) {
			if (count(player, ModItems.RED_SAUSAGE) < 5) {
				player.sendSystemMessage(Component.literal("<67餐厅厨师> 五个红肠，换一份紫薯咖喱饭。"));
			} else {
				Inventory inv = player.getInventory();
				int left = 5;
				for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
					if (inv.getItem(i).getItem() == ModItems.RED_SAUSAGE) {
						left -= inv.removeItem(i, left).getCount();
					}
				}
				ItemStack rice = new ItemStack(Bistro.RICE);
				if (!inv.add(rice)) {
					player.spawnAtLocation((ServerLevel) this.level(), rice);
				}
				player.inventoryMenu.broadcastChanges();
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean causedByPlayer) {
		super.dropCustomDeathLoot(level, source, causedByPlayer);
		Item[] drops;
		if (this.getType() == Bistro.CHEF) {
			drops = new Item[]{ModItems.RED_SAUSAGE, Bistro.RICE, Items.MILK_BUCKET};
		} else if (this.getType() == Bistro.YANG) {
			drops = new Item[]{ModItems.RED_SAUSAGE};
		} else if (this.getType() == Bistro.DOG) {
			drops = new Item[]{Items.ROTTEN_FLESH};
		} else if (this.getType() == Bistro.GUARD) {
			drops = new Item[]{Bistro.BATON};
		} else {
			drops = new Item[]{Bistro.SAUCE, Bistro.ALARM, Bistro.BLADE, Bistro.NORTHEAST_STAFF};
		}
		for (Item drop : drops) {
			this.spawnAtLocation(level, new ItemStack(drop));
		}
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.storeNullable("Escort", UUIDUtil.CODEC, this.owner);
		output.storeNullable("Quarry", UUIDUtil.CODEC, this.quarry);
		output.putBoolean("Seated", this.seated());
		output.putBoolean("Called", this.called);
		output.putInt("Anger", this.anger);
		output.putInt("Delay", this.callDelay);
		output.putInt("PearlCooldown", this.pearlCooldown);
		output.putInt("PhotoCooldown", this.photoCooldown);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.owner = input.read("Escort", UUIDUtil.CODEC).orElse(null);
		this.quarry = input.read("Quarry", UUIDUtil.CODEC).orElse(null);
		this.entityData.set(SEATED, input.getBooleanOr("Seated", this.getType() == Bistro.DOG));
		this.called = input.getBooleanOr("Called", false);
		this.anger = input.getIntOr("Anger", 0);
		this.callDelay = input.getIntOr("Delay", 0);
		this.pearlCooldown = input.getIntOr("PearlCooldown", 0);
		this.photoCooldown = input.getIntOr("PhotoCooldown", 0);
		this.gear();
	}
}
