package com.mindcontroldog.bistro;

import com.mindcontroldog.MindControlDogMod;
import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Water Pearl projectile entity for Skill 1 "流小珍珠" (Ming Mao & Northeast Staff):
 * 1. Emerges smoothly from the ground around the caster into an unobstructed floating 8-orb halo.
 * 2. Pauses in mid-air for 1 second (20 ticks) dripping water particles.
 * 3. Launches at Ghast-fireball speed (~1.05 blocks/tick), trailing water droplet particles
 *    (and automatically homing onto players who attacked the holder as well as nearby enemies
 *    when cast from 东北之杖).
 * 4. Deals 6 damage + 2 seconds (40 ticks) of Freezing on impact.
 */
public class WaterPearlEntity extends Entity {
	public static final int ORB_COUNT = 8;
	public static final int RISE_TICKS = 8;
	public static final int HOVER_PAUSE_TICKS = 20; // exact 1 second hover pause
	public static final float IMPACT_DAMAGE = 6.0F;
	public static final int FREEZE_EFFECT_TICKS = 40; // 2 seconds of Freezing
	public static final double GHAST_FIREBALL_SPEED = 1.05D;
	public static final double HOMING_SEARCH_RADIUS = 42.0D;
	public static final long ATTACKER_MEMORY_TICKS = 5 * 60 * 20L; // remember attacking players for 5 minutes
	private static final int MAX_FLIGHT_TICKS = 140;

	public static final ResourceKey<DamageType> WATER_PEARL_DAMAGE =
		ResourceKey.create(Registries.DAMAGE_TYPE, MindControlDogMod.id("water_pearl"));

	private static final EntityDataAccessor<Integer> DATA_AGE =
		SynchedEntityData.defineId(WaterPearlEntity.class, EntityDataSerializers.INT);

	/**
	 * Tracks players who have attacked a holder: victimPlayerUuid -> (attackerPlayerUuid -> lastAttackGameTime).
	 */
	private static final Map<UUID, Map<UUID, Long>> PLAYER_ATTACKERS = new ConcurrentHashMap<>();

	@Nullable
	private UUID ownerUuid;
	@Nullable
	private UUID targetUuid;
	private boolean homing;
	private int launchDelayTicks;
	private int flightTicks;
	private boolean launched;
	private Vec3 riseStart = Vec3.ZERO;
	private Vec3 hoverPos = Vec3.ZERO;
	private Vec3 fallbackDir = new Vec3(0.0D, 0.0D, 1.0D);

	public WaterPearlEntity(EntityType<? extends WaterPearlEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	/**
	 * Records that {@code attackerUuid} damaged {@code victimUuid} at {@code gameTime}.
	 */
	public static void recordPlayerAttack(UUID victimUuid, UUID attackerUuid, long gameTime) {
		if (victimUuid == null || attackerUuid == null || victimUuid.equals(attackerUuid)) {
			return;
		}
		PLAYER_ATTACKERS
			.computeIfAbsent(victimUuid, k -> new ConcurrentHashMap<>())
			.put(attackerUuid, gameTime);
	}

	/**
	 * Returns true if {@code candidateUuid} attacked {@code holderUuid} within {@link #ATTACKER_MEMORY_TICKS}.
	 */
	public static boolean hasRecentlyAttacked(UUID holderUuid, UUID candidateUuid, long nowGameTime) {
		if (holderUuid == null || candidateUuid == null || holderUuid.equals(candidateUuid)) {
			return false;
		}
		Map<UUID, Long> attackers = PLAYER_ATTACKERS.get(holderUuid);
		if (attackers == null) {
			return false;
		}
		Long at = attackers.get(candidateUuid);
		if (at == null) {
			return false;
		}
		if (nowGameTime - at > ATTACKER_MEMORY_TICKS || nowGameTime < at) {
			attackers.remove(candidateUuid);
			return false;
		}
		return true;
	}

	public static void clearAttackerMemory() {
		PLAYER_ATTACKERS.clear();
	}

	public static boolean isAttackingPlayer(ServerLevel level, LivingEntity owner, Player candidate) {
		if (!(owner instanceof Player holder) || candidate == holder) {
			return false;
		}
		if (hasRecentlyAttacked(holder.getUUID(), candidate.getUUID(), level.getGameTime())) {
			return true;
		}
		if (holder.getLastHurtByMob() == candidate
			&& holder.tickCount - holder.getLastHurtByMobTimestamp() <= ATTACKER_MEMORY_TICKS) {
			return true;
		}
		return candidate.getLastHurtMob() == holder
			&& candidate.tickCount - candidate.getLastHurtMobTimestamp() <= 2400;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_AGE, 0);
	}

	public int getPearlAge() {
		return this.entityData.get(DATA_AGE);
	}

	/**
	 * Summons the 8 water pearls around {@code caster} with swirling water particles.
	 */
	public static void castPearlBarrage(
		ServerLevel level,
		LivingEntity caster,
		@Nullable LivingEntity fixedTarget,
		boolean homing
	) {
		// Swirling water particle aura around the caster
		for (int i = 0; i < 36; i++) {
			double a = i * (Math.PI * 2.0D / 36.0D);
			double r = 1.2D + (i % 3) * 0.45D;
			level.sendParticles(
				ParticleTypes.SPLASH,
				caster.getX() + Math.cos(a) * r,
				caster.getY() + 0.3D + (i % 4) * 0.35D,
				caster.getZ() + Math.sin(a) * r,
				2,
				0.15D,
				0.2D,
				0.15D,
				0.08D
			);
		}
		level.sendParticles(
			ParticleTypes.DRIPPING_WATER,
			caster.getX(),
			caster.getY() + 1.4D,
			caster.getZ(),
			24,
			1.2D,
			0.8D,
			1.2D,
			0.02D
		);
		level.playSound(
			null,
			caster.getX(),
			caster.getY(),
			caster.getZ(),
			SoundEvents.AMBIENT_UNDERWATER_ENTER,
			caster instanceof Player ? SoundSource.PLAYERS : SoundSource.HOSTILE,
			1.15F,
			1.25F
		);

		Vec3 look = caster.getLookAngle().normalize();
		Vec3 eyePos = caster.getEyePosition();
		double baseAngle = Math.atan2(look.z, look.x);
		for (int i = 0; i < ORB_COUNT; i++) {
			WaterPearlEntity pearl = Bistro.WATER_PEARL.create(level, EntitySpawnReason.MOB_SUMMONED);
			if (pearl == null) {
				continue;
			}
			double angle = baseAngle + i * (Math.PI * 2.0D / ORB_COUNT);
			double radius = 2.2D;
			double desiredX = caster.getX() + Math.cos(angle) * radius;
			double desiredZ = caster.getZ() + Math.sin(angle) * radius;
			double groundY = caster.getY();
			double desiredHoverY = groundY + 1.85D + (i % 2) * 0.55D;

			// Prevent pearls from spawning inside walls/ceilings and dying immediately upon launch
			Vec3 desiredHover = new Vec3(desiredX, desiredHoverY, desiredZ);
			BlockHitResult wallCheck = level.clip(
				new ClipContext(eyePos, desiredHover, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster)
			);
			Vec3 safeHover = wallCheck.getType() == HitResult.Type.BLOCK
				? eyePos.lerp(wallCheck.getLocation(), 0.72D)
				: desiredHover;

			pearl.ownerUuid = caster.getUUID();
			pearl.targetUuid = fixedTarget != null ? fixedTarget.getUUID() : null;
			pearl.homing = homing;
			pearl.riseStart = new Vec3(safeHover.x, Math.max(groundY - 0.35D, safeHover.y - 1.8D), safeHover.z);
			pearl.hoverPos = safeHover;
			pearl.fallbackDir = look;
			pearl.launchDelayTicks = RISE_TICKS + HOVER_PAUSE_TICKS + i * 2;
			pearl.setPos(pearl.riseStart);
			level.addFreshEntity(pearl);

			// Ground emergence water burst under each pearl
			level.sendParticles(
				ParticleTypes.SPLASH,
				safeHover.x,
				groundY + 0.15D,
				safeHover.z,
				10,
				0.22D,
				0.35D,
				0.22D,
				0.12D
			);
		}
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			return;
		}
		ServerLevel level = (ServerLevel) this.level();
		int age = this.getPearlAge() + 1;
		this.entityData.set(DATA_AGE, age);

		LivingEntity owner = this.resolveOwner(level);
		if (!this.launched) {
			if (age <= RISE_TICKS) {
				double progress = age / (double) RISE_TICKS;
				double eased = 1.0D - Math.pow(1.0D - progress, 2.0D);
				Vec3 nextPos = this.riseStart.lerp(this.hoverPos, eased);
				this.setPos(nextPos);
				level.sendParticles(ParticleTypes.SPLASH, nextPos.x, nextPos.y, nextPos.z, 3, 0.14D, 0.16D, 0.14D, 0.05D);
			} else if (age < this.launchDelayTicks) {
				double bob = Math.sin((age - RISE_TICKS) * 0.32D) * 0.14D;
				this.setPos(this.hoverPos.x, this.hoverPos.y + bob, this.hoverPos.z);
				if (age % 2 == 0) {
					level.sendParticles(
						ParticleTypes.DRIPPING_WATER,
						this.getX(),
						this.getY() - 0.1D,
						this.getZ(),
						2,
						0.12D,
						0.08D,
						0.12D,
						0.01D
					);
				}
			} else {
				this.launchOrb(level, owner);
			}
			return;
		}

		// In-flight phase: trail water droplets, steer tightly if homing, check hit against entities/blocks
		this.flightTicks++;
		if (this.flightTicks > MAX_FLIGHT_TICKS || !level.hasChunkAt(this.blockPosition())) {
			this.splashAndDiscard(level);
			return;
		}

		Vec3 vel = this.getDeltaMovement();
		if (this.homing) {
			LivingEntity target = this.resolveOrFindHomingTarget(level, owner);
			if (target != null) {
				Vec3 aimPoint = new Vec3(target.getX(), target.getY() + target.getBbHeight() * 0.55D, target.getZ());
				Vec3 desired = aimPoint.subtract(this.position());
				double distSq = desired.lengthSqr();
				if (distSq > 1.0E-4D) {
					double dist = Math.sqrt(distSq);
					Vec3 desiredVel = desired.scale(GHAST_FIREBALL_SPEED / dist);
					// Tighter steering when close so pearls never overshoot or orbit targets
					double turnWeight = dist < 5.0D ? 0.72D : (dist < 11.0D ? 0.50D : 0.36D);
					Vec3 blended = vel.lerp(desiredVel, turnWeight);
					if (blended.lengthSqr() < 1.0E-4D) {
						vel = desiredVel;
					} else {
						vel = blended.normalize().scale(GHAST_FIREBALL_SPEED);
					}
				}
			}
		} else {
			double speed = vel.length();
			if (speed > 1.0E-4D && speed < GHAST_FIREBALL_SPEED) {
				vel = vel.normalize().scale(Math.min(GHAST_FIREBALL_SPEED, speed + 0.06D));
			}
		}
		this.setDeltaMovement(vel);

		Vec3 start = this.position();
		Vec3 end = start.add(vel);

		// Swept collision check against solid blocks
		HitResult blockHit = level.clip(
			new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)
		);
		Vec3 traceEnd = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : end;

		// Swept collision check against living targets
		LivingEntity hitTarget = null;
		double closestDistSq = start.distanceToSqr(traceEnd);
		AABB searchBox = new AABB(start, traceEnd).inflate(0.55D);
		for (LivingEntity candidate : level.getEntitiesOfClass(
			LivingEntity.class,
			searchBox,
			e -> this.canStrike(level, e, owner)
		)) {
			AABB box = candidate.getBoundingBox().inflate(0.38D);
			Vec3 hitPoint = box.contains(start) ? start : box.clip(start, traceEnd).orElse(null);
			if (hitPoint != null) {
				double dSq = start.distanceToSqr(hitPoint);
				if (dSq <= closestDistSq) {
					closestDistSq = dSq;
					traceEnd = hitPoint;
					hitTarget = candidate;
				}
			}
		}

		// Trail water droplet particles along flight segment
		for (int i = 0; i < 3; i++) {
			Vec3 p = start.lerp(traceEnd, i / 3.0D);
			level.sendParticles(ParticleTypes.FALLING_WATER, p.x, p.y, p.z, 2, 0.08D, 0.08D, 0.08D, 0.01D);
		}
		level.sendParticles(
			ParticleTypes.DRIPPING_WATER,
			traceEnd.x,
			traceEnd.y,
			traceEnd.z,
			2,
			0.1D,
			0.1D,
			0.1D,
			0.02D
		);
		level.sendParticles(ParticleTypes.SPLASH, traceEnd.x, traceEnd.y, traceEnd.z, 2, 0.06D, 0.06D, 0.06D, 0.03D);

		this.setPos(traceEnd);

		if (hitTarget != null) {
			DamageSource dmg = new DamageSource(
				level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(WATER_PEARL_DAMAGE),
				this,
				owner
			);
			if (hitTarget.hurtServer(level, dmg, IMPACT_DAMAGE)) {
				hitTarget.addEffect(new MobEffectInstance(MobEffects.FREEZING, FREEZE_EFFECT_TICKS, 0), owner);
				hitTarget.setTicksFrozen(Math.max(hitTarget.getTicksFrozen(), 100));
			}
			level.playSound(
				null,
				traceEnd.x,
				traceEnd.y,
				traceEnd.z,
				SoundEvents.PLAYER_SPLASH_HIGH_SPEED,
				SoundSource.HOSTILE,
				0.9F,
				1.35F
			);
			level.sendParticles(
				ParticleTypes.SNOWFLAKE,
				traceEnd.x,
				traceEnd.y,
				traceEnd.z,
				12,
				0.35D,
				0.35D,
				0.35D,
				0.06D
			);
			this.splashAndDiscard(level);
		} else if (blockHit.getType() != HitResult.Type.MISS) {
			this.splashAndDiscard(level);
		}
	}

	private void launchOrb(ServerLevel level, @Nullable LivingEntity owner) {
		this.launched = true;
		LivingEntity target = this.homing
			? this.resolveOrFindHomingTarget(level, owner)
			: this.resolveFixedTarget(level);

		Vec3 dir;
		if (target != null && target.isAlive()) {
			Vec3 aimPoint = new Vec3(target.getX(), target.getY() + target.getBbHeight() * 0.55D, target.getZ());
			dir = aimPoint.subtract(this.position());
			if (dir.lengthSqr() < 1.0E-4D) {
				dir = this.fallbackDir;
			}
		} else if (owner != null) {
			dir = owner.getLookAngle();
		} else {
			dir = this.fallbackDir;
		}
		this.setDeltaMovement(dir.normalize().scale(GHAST_FIREBALL_SPEED));
		level.playSound(
			null,
			this.getX(),
			this.getY(),
			this.getZ(),
			SoundEvents.TRIDENT_THROW.value(),
			SoundSource.HOSTILE,
			0.75F,
			1.45F
		);
	}

	private void splashAndDiscard(ServerLevel level) {
		level.sendParticles(
			ParticleTypes.SPLASH,
			this.getX(),
			this.getY(),
			this.getZ(),
			14,
			0.3D,
			0.3D,
			0.3D,
			0.1D
		);
		this.discard();
	}

	@Nullable
	private LivingEntity resolveOwner(ServerLevel level) {
		if (this.ownerUuid == null) {
			return null;
		}
		Entity ent = level.getEntity(this.ownerUuid);
		return ent instanceof LivingEntity living ? living : null;
	}

	@Nullable
	private LivingEntity resolveFixedTarget(ServerLevel level) {
		if (this.targetUuid == null) {
			return null;
		}
		Entity ent = level.getEntity(this.targetUuid);
		return ent instanceof LivingEntity living && living.isAlive() ? living : null;
	}

	@Nullable
	private LivingEntity resolveOrFindHomingTarget(ServerLevel level, @Nullable LivingEntity owner) {
		LivingEntity current = this.resolveFixedTarget(level);
		if (current != null
			&& this.canHomeOnto(level, current, owner)
			&& current.distanceToSqr(this) <= HOMING_SEARCH_RADIUS * HOMING_SEARCH_RADIUS) {
			return current;
		}

		AABB box = this.getBoundingBox().inflate(HOMING_SEARCH_RADIUS);
		LivingEntity best = level.getEntitiesOfClass(
			LivingEntity.class,
			box,
			e -> this.canHomeOnto(level, e, owner)
		).stream()
			.min(Comparator.comparingDouble(e -> this.homingPriorityScore(level, e, owner)))
			.orElse(null);

		this.targetUuid = best != null ? best.getUUID() : null;
		return best;
	}

	private boolean canHomeOnto(ServerLevel level, LivingEntity candidate, @Nullable LivingEntity owner) {
		if (!this.canStrike(level, candidate, owner)) {
			return false;
		}
		if (candidate instanceof Player player) {
			// Only track players who have attacked the holder (or any targetable player if cast by a mob)
			return !(owner instanceof Player) || isAttackingPlayer(level, owner, player);
		}
		// Never waste homing orbs on unprovoked passive farm animals / villagers / ambient bats
		if (isPassiveNonCombatMob(candidate)) {
			if (owner == null) {
				return false;
			}
			boolean provokedOwner = owner.getLastHurtByMob() == candidate
				|| (owner.getLastHurtMob() == candidate && owner.tickCount - owner.getLastHurtMobTimestamp() <= 200);
			return provokedOwner;
		}
		return true;
	}

	private double homingPriorityScore(ServerLevel level, LivingEntity candidate, @Nullable LivingEntity owner) {
		double distSq = candidate.distanceToSqr(this);
		// Tier 1: Players who attacked the holder, or the direct attacker/target of the holder
		if (candidate instanceof Player player && owner != null && isAttackingPlayer(level, owner, player)) {
			return distSq * 0.12D;
		}
		if (owner != null && (owner.getLastHurtByMob() == candidate
			|| (owner.getLastHurtMob() == candidate && owner.tickCount - owner.getLastHurtMobTimestamp() <= 200))) {
			return distSq * 0.18D;
		}
		// Tier 2: Hostile monsters or mobs actively targeting the holder
		if (candidate instanceof Mob mob && owner != null && mob.getTarget() == owner) {
			return distSq * 0.25D;
		}
		if (candidate instanceof Enemy || candidate.getType().getCategory() == MobCategory.MONSTER) {
			return distSq * 0.40D;
		}
		// Tier 3: Other combat/neutral entities (e.g. mod bosses & fighters)
		return distSq;
	}

	private static boolean isPassiveNonCombatMob(LivingEntity entity) {
		return entity instanceof Animal
			|| entity instanceof WaterAnimal
			|| entity instanceof AbstractVillager
			|| entity instanceof AmbientCreature;
	}

	private boolean canStrike(ServerLevel level, LivingEntity candidate, @Nullable LivingEntity owner) {
		if (!candidate.isAlive() || candidate.isSpectator() || candidate instanceof ArmorStand) {
			return false;
		}
		if (candidate instanceof Player p && p.isCreative()) {
			return false;
		}
		if (owner != null) {
			if (candidate == owner || candidate.isAlliedTo(owner)) {
				return false;
			}
			if (owner instanceof Player && candidate instanceof OwnableEntity ownable
				&& ownable.getOwnerReference() != null
				&& owner.getUUID().equals(ownable.getOwnerReference().getUUID())) {
				return false;
			}
			if (owner instanceof Player && candidate instanceof Player otherPlayer) {
				if (!isAttackingPlayer(level, owner, otherPlayer)) {
					return false;
				}
			}
			if (owner instanceof Actor && candidate instanceof Actor other && other.getType() == Bistro.GUARD) {
				return false;
			}
		}
		return true;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		this.ownerUuid = input.read("Owner", UUIDUtil.CODEC).orElse(null);
		this.targetUuid = input.read("Target", UUIDUtil.CODEC).orElse(null);
		this.homing = input.getBooleanOr("Homing", false);
		this.launched = input.getBooleanOr("Launched", false);
		this.flightTicks = input.getIntOr("FlightTicks", 0);
		this.launchDelayTicks = input.getIntOr("LaunchDelay", RISE_TICKS + HOVER_PAUSE_TICKS);
		this.entityData.set(DATA_AGE, input.getIntOr("PearlAge", 0));
		BlockPos startPos = input.read("HoverPos", BlockPos.CODEC).orElse(this.blockPosition());
		this.hoverPos = Vec3.atCenterOf(startPos);
		this.riseStart = this.hoverPos;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		output.storeNullable("Owner", UUIDUtil.CODEC, this.ownerUuid);
		output.storeNullable("Target", UUIDUtil.CODEC, this.targetUuid);
		output.putBoolean("Homing", this.homing);
		output.putBoolean("Launched", this.launched);
		output.putInt("FlightTicks", this.flightTicks);
		output.putInt("LaunchDelay", this.launchDelayTicks);
		output.putInt("PearlAge", this.getPearlAge());
		output.store("HoverPos", BlockPos.CODEC, BlockPos.containing(this.hoverPos));
	}
}
