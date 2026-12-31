package com.mindcontroldog.entity;

import com.mindcontroldog.bistro.Actor;
import com.mindcontroldog.bistro.Bistro;
import com.mindcontroldog.block.GaokaoPaperBlock;
import com.mindcontroldog.block.GaokaoPaperBlockEntity;
import com.mindcontroldog.block.Pc4060Block;
import com.mindcontroldog.block.PcMonitorBlock;
import java.util.EnumSet;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Entity "郭嘉宁" (Guo Jianing, abbreviated GJN):
 * - Base stats: 20 HP, 5 attack damage, uses Nino Nakano (long hair) slim skin.
 * - Actively attacks Tan Zhan, Zhang Chenyu, and Yang Yujie (and mutually hostile with Tan Zhan).
 * - Tracks "学习进度" (studyProgress, base 0.0) and "学习效率" (studyEfficiency, base 1.0):
 *   - Daytime: sits at his desk studying, adding 1.0 * studyEfficiency per game day (in smooth steps).
 *   - Nighttime: turns on his PC monitor to watch yellow content ("黄色画面"), adding +0.1 studyEfficiency per night.
 *   - If Tan Zhan is within 30 blocks at night while GJN is watching, Tan Zhan mind-controls the PC to black screen
 *     and leaves: GJN fails to gain tonight's bonus, loses 0.1 studyEfficiency, turns RED, broadcasts angry chat and
 *     status warning, and stays in bad state until night passes.
 *   - When studyProgress >= 3.1 OR 3 in-game days pass without being mind-controlled by Tan Zhan: stops progress/efficiency
 *     calculation, broadcasts bold red "郭嘉宁高考成功通过", enters Gaokao Passed state (5x max HP & 5x attack damage = 100 HP / 25 ATK,
 *     emits heart particles).
 *   - When 3 game days pass after spawning (having been mind-controlled by Tan Zhan) and studyProgress < 3.0: broadcasts bold blue
 *     "郭嘉宁高考失利", enters Sad state (turns BLUE, permanent Weakness II).
 * - Drops 1 Gaokao Exam Paper ("高考试卷", suffix "高考加油") upon death.
 */
public class GuoJianingEntity extends PathfinderMob {
	public static final double BASE_MAX_HEALTH = 20.0D;
	public static final double BASE_ATTACK_DAMAGE = 5.0D;
	public static final double PASS_THRESHOLD = 3.1D;
	public static final double FAIL_THRESHOLD = 3.0D;
	public static final double MIN_EFFICIENCY = 0.1D;
	public static final long THREE_DAYS_TICKS = 72000L;

	public static final int DAILY_STUDY_STEPS = 10;
	public static final int STUDY_STEP_TICKS = 100; // 10 * 100 = 1000 ticks (50s) -> exact 1.0 * efficiency per day
	public static final int NIGHT_WATCH_REQUIRED_TICKS = 200; // 10s uninterrupted watching grants tonight's +0.1

	public static final int EXAM_PREPARING = 0;
	public static final int EXAM_PASSED = 1;
	public static final int EXAM_FAILED = 2;

	public static final int ACTIVITY_IDLE = 0;
	public static final int ACTIVITY_STUDYING = 1;
	public static final int ACTIVITY_WATCHING_NSFW = 2;
	public static final int ACTIVITY_SABOTAGED = 3;

	public static final int COLOR_NORMAL = 0;
	public static final int COLOR_RED = 1;
	public static final int COLOR_BLUE = 2;

	private static final DustParticleOptions RED_RAGE_DUST = new DustParticleOptions(0xFF2828, 0.9F);
	private static final DustParticleOptions BLUE_SAD_DUST = new DustParticleOptions(0x3B82FF, 0.9F);

	private static final EntityDataAccessor<Integer> DATA_COLOR_MODE =
		SynchedEntityData.defineId(GuoJianingEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_SITTING =
		SynchedEntityData.defineId(GuoJianingEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> DATA_EXAM_STATE =
		SynchedEntityData.defineId(GuoJianingEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_ACTIVITY =
		SynchedEntityData.defineId(GuoJianingEntity.class, EntityDataSerializers.INT);

	private double studyProgress = 0.0D;
	private double studyEfficiency = 1.0D;
	private int examState = EXAM_PREPARING;
	private int activityState = ACTIVITY_IDLE;
	private boolean sabotagedTonight = false;
	private boolean nightEfficiencyGranted = false;
	private int dailyStudyStepsDone = 0;
	private int studyStepTimer = 0;
	private int nightWatchTicks = 0;
	private long lastClockTime = -1L;
	private long elapsedClockTicks = 0L;
	private int completedNights = 0;
	private long ticksWithoutMindControl = 0L;
	private int nightsWithoutMindControl = 0;
	private boolean wasNight = false;
	private int stationScanCooldown = 0;

	@Nullable
	private BlockPos chairPos;
	@Nullable
	private BlockPos deskPos;
	@Nullable
	private BlockPos monitorPos;
	@Nullable
	private BlockPos pcPos;
	@Nullable
	private BlockPos paperPos;

	public GuoJianingEntity(EntityType<? extends GuoJianingEntity> entityType, Level level) {
		super(entityType, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
			.add(Attributes.MAX_HEALTH, BASE_MAX_HEALTH)
			.add(Attributes.MOVEMENT_SPEED, 0.29D)
			.add(Attributes.ATTACK_DAMAGE, BASE_ATTACK_DAMAGE)
			.add(Attributes.FOLLOW_RANGE, 32.0D);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_COLOR_MODE, COLOR_NORMAL);
		builder.define(DATA_SITTING, false);
		builder.define(DATA_EXAM_STATE, EXAM_PREPARING);
		builder.define(DATA_ACTIVITY, ACTIVITY_IDLE);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.15D, true, 16));
		this.goalSelector.addGoal(2, new GjnDeskRoutineGoal(this));
		this.goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.78D));
		this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 10.0F));
		this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));

		this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(
			this,
			LivingEntity.class,
			5,
			true,
			false,
			(target, level) -> {
				if (target instanceof TanZhanEntity) {
					return !this.isWatchingNsfw();
				}
				return target instanceof ZhangChenyuEntity
					|| (target instanceof Actor actor && actor.getType() == Bistro.YANG);
			}
		));
	}

	public void bindCabinStation(
		BlockPos chairPos,
		BlockPos deskPos,
		BlockPos monitorPos,
		BlockPos pcPos,
		BlockPos paperPos
	) {
		this.chairPos = chairPos.immutable();
		this.deskPos = deskPos.immutable();
		this.monitorPos = monitorPos.immutable();
		this.pcPos = pcPos.immutable();
		this.paperPos = paperPos.immutable();
		this.setPersistenceRequired();
	}

	public static boolean isNightTime(ServerLevel level) {
		long timeOfDay = Math.floorMod(level.getDefaultClockTime(), 24000L);
		return timeOfDay >= 13000L && timeOfDay < 23000L;
	}

	private static double round3(double value) {
		return Math.round(value * 1000.0D) / 1000.0D;
	}

	public double getStudyProgress() {
		return this.studyProgress;
	}

	public double getStudyEfficiency() {
		return this.studyEfficiency;
	}

	public int getExamState() {
		return this.entityData.get(DATA_EXAM_STATE);
	}

	public int getColorMode() {
		return this.entityData.get(DATA_COLOR_MODE);
	}

	public boolean isSittingAtDesk() {
		return this.entityData.get(DATA_SITTING);
	}

	public int getActivityState() {
		return this.entityData.get(DATA_ACTIVITY);
	}

	public boolean isWatchingNsfw() {
		return this.examState == EXAM_PREPARING
			&& this.activityState == ACTIVITY_WATCHING_NSFW
			&& !this.sabotagedTonight;
	}

	public boolean isSabotagedTonight() {
		return this.sabotagedTonight;
	}

	@Nullable
	public BlockPos getMonitorPos() {
		return this.monitorPos;
	}

	public int getElapsedDaysDisplay() {
		int byTicks = (int) (this.elapsedClockTicks / 24000L);
		return Math.max(byTicks, this.completedNights);
	}

	public Component getStatusDisplayComponent() {
		if (this.examState == EXAM_PASSED) {
			return Component.translatable("message.mindcontroldog.gjn.status.passed")
				.withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
		}
		if (this.examState == EXAM_FAILED) {
			return Component.translatable("message.mindcontroldog.gjn.status.failed")
				.withStyle(ChatFormatting.BLUE, ChatFormatting.BOLD);
		}
		if (this.sabotagedTonight) {
			return Component.translatable("message.mindcontroldog.gjn.status.sabotaged")
				.withStyle(ChatFormatting.DARK_RED);
		}
		return switch (this.activityState) {
			case ACTIVITY_STUDYING -> Component.translatable("message.mindcontroldog.gjn.status.studying")
				.withStyle(ChatFormatting.GREEN);
			case ACTIVITY_WATCHING_NSFW -> Component.translatable("message.mindcontroldog.gjn.status.watching")
				.withStyle(ChatFormatting.YELLOW);
			default -> Component.translatable("message.mindcontroldog.gjn.status.preparing")
				.withStyle(ChatFormatting.AQUA);
		};
	}

	public long getTicksWithoutMindControl() {
		return this.ticksWithoutMindControl;
	}

	public int getNightsWithoutMindControl() {
		return this.nightsWithoutMindControl;
	}

	public static boolean hasThreeDaysWithoutMindControl(long ticksWithoutMindControl, int nightsWithoutMindControl) {
		return ticksWithoutMindControl >= THREE_DAYS_TICKS || nightsWithoutMindControl >= 3;
	}

	public static int evaluateExamOutcome(
		double studyProgress,
		long elapsedClockTicks,
		int completedNights,
		long ticksWithoutMindControl,
		int nightsWithoutMindControl
	) {
		if (studyProgress >= PASS_THRESHOLD - 1.0E-6D
			|| hasThreeDaysWithoutMindControl(ticksWithoutMindControl, nightsWithoutMindControl)) {
			return EXAM_PASSED;
		}
		if ((elapsedClockTicks >= THREE_DAYS_TICKS || completedNights >= 3)
			&& studyProgress < FAIL_THRESHOLD - 1.0E-6D) {
			return EXAM_FAILED;
		}
		return EXAM_PREPARING;
	}

	/**
	 * Called by Tan Zhan when within 30 blocks at night while Guo Jianing is watching the yellow screen.
	 * Blacks out the monitor, deducts 0.1 study efficiency (revoking tonight's bonus if already applied),
	 * resets the 3-day no-mind-control timer, turns GJN red, and broadcasts the required angry chat + warning messages.
	 */
	public boolean onSabotagedByTanZhan(ServerLevel level, TanZhanEntity tanZhan) {
		if (!this.isAlive() || this.examState != EXAM_PREPARING || this.sabotagedTonight) {
			return false;
		}
		if (this.monitorPos != null && level.getBlockState(this.monitorPos).getBlock() instanceof PcMonitorBlock) {
			PcMonitorBlock.setScreenMode(level, this.monitorPos, PcMonitorBlock.ScreenMode.BLACK_SCREEN);
		}
		if (this.nightEfficiencyGranted) {
			this.studyEfficiency = Math.max(MIN_EFFICIENCY, round3(this.studyEfficiency - 0.1D));
			this.nightEfficiencyGranted = false;
		}
		this.studyEfficiency = Math.max(MIN_EFFICIENCY, round3(this.studyEfficiency - 0.1D));
		this.sabotagedTonight = true;
		this.ticksWithoutMindControl = 0L;
		this.nightsWithoutMindControl = 0;
		this.activityState = ACTIVITY_SABOTAGED;
		this.setSittingAtDesk(false);
		this.syncVisualState();

		level.playSound(
			null,
			this.getX(),
			this.getY(),
			this.getZ(),
			SoundEvents.VILLAGER_NO,
			SoundSource.HOSTILE,
			1.1F,
			0.85F
		);
		level.sendParticles(
			ParticleTypes.ANGRY_VILLAGER,
			this.getX(),
			this.getY() + 1.5D,
			this.getZ(),
			8,
			0.35D,
			0.35D,
			0.35D,
			0.02D
		);
		level.sendParticles(
			RED_RAGE_DUST,
			this.getX(),
			this.getY() + 1.0D,
			this.getZ(),
			18,
			0.4D,
			0.6D,
			0.4D,
			0.0D
		);

		level.getServer().getPlayerList().broadcastSystemMessage(
			Component.literal("<郭嘉宁> ￥%……&%￥#！谈战我操你妈")
				.withStyle(ChatFormatting.RED),
			false
		);
		level.getServer().getPlayerList().broadcastSystemMessage(
			Component.translatable("message.mindcontroldog.gjn.sabotaged_notice")
				.withStyle(ChatFormatting.GOLD),
			false
		);
		return true;
	}

	private void triggerGaokaoPassed(ServerLevel level) {
		if (this.examState != EXAM_PREPARING) {
			return;
		}
		this.examState = EXAM_PASSED;
		this.activityState = ACTIVITY_IDLE;
		this.sabotagedTonight = false;
		this.setSittingAtDesk(false);

		AttributeInstance healthAttr = this.getAttribute(Attributes.MAX_HEALTH);
		if (healthAttr != null) {
			healthAttr.setBaseValue(BASE_MAX_HEALTH * 5.0D);
		}
		AttributeInstance attackAttr = this.getAttribute(Attributes.ATTACK_DAMAGE);
		if (attackAttr != null) {
			attackAttr.setBaseValue(BASE_ATTACK_DAMAGE * 5.0D);
		}
		this.setHealth(this.getMaxHealth());

		if (this.monitorPos != null && level.getBlockState(this.monitorPos).getBlock() instanceof PcMonitorBlock) {
			PcMonitorBlock.setScreenMode(level, this.monitorPos, PcMonitorBlock.ScreenMode.DESKTOP);
		}

		this.syncVisualState();

		level.playSound(
			null,
			this.getX(),
			this.getY(),
			this.getZ(),
			SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
			SoundSource.NEUTRAL,
			1.2F,
			1.0F
		);
		level.sendParticles(
			ParticleTypes.HEART,
			this.getX(),
			this.getY() + 1.2D,
			this.getZ(),
			20,
			0.6D,
			0.7D,
			0.6D,
			0.05D
		);
		level.getServer().getPlayerList().broadcastSystemMessage(
			Component.translatable("message.mindcontroldog.gjn.gaokao_passed")
				.withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
			false
		);
	}

	private void triggerGaokaoFailed(ServerLevel level) {
		if (this.examState != EXAM_PREPARING) {
			return;
		}
		this.examState = EXAM_FAILED;
		this.activityState = ACTIVITY_IDLE;
		this.sabotagedTonight = false;
		this.setSittingAtDesk(false);
		this.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 400, 1, false, true));

		if (this.monitorPos != null && level.getBlockState(this.monitorPos).getBlock() instanceof PcMonitorBlock) {
			PcMonitorBlock.setScreenMode(level, this.monitorPos, PcMonitorBlock.ScreenMode.OFF);
		}

		this.syncVisualState();

		level.playSound(
			null,
			this.getX(),
			this.getY(),
			this.getZ(),
			SoundEvents.ELDER_GUARDIAN_CURSE,
			SoundSource.NEUTRAL,
			0.7F,
			0.85F
		);
		level.sendParticles(
			BLUE_SAD_DUST,
			this.getX(),
			this.getY() + 1.0D,
			this.getZ(),
			22,
			0.45D,
			0.65D,
			0.45D,
			0.0D
		);
		level.getServer().getPlayerList().broadcastSystemMessage(
			Component.translatable("message.mindcontroldog.gjn.gaokao_failed")
				.withStyle(ChatFormatting.BLUE, ChatFormatting.BOLD),
			false
		);
	}

	private void setSittingAtDesk(boolean sitting) {
		this.entityData.set(DATA_SITTING, sitting);
	}

	private void syncVisualState() {
		int color = COLOR_NORMAL;
		if (this.examState == EXAM_FAILED) {
			color = COLOR_BLUE;
		} else if (this.sabotagedTonight) {
			color = COLOR_RED;
		}
		this.entityData.set(DATA_COLOR_MODE, color);
		this.entityData.set(DATA_EXAM_STATE, this.examState);
		this.entityData.set(DATA_ACTIVITY, this.activityState);
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);

		// Re-ensure attributes match examState after reloads.
		if (this.examState == EXAM_PASSED) {
			AttributeInstance healthAttr = this.getAttribute(Attributes.MAX_HEALTH);
			if (healthAttr != null && healthAttr.getBaseValue() < BASE_MAX_HEALTH * 5.0D - 0.1D) {
				healthAttr.setBaseValue(BASE_MAX_HEALTH * 5.0D);
				this.setHealth(this.getMaxHealth());
			}
			AttributeInstance attackAttr = this.getAttribute(Attributes.ATTACK_DAMAGE);
			if (attackAttr != null && attackAttr.getBaseValue() < BASE_ATTACK_DAMAGE * 5.0D - 0.1D) {
				attackAttr.setBaseValue(BASE_ATTACK_DAMAGE * 5.0D);
			}
			if (this.tickCount % 6 == 0) {
				level.sendParticles(
					ParticleTypes.HEART,
					this.getX() + (this.random.nextDouble() - 0.5D) * 0.9D,
					this.getY() + 0.6D + this.random.nextDouble() * 1.2D,
					this.getZ() + (this.random.nextDouble() - 0.5D) * 0.9D,
					1,
					0.15D,
					0.15D,
					0.15D,
					0.02D
				);
			}
			this.setSittingAtDesk(false);
			this.activityState = ACTIVITY_IDLE;
			this.syncVisualState();
			return;
		}

		if (this.examState == EXAM_FAILED) {
			if (this.tickCount % 40 == 0 || !this.hasEffect(MobEffects.WEAKNESS)) {
				this.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 400, 1, false, true));
			}
			if (this.tickCount % 12 == 0) {
				level.sendParticles(
					BLUE_SAD_DUST,
					this.getX() + (this.random.nextDouble() - 0.5D) * 0.65D,
					this.getY() + 0.7D + this.random.nextDouble() * 0.9D,
					this.getZ() + (this.random.nextDouble() - 0.5D) * 0.65D,
					2,
					0.15D,
					0.2D,
					0.15D,
					0.0D
				);
			}
			this.setSittingAtDesk(false);
			this.activityState = ACTIVITY_IDLE;
			this.syncVisualState();
			return;
		}

		// EXAM_PREPARING: update world clock & day/night transitions.
		long clockTime = level.getDefaultClockTime();
		boolean nightNow = isNightTime(level);
		if (this.lastClockTime < 0L) {
			this.lastClockTime = clockTime;
			this.wasNight = nightNow;
		} else {
			long delta = clockTime - this.lastClockTime;
			if (delta > 0L && delta <= 240000L) {
				this.elapsedClockTicks += delta;
				this.ticksWithoutMindControl += delta;
			}
			this.lastClockTime = clockTime;

			if (this.wasNight && !nightNow) {
				// Night has passed -> dawn!
				this.wasNight = false;
				this.completedNights++;
				this.dailyStudyStepsDone = 0;
				this.studyStepTimer = 0;
				this.nightWatchTicks = 0;
				this.nightEfficiencyGranted = false;
				if (this.sabotagedTonight) {
					this.sabotagedTonight = false;
					this.nightsWithoutMindControl = 0;
				} else {
					this.nightsWithoutMindControl++;
				}
				if (this.monitorPos != null && level.getBlockState(this.monitorPos).getBlock() instanceof PcMonitorBlock) {
					PcMonitorBlock.setScreenMode(level, this.monitorPos, PcMonitorBlock.ScreenMode.DESKTOP);
				}
			} else if (!this.wasNight && nightNow) {
				// Night has begun!
				this.wasNight = true;
				this.nightWatchTicks = 0;
				this.nightEfficiencyGranted = false;
				this.sabotagedTonight = false;
			} else if (delta >= 24000L && this.sabotagedTonight) {
				// Skipped across at least one full day/night cycle via /time add.
				this.sabotagedTonight = false;
			}
		}

		// Check pass / fail thresholds (3 days without Tan Zhan mind control passes directly).
		int outcome = evaluateExamOutcome(
			this.studyProgress,
			this.elapsedClockTicks,
			this.completedNights,
			this.ticksWithoutMindControl,
			this.nightsWithoutMindControl
		);
		if (outcome == EXAM_PASSED) {
			triggerGaokaoPassed(level);
			return;
		}
		if (outcome == EXAM_FAILED) {
			triggerGaokaoFailed(level);
			return;
		}

		// Auto-discover nearby monitor / exam paper if unbound or moved.
		if (--this.stationScanCooldown <= 0) {
			this.stationScanCooldown = 40;
			refreshDeskStation(level);
		}

		// Emit sabotaged angry red particles during the sabotaged night.
		if (this.sabotagedTonight) {
			if (this.tickCount % 10 == 0) {
				level.sendParticles(
					RED_RAGE_DUST,
					this.getX() + (this.random.nextDouble() - 0.5D) * 0.6D,
					this.getY() + 0.8D + this.random.nextDouble() * 0.8D,
					this.getZ() + (this.random.nextDouble() - 0.5D) * 0.6D,
					2,
					0.15D,
					0.15D,
					0.15D,
					0.0D
				);
			}
			if (this.tickCount % 30 == 0) {
				level.sendParticles(
					ParticleTypes.ANGRY_VILLAGER,
					this.getX(),
					this.getY() + 1.6D,
					this.getZ(),
					1,
					0.25D,
					0.15D,
					0.25D,
					0.0D
				);
			}
		}

		if (this.getTarget() != null) {
			this.setSittingAtDesk(false);
			if (!this.sabotagedTonight) {
				this.activityState = ACTIVITY_IDLE;
			}
		}

		this.syncVisualState();
	}

	private void refreshDeskStation(ServerLevel level) {
		boolean monitorValid = this.monitorPos != null
			&& level.isLoaded(this.monitorPos)
			&& level.getBlockState(this.monitorPos).getBlock() instanceof PcMonitorBlock;
		boolean paperValid = this.paperPos != null
			&& level.isLoaded(this.paperPos)
			&& level.getBlockState(this.paperPos).getBlock() instanceof GaokaoPaperBlock;

		if (monitorValid && paperValid && this.chairPos != null) {
			return;
		}

		BlockPos center = this.blockPosition();
		BlockPos foundMonitor = monitorValid ? this.monitorPos : null;
		BlockPos foundPaper = paperValid ? this.paperPos : null;
		BlockPos foundPc = this.pcPos;
		double bestMonitorDist = Double.MAX_VALUE;
		double bestPaperDist = Double.MAX_VALUE;

		int radius = 14;
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		for (int dy = -3; dy <= 3; dy++) {
			for (int dx = -radius; dx <= radius; dx++) {
				for (int dz = -radius; dz <= radius; dz++) {
					cursor.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
					if (!level.isLoaded(cursor)) {
						continue;
					}
					BlockState bs = level.getBlockState(cursor);
					Block block = bs.getBlock();
					double distSq = cursor.distSqr(center);
					if (foundMonitor == null && block instanceof PcMonitorBlock && distSq < bestMonitorDist) {
						bestMonitorDist = distSq;
						foundMonitor = cursor.immutable();
					} else if (foundPaper == null && block instanceof GaokaoPaperBlock && distSq < bestPaperDist) {
						bestPaperDist = distSq;
						foundPaper = cursor.immutable();
					} else if (foundPc == null && block instanceof Pc4060Block) {
						foundPc = cursor.immutable();
					}
				}
			}
		}

		this.monitorPos = foundMonitor;
		this.paperPos = foundPaper;
		this.pcPos = foundPc;

		if (foundPaper != null && level.getBlockEntity(foundPaper) instanceof GaokaoPaperBlockEntity be && be.getOwnerGjnUuid() == null) {
			be.setOwnerGjnUuid(this.getUUID());
		}

		BlockPos anchor = foundMonitor != null ? foundMonitor : foundPaper;
		if (anchor != null) {
			this.deskPos = anchor.below();
			BlockState anchorState = level.getBlockState(anchor);
			Direction front = Direction.SOUTH;
			if (anchorState.hasProperty(PcMonitorBlock.FACING)) {
				front = anchorState.getValue(PcMonitorBlock.FACING);
			} else if (anchorState.hasProperty(GaokaoPaperBlock.FACING)) {
				front = anchorState.getValue(GaokaoPaperBlock.FACING);
			}
			this.chairPos = anchor.below().relative(front);
		}
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putDouble("StudyProgress", this.studyProgress);
		output.putDouble("StudyEfficiency", this.studyEfficiency);
		output.putInt("ExamState", this.examState);
		output.putInt("ActivityState", this.activityState);
		output.putBoolean("SabotagedTonight", this.sabotagedTonight);
		output.putBoolean("NightEfficiencyGranted", this.nightEfficiencyGranted);
		output.putInt("DailyStudyStepsDone", this.dailyStudyStepsDone);
		output.putInt("StudyStepTimer", this.studyStepTimer);
		output.putInt("NightWatchTicks", this.nightWatchTicks);
		output.putLong("LastClockTime", this.lastClockTime);
		output.putLong("ElapsedClockTicks", this.elapsedClockTicks);
		output.putInt("CompletedNights", this.completedNights);
		output.putLong("TicksWithoutMindControl", this.ticksWithoutMindControl);
		output.putInt("NightsWithoutMindControl", this.nightsWithoutMindControl);
		output.putBoolean("WasNight", this.wasNight);
		output.storeNullable("ChairPos", BlockPos.CODEC, this.chairPos);
		output.storeNullable("DeskPos", BlockPos.CODEC, this.deskPos);
		output.storeNullable("MonitorPos", BlockPos.CODEC, this.monitorPos);
		output.storeNullable("PcPos", BlockPos.CODEC, this.pcPos);
		output.storeNullable("PaperPos", BlockPos.CODEC, this.paperPos);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.studyProgress = Math.max(0.0D, input.getDoubleOr("StudyProgress", 0.0D));
		this.studyEfficiency = Math.max(MIN_EFFICIENCY, input.getDoubleOr("StudyEfficiency", 1.0D));
		this.examState = input.getIntOr("ExamState", EXAM_PREPARING);
		this.activityState = input.getIntOr("ActivityState", ACTIVITY_IDLE);
		this.sabotagedTonight = input.getBooleanOr("SabotagedTonight", false);
		this.nightEfficiencyGranted = input.getBooleanOr("NightEfficiencyGranted", false);
		this.dailyStudyStepsDone = Math.clamp(input.getIntOr("DailyStudyStepsDone", 0), 0, DAILY_STUDY_STEPS);
		this.studyStepTimer = Math.max(0, input.getIntOr("StudyStepTimer", 0));
		this.nightWatchTicks = Math.max(0, input.getIntOr("NightWatchTicks", 0));
		this.lastClockTime = input.getLongOr("LastClockTime", -1L);
		this.elapsedClockTicks = Math.max(0L, input.getLongOr("ElapsedClockTicks", 0L));
		this.completedNights = Math.max(0, input.getIntOr("CompletedNights", 0));
		this.ticksWithoutMindControl = Math.max(
			0L,
			input.getLongOr("TicksWithoutMindControl", this.sabotagedTonight ? 0L : this.elapsedClockTicks)
		);
		this.nightsWithoutMindControl = Math.max(
			0,
			input.getIntOr("NightsWithoutMindControl", this.sabotagedTonight ? 0 : this.completedNights)
		);
		this.wasNight = input.getBooleanOr("WasNight", false);
		this.chairPos = input.read("ChairPos", BlockPos.CODEC).orElse(null);
		this.deskPos = input.read("DeskPos", BlockPos.CODEC).orElse(null);
		this.monitorPos = input.read("MonitorPos", BlockPos.CODEC).orElse(null);
		this.pcPos = input.read("PcPos", BlockPos.CODEC).orElse(null);
		this.paperPos = input.read("PaperPos", BlockPos.CODEC).orElse(null);
		this.syncVisualState();
	}

	/**
	 * Drives GJN's daytime desk-studying and nighttime PC-watching routine while in EXAM_PREPARING state.
	 */
	private static final class GjnDeskRoutineGoal extends Goal {
		private final GuoJianingEntity gjn;
		private int repathTicks;

		GjnDeskRoutineGoal(GuoJianingEntity gjn) {
			this.gjn = gjn;
			this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (this.gjn.examState != EXAM_PREPARING || this.gjn.getTarget() != null) {
				return false;
			}
			if (!(this.gjn.level() instanceof ServerLevel level)) {
				return false;
			}
			boolean night = isNightTime(level);
			if (night) {
				// At night, watch PC if not sabotaged and a monitor exists.
				return !this.gjn.sabotagedTonight
					&& this.gjn.monitorPos != null
					&& level.isLoaded(this.gjn.monitorPos)
					&& level.getBlockState(this.gjn.monitorPos).getBlock() instanceof PcMonitorBlock;
			}
			// Daytime: study at desk (or study in place if no desk exists nearby).
			return true;
		}

		@Override
		public boolean canContinueToUse() {
			return this.canUse();
		}

		@Override
		public void start() {
			this.repathTicks = 0;
		}

		@Override
		public void stop() {
			this.gjn.setSittingAtDesk(false);
			if (!this.gjn.sabotagedTonight) {
				this.gjn.activityState = ACTIVITY_IDLE;
			}
			this.gjn.getNavigation().stop();
			this.gjn.syncVisualState();
		}

		@Override
		public void tick() {
			if (!(this.gjn.level() instanceof ServerLevel level)) {
				return;
			}
			boolean night = isNightTime(level);
			BlockPos targetSeat = this.gjn.chairPos;
			BlockPos lookTarget = night ? this.gjn.monitorPos : (this.gjn.paperPos != null ? this.gjn.paperPos : this.gjn.deskPos);

			if (targetSeat != null) {
				Vec3 seatCenter = new Vec3(targetSeat.getX() + 0.5D, targetSeat.getY(), targetSeat.getZ() + 0.5D);
				double horizDistSq = (this.gjn.getX() - seatCenter.x) * (this.gjn.getX() - seatCenter.x)
					+ (this.gjn.getZ() - seatCenter.z) * (this.gjn.getZ() - seatCenter.z);
				double vertDist = Math.abs(this.gjn.getY() - seatCenter.y);

				if (horizDistSq > 0.9D * 0.9D || vertDist > 1.5D) {
					this.gjn.setSittingAtDesk(false);
					this.gjn.activityState = ACTIVITY_IDLE;
					if (--this.repathTicks <= 0) {
						this.repathTicks = 12;
						this.gjn.getNavigation().moveTo(seatCenter.x, seatCenter.y, seatCenter.z, 1.05D);
					}
					if (lookTarget != null) {
						this.gjn.getLookControl().setLookAt(
							lookTarget.getX() + 0.5D,
							lookTarget.getY() + 0.45D,
							lookTarget.getZ() + 0.5D
						);
					}
					return;
				}

				// Seated neatly at the desk chair!
				this.gjn.getNavigation().stop();
				this.gjn.setDeltaMovement(Vec3.ZERO);
				if (horizDistSq > 0.04D) {
					this.gjn.setPos(seatCenter.x, this.gjn.getY(), seatCenter.z);
				}
			} else {
				this.gjn.getNavigation().stop();
			}

			this.gjn.setSittingAtDesk(true);
			if (lookTarget != null) {
				double lx = lookTarget.getX() + 0.5D;
				double ly = lookTarget.getY() + 0.45D;
				double lz = lookTarget.getZ() + 0.5D;
				this.gjn.getLookControl().setLookAt(lx, ly, lz, 30.0F, 30.0F);
				float yaw = (float) (Math.atan2(lz - this.gjn.getZ(), lx - this.gjn.getX()) * (180.0D / Math.PI)) - 90.0F;
				this.gjn.setYRot(yaw);
				this.gjn.yBodyRot = yaw;
				this.gjn.yHeadRot = yaw;
			}

			if (!night) {
				// Daytime: studying at desk!
				this.gjn.activityState = ACTIVITY_STUDYING;
				if (this.gjn.monitorPos != null && level.getBlockState(this.gjn.monitorPos).getBlock() instanceof PcMonitorBlock) {
					BlockState ms = level.getBlockState(this.gjn.monitorPos);
					if (ms.getValue(PcMonitorBlock.SCREEN_MODE) == PcMonitorBlock.ScreenMode.YELLOW) {
						PcMonitorBlock.setScreenMode(level, this.gjn.monitorPos, PcMonitorBlock.ScreenMode.DESKTOP);
					}
				}
				if (this.gjn.dailyStudyStepsDone < DAILY_STUDY_STEPS) {
					this.gjn.studyStepTimer++;
					if (this.gjn.studyStepTimer >= STUDY_STEP_TICKS) {
						this.gjn.studyStepTimer = 0;
						this.gjn.dailyStudyStepsDone++;
						double stepGain = (1.0D / DAILY_STUDY_STEPS) * this.gjn.studyEfficiency;
						this.gjn.studyProgress = round3(this.gjn.studyProgress + stepGain);
						BlockPos pPos = this.gjn.paperPos != null ? this.gjn.paperPos : this.gjn.blockPosition().above();
						level.sendParticles(
							ParticleTypes.ENCHANT,
							pPos.getX() + 0.5D,
							pPos.getY() + 0.45D,
							pPos.getZ() + 0.5D,
							4,
							0.25D,
							0.25D,
							0.25D,
							0.1D
						);
						if (this.gjn.studyProgress >= PASS_THRESHOLD - 1.0E-6D) {
							this.gjn.triggerGaokaoPassed(level);
						}
					}
				}
			} else {
				// Nighttime: turn on PC & monitor to watch yellow screen!
				this.gjn.activityState = ACTIVITY_WATCHING_NSFW;
				if (this.gjn.pcPos != null && level.getBlockState(this.gjn.pcPos).getBlock() instanceof Pc4060Block) {
					BlockState pcState = level.getBlockState(this.gjn.pcPos);
					if (!pcState.getValue(Pc4060Block.POWERED)) {
						level.setBlock(this.gjn.pcPos, pcState.setValue(Pc4060Block.POWERED, true), Block.UPDATE_ALL);
					}
				}
				if (this.gjn.monitorPos != null && level.getBlockState(this.gjn.monitorPos).getBlock() instanceof PcMonitorBlock) {
					PcMonitorBlock.setScreenMode(level, this.gjn.monitorPos, PcMonitorBlock.ScreenMode.YELLOW);
				}
				this.gjn.nightWatchTicks++;
				if (!this.gjn.nightEfficiencyGranted && this.gjn.nightWatchTicks >= NIGHT_WATCH_REQUIRED_TICKS) {
					this.gjn.nightEfficiencyGranted = true;
					this.gjn.studyEfficiency = round3(this.gjn.studyEfficiency + 0.1D);
					level.sendParticles(
						ParticleTypes.HAPPY_VILLAGER,
						this.gjn.getX(),
						this.gjn.getY() + 1.5D,
						this.gjn.getZ(),
						5,
						0.3D,
						0.25D,
						0.3D,
						0.02D
					);
				}
			}
		}
	}
}
