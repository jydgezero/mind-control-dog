package com.mindcontroldog.entity;

import com.mindcontroldog.registry.ModItems;
import com.mindcontroldog.registry.ModSounds;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Entity "异鼠" (Yi Shu — Grin Marmot):
 * - 30 HP, 7 armor, 3 attack damage, fast melee attack speed (10 ticks interval = 2.0/s).
 * - Movement speed 0.375 (~1.25x vanilla player movement speed).
 * - Uses GrinMarmot 3D model and animations (drink, talk, point, dance, sit) as idle animations.
 * - Within 25 blocks of a player (who does not hold Haha Coin or carry Humanity), attempts to
 *   steal 3 random items (including worn armor), prioritizing Haha Coin and stealing ALL Haha Coins
 *   at once, plays custom audio, and flees until > 60 blocks away. Once > 60 blocks away, stops
 *   until that player comes within 8 blocks again, then resumes fleeing.
 * - If a player holds Haha Coin in hand, eagerly approaches without stealing.
 * - Right-clicking with Haha Coin trades 64 Haha Coins for 1 Humanity ("人性") and plays custom audio.
 * - Players carrying Humanity are never robbed; Yi Shu actively defends them against mobs that attack them.
 */
public class YiShuEntity extends PathfinderMob {
	public static final double STEAL_DETECT_RANGE = 25.0D;
	public static final double FLEE_SAFE_DISTANCE = 60.0D;
	public static final double FLEE_RESUME_DISTANCE = 8.0D;
	public static final double PROTECT_RANGE = 28.0D;
	public static final int STEAL_ITEM_COUNT = 1;
	public static final int TRADE_COIN_COST = 64;
	public static final int FAST_ATTACK_INTERVAL = 10;

	public static final String[] IDLE_CLIPS = { "", "drink", "talk", "point", "dance", "sit" };
	private static final int[] IDLE_CLIP_TICKS = { 0, 128, 104, 104, 223, 64 };
	private static final EquipmentSlot[] ARMOR_SLOTS = {
		EquipmentSlot.HEAD,
		EquipmentSlot.CHEST,
		EquipmentSlot.LEGS,
		EquipmentSlot.FEET
	};

	private static final EntityDataAccessor<Integer> SHOW_CLIP =
		SynchedEntityData.defineId(YiShuEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Long> SHOW_START =
		SynchedEntityData.defineId(YiShuEntity.class, EntityDataSerializers.LONG);

	private final List<ItemStack> stolenItems = new ArrayList<>();
	@Nullable
	private UUID robbedPlayerUuid;
	private boolean hasStolen;
	private boolean waitingAfterEscape;
	private int stealCooldownTicks;
	private int nextShowTick = 40;
	private int lastShowIndex;
	private int forcedShowIndex;

	public YiShuEntity(EntityType<? extends YiShuEntity> entityType, Level level) {
		super(entityType, level);
		this.nextShowTick += this.random.nextInt(40);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
			.add(Attributes.MAX_HEALTH, 30.0D)
			.add(Attributes.ARMOR, 7.0D)
			.add(Attributes.ATTACK_DAMAGE, 3.0D)
			.add(Attributes.MOVEMENT_SPEED, 0.375D)
			.add(Attributes.FOLLOW_RANGE, 64.0D);
	}

	public static boolean canSpawnHere(
		EntityType<YiShuEntity> entityType,
		ServerLevelAccessor level,
		EntitySpawnReason reason,
		BlockPos pos,
		RandomSource random
	) {
		return level.getBlockState(pos.below()).isSolid()
			&& level.getFluidState(pos).isEmpty();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(SHOW_CLIP, 0);
		builder.define(SHOW_START, 0L);
	}

	public int getShowClipIndex() {
		return this.entityData.get(SHOW_CLIP);
	}

	@Nullable
	public String getShowClipName() {
		int idx = this.getShowClipIndex();
		return (idx > 0 && idx < IDLE_CLIPS.length) ? IDLE_CLIPS[idx] : null;
	}

	public long getShowElapsedTicks() {
		return Math.max(0L, this.level().getGameTime() - this.entityData.get(SHOW_START));
	}

	public void endShow() {
		this.forcedShowIndex = 0;
		if (this.getShowClipIndex() == 0) {
			return;
		}
		this.entityData.set(SHOW_CLIP, 0);
		this.nextShowTick = this.tickCount + 50 + this.random.nextInt(70);
	}

	public void triggerCelebrateShow() {
		this.forcedShowIndex = this.random.nextBoolean() ? 1 : 4; // drink or dance
		this.nextShowTick = this.tickCount;
		this.getNavigation().stop();
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new YiShuMeleeAttackGoal(this, 1.15D, true, FAST_ATTACK_INTERVAL));
		this.goalSelector.addGoal(2, new ApproachHahaCoinGoal(this, 1.05D));
		this.goalSelector.addGoal(3, new YiShuStealAndFleeGoal(this, 1.15D, 1.25D));
		this.goalSelector.addGoal(4, new IdleShowGoal(this));
		this.goalSelector.addGoal(5, new YiShuStrollGoal(this, 0.72D));
		this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0F));
		this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

		this.targetSelector.addGoal(1, new DefendHumanityHolderTargetGoal(this));
		this.targetSelector.addGoal(2, new YiShuHurtByTargetGoal(this));
	}

	public static boolean hasHumanity(Player player) {
		return countItem(player, ModItems.HUMANITY) > 0;
	}

	public static boolean isHoldingHahaCoin(Player player) {
		return player.getMainHandItem().is(ModItems.HAHA_COIN)
			|| player.getOffhandItem().is(ModItems.HAHA_COIN);
	}

	public static int countItem(Player player, Item item) {
		int total = 0;
		Inventory inv = player.getInventory();
		int limit = Math.min(Inventory.INVENTORY_SIZE, inv.getContainerSize());
		for (int i = 0; i < limit; i++) {
			ItemStack stack = inv.getItem(i);
			if (stack.is(item)) {
				total += stack.getCount();
			}
		}
		ItemStack offhand = player.getOffhandItem();
		if (offhand.is(item)) {
			total += offhand.getCount();
		}
		for (EquipmentSlot slot : ARMOR_SLOTS) {
			ItemStack armor = player.getItemBySlot(slot);
			if (armor.is(item)) {
				total += armor.getCount();
			}
		}
		return total;
	}

	private static int removeItems(Player player, Item item, int amount) {
		int removed = 0;
		Inventory inv = player.getInventory();
		int limit = Math.min(Inventory.INVENTORY_SIZE, inv.getContainerSize());
		for (int i = 0; i < limit && removed < amount; i++) {
			ItemStack stack = inv.getItem(i);
			if (stack.is(item)) {
				int take = Math.min(amount - removed, stack.getCount());
				removed += inv.removeItem(i, take).getCount();
			}
		}
		if (removed < amount && player.getOffhandItem().is(item)) {
			int take = Math.min(amount - removed, player.getOffhandItem().getCount());
			removed += player.getOffhandItem().split(take).getCount();
		}
		return removed;
	}

	public static boolean hasStealableItem(Player player) {
		Inventory inv = player.getInventory();
		int limit = Math.min(Inventory.INVENTORY_SIZE, inv.getContainerSize());
		for (int i = 0; i < limit; i++) {
			ItemStack stack = inv.getItem(i);
			if (!stack.isEmpty() && !stack.is(ModItems.HUMANITY)) {
				return true;
			}
		}
		ItemStack offhand = player.getOffhandItem();
		if (!offhand.isEmpty() && !offhand.is(ModItems.HUMANITY)) {
			return true;
		}
		for (EquipmentSlot slot : ARMOR_SLOTS) {
			ItemStack armor = player.getItemBySlot(slot);
			if (!armor.isEmpty() && !armor.is(ModItems.HUMANITY)) {
				return true;
			}
		}
		return false;
	}

	@Nullable
	public Player getRobbedPlayer() {
		if (this.robbedPlayerUuid == null) {
			return null;
		}
		if (this.level() instanceof ServerLevel serverLevel) {
			Entity entity = serverLevel.getEntity(this.robbedPlayerUuid);
			if (entity instanceof Player player) {
				return player;
			}
		}
		return null;
	}

	public boolean isActivelyFleeing() {
		Player victim = this.getRobbedPlayer();
		return victim != null
			&& victim.isAlive()
			&& !victim.isSpectator()
			&& !hasHumanity(victim)
			&& !isHoldingHahaCoin(victim)
			&& !this.waitingAfterEscape;
	}

	public boolean hasStolen() {
		return this.hasStolen || !this.stolenItems.isEmpty();
	}

	public boolean isWaitingAfterEscape() {
		return this.waitingAfterEscape && this.robbedPlayerUuid != null;
	}

	public void clearRobbedState() {
		this.robbedPlayerUuid = null;
		this.waitingAfterEscape = false;
	}

	/**
	 * Steals at most 1 item from the player (including worn armor).
	 * Prioritizes Haha Coins and steals ALL Haha Coins in one go.
	 */
	public boolean stealItemsFrom(ServerLevel level, Player player) {
		if (this.hasStolen() || hasHumanity(player) || isHoldingHahaCoin(player)) {
			return false;
		}

		Inventory inv = player.getInventory();
		int limit = Math.min(Inventory.INVENTORY_SIZE, inv.getContainerSize());
		List<ItemStack> newlyStolen = new ArrayList<>();
		int stealsUsed = 0;

		// 1. Priority: steal ALL Haha Coins at once across main inventory, offhand, and equipment.
		int totalCoinsStolen = 0;
		for (int i = 0; i < limit; i++) {
			ItemStack stack = inv.getItem(i);
			if (stack.is(ModItems.HAHA_COIN)) {
				ItemStack taken = inv.removeItemNoUpdate(i);
				if (!taken.isEmpty()) {
					totalCoinsStolen += taken.getCount();
					this.stolenItems.add(taken.copy());
				}
			}
		}
		if (player.getOffhandItem().is(ModItems.HAHA_COIN)) {
			ItemStack taken = player.getOffhandItem().copy();
			player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
			if (!taken.isEmpty()) {
				totalCoinsStolen += taken.getCount();
				this.stolenItems.add(taken);
			}
		}
		for (EquipmentSlot slot : ARMOR_SLOTS) {
			if (player.getItemBySlot(slot).is(ModItems.HAHA_COIN)) {
				ItemStack taken = player.getItemBySlot(slot).copy();
				player.setItemSlot(slot, ItemStack.EMPTY);
				if (!taken.isEmpty()) {
					totalCoinsStolen += taken.getCount();
					this.stolenItems.add(taken);
				}
			}
		}
		if (totalCoinsStolen > 0) {
			newlyStolen.add(new ItemStack(ModItems.HAHA_COIN, totalCoinsStolen));
			stealsUsed++;
		}

		// 2. Steal remaining random items (up to 3 total picks, including worn armor).
		while (stealsUsed < STEAL_ITEM_COUNT) {
			List<SlotRef> candidates = new ArrayList<>();
			for (int i = 0; i < limit; i++) {
				ItemStack stack = inv.getItem(i);
				if (!stack.isEmpty() && !stack.is(ModItems.HUMANITY)) {
					candidates.add(SlotRef.main(i));
				}
			}
			ItemStack offhand = player.getOffhandItem();
			if (!offhand.isEmpty() && !offhand.is(ModItems.HUMANITY)) {
				candidates.add(SlotRef.equip(EquipmentSlot.OFFHAND));
			}
			for (EquipmentSlot slot : ARMOR_SLOTS) {
				ItemStack armor = player.getItemBySlot(slot);
				if (!armor.isEmpty() && !armor.is(ModItems.HUMANITY)) {
					candidates.add(SlotRef.equip(slot));
				}
			}
			if (candidates.isEmpty()) {
				break;
			}

			SlotRef pick = candidates.get(this.random.nextInt(candidates.size()));
			ItemStack taken;
			if (pick.equipSlot != null) {
				if (pick.equipSlot == EquipmentSlot.OFFHAND) {
					taken = player.getOffhandItem().split(1);
				} else {
					taken = player.getItemBySlot(pick.equipSlot).copy();
					player.setItemSlot(pick.equipSlot, ItemStack.EMPTY);
				}
			} else {
				taken = inv.removeItem(pick.invIndex, 1);
			}

			if (!taken.isEmpty()) {
				this.stolenItems.add(taken.copy());
				newlyStolen.add(taken.copy());
				stealsUsed++;
			} else {
				break;
			}
		}

		if (newlyStolen.isEmpty()) {
			return false;
		}
		if (newlyStolen.stream().anyMatch(stack -> stack.is(com.mindcontroldog.bistro.Bistro.LENS))) {
			player.sendSystemMessage(Component.translatable("lens.mindcontroldog.mouse"));
			this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
				net.minecraft.world.effect.MobEffects.SPEED, 67 * 20));
		}

		player.inventoryMenu.broadcastChanges();
		this.hasStolen = true;
		this.robbedPlayerUuid = player.getUUID();
		this.waitingAfterEscape = false;
		this.setTarget(null);
		this.setLastHurtByMob(null);
		this.endShow();

		level.playSound(
			null,
			this.getX(),
			this.getY(),
			this.getZ(),
			ModSounds.YI_SHU_LAUGH,
			SoundSource.HOSTILE,
			1.15F,
			1.0F
		);
		level.sendParticles(
			ParticleTypes.CRIT,
			player.getX(),
			player.getY() + 1.0D,
			player.getZ(),
			12,
			0.4D,
			0.4D,
			0.4D,
			0.06D
		);

		StringBuilder summary = new StringBuilder();
		for (int i = 0; i < newlyStolen.size(); i++) {
			if (i > 0) {
				summary.append("、");
			}
			ItemStack s = newlyStolen.get(i);
			summary.append(s.getHoverName().getString());
			if (s.getCount() > 1) {
				summary.append("×").append(s.getCount());
			}
		}
		player.sendSystemMessage(
			Component.translatable("message.mindcontroldog.yi_shu.stole", summary.toString())
				.withStyle(ChatFormatting.GOLD)
		);
		return true;
	}

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (!held.is(ModItems.HAHA_COIN)) {
			return super.mobInteract(player, hand);
		}
		if (this.level() instanceof ServerLevel serverLevel) {
			int totalCoins = countItem(player, ModItems.HAHA_COIN);
			if (totalCoins < TRADE_COIN_COST) {
				player.sendSystemMessage(
					Component.translatable(
						"message.mindcontroldog.yi_shu.trade_need",
						TRADE_COIN_COST,
						totalCoins,
						TRADE_COIN_COST
					).withStyle(ChatFormatting.YELLOW)
				);
				return InteractionResult.SUCCESS;
			}

			removeItems(player, ModItems.HAHA_COIN, TRADE_COIN_COST);
			ItemStack humanity = new ItemStack(ModItems.HUMANITY);
			if (!player.getInventory().add(humanity)) {
				player.spawnAtLocation(serverLevel, humanity);
			}
			player.inventoryMenu.broadcastChanges();

			if (player.getUUID().equals(this.robbedPlayerUuid)) {
				this.clearRobbedState();
			}
			this.setTarget(null);
			this.triggerCelebrateShow();

			serverLevel.playSound(
				null,
				this.getX(),
				this.getY(),
				this.getZ(),
				ModSounds.YI_SHU_LAUGH,
				SoundSource.NEUTRAL,
				1.15F,
				1.0F
			);
			serverLevel.sendParticles(
				ParticleTypes.HAPPY_VILLAGER,
				this.getX(),
				this.getY() + 1.0D,
				this.getZ(),
				12,
				0.45D,
				0.45D,
				0.45D,
				0.04D
			);
			serverLevel.sendParticles(
				ParticleTypes.HEART,
				this.getX(),
				this.getY() + 1.35D,
				this.getZ(),
				4,
				0.3D,
				0.25D,
				0.3D,
				0.02D
			);
			player.sendSystemMessage(
				Component.translatable("message.mindcontroldog.yi_shu.trade_success")
					.withStyle(ChatFormatting.AQUA)
			);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void setTarget(@Nullable LivingEntity target) {
		if (target instanceof Player p && hasHumanity(p) && this.getLastHurtByMob() != p) {
			return;
		}
		super.setTarget(target);
		if (target != null) {
			this.endShow();
		}
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (this.stealCooldownTicks > 0) {
			this.stealCooldownTicks--;
		}
		if (this.robbedPlayerUuid != null) {
			Player victim = this.getRobbedPlayer();
			if (victim == null || !victim.isAlive() || victim.isSpectator() || hasHumanity(victim)) {
				this.clearRobbedState();
			}
		}
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource damageSource, boolean recentlyHit) {
		super.dropCustomDeathLoot(level, damageSource, recentlyHit);
		for (ItemStack stolen : this.stolenItems) {
			if (!stolen.isEmpty()) {
				this.spawnAtLocation(level, stolen.copy());
			}
		}
		this.stolenItems.clear();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && this.hasStolen()) {
			this.setLastHurtByMob(null);
			if (source.getEntity() instanceof Player p && p.getUUID().equals(this.robbedPlayerUuid)) {
				this.waitingAfterEscape = false;
				this.endShow();
			}
		}
		return hurt;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.storeNullable("RobbedPlayer", UUIDUtil.CODEC, this.robbedPlayerUuid);
		output.putBoolean("HasStolen", this.hasStolen);
		output.putBoolean("WaitingAfterEscape", this.waitingAfterEscape);
		output.putInt("StealCooldown", this.stealCooldownTicks);
		if (!this.stolenItems.isEmpty()) {
			ValueOutput.TypedOutputList<ItemStack> list = output.list("StolenItems", ItemStack.CODEC);
			for (ItemStack stack : this.stolenItems) {
				if (!stack.isEmpty()) {
					list.add(stack);
				}
			}
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.robbedPlayerUuid = input.read("RobbedPlayer", UUIDUtil.CODEC).orElse(null);
		this.hasStolen = input.getBooleanOr("HasStolen", false);
		this.waitingAfterEscape = input.getBooleanOr("WaitingAfterEscape", false);
		this.stealCooldownTicks = input.getIntOr("StealCooldown", 0);
		this.stolenItems.clear();
		for (ItemStack stack : input.listOrEmpty("StolenItems", ItemStack.CODEC)) {
			if (!stack.isEmpty()) {
				this.stolenItems.add(stack);
			}
		}
		if (!this.stolenItems.isEmpty()) {
			this.hasStolen = true;
		}
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return false;
	}

	private record SlotRef(int invIndex, @Nullable EquipmentSlot equipSlot) {
		static SlotRef main(int index) {
			return new SlotRef(index, null);
		}

		static SlotRef equip(EquipmentSlot slot) {
			return new SlotRef(-1, slot);
		}
	}

	private static final class YiShuMeleeAttackGoal extends MeleeAttackGoal {
		private final YiShuEntity yiShu;

		YiShuMeleeAttackGoal(YiShuEntity yiShu, double speed, boolean followEvenIfNotSeen, int attackInterval) {
			super(yiShu, speed, followEvenIfNotSeen, attackInterval);
			this.yiShu = yiShu;
		}

		@Override
		public boolean canUse() {
			return !this.yiShu.isActivelyFleeing() && super.canUse();
		}

		@Override
		public boolean canContinueToUse() {
			return !this.yiShu.isActivelyFleeing() && super.canContinueToUse();
		}
	}

	private static final class ApproachHahaCoinGoal extends Goal {
		private static final double RANGE_SQ = STEAL_DETECT_RANGE * STEAL_DETECT_RANGE;
		private static final double STOP_DIST_SQ = 2.6D * 2.6D;

		private final YiShuEntity yiShu;
		private final double speed;
		@Nullable
		private Player coinHolder;
		private int repathTicks;

		ApproachHahaCoinGoal(YiShuEntity yiShu, double speed) {
			this.yiShu = yiShu;
			this.speed = speed;
			this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (this.yiShu.getTarget() != null) {
				return false;
			}
			Player nearest = findCoinHolder();
			if (nearest == null) {
				return false;
			}
			this.coinHolder = nearest;
			return true;
		}

		@Override
		public boolean canContinueToUse() {
			return this.yiShu.getTarget() == null
				&& this.coinHolder != null
				&& isValidCoinHolder(this.coinHolder);
		}

		@Override
		public void start() {
			this.repathTicks = 0;
			this.yiShu.endShow();
		}

		@Override
		public void stop() {
			this.coinHolder = null;
			this.yiShu.getNavigation().stop();
		}

		@Override
		public void tick() {
			if (this.coinHolder == null) {
				return;
			}
			this.yiShu.getLookControl().setLookAt(this.coinHolder, 30.0F, (float) this.yiShu.getMaxHeadXRot());
			if (this.yiShu.distanceToSqr(this.coinHolder) <= STOP_DIST_SQ) {
				this.yiShu.getNavigation().stop();
				return;
			}
			if (--this.repathTicks <= 0) {
				this.repathTicks = 6;
				this.yiShu.getNavigation().moveTo(this.coinHolder, this.speed);
			}
		}

		private boolean isValidCoinHolder(Player player) {
			return player.isAlive()
				&& !player.isSpectator()
				&& player.level() == this.yiShu.level()
				&& isHoldingHahaCoin(player)
				&& this.yiShu.distanceToSqr(player) <= RANGE_SQ;
		}

		@Nullable
		private Player findCoinHolder() {
			Player best = null;
			double bestDist = RANGE_SQ;
			for (Player player : this.yiShu.level().players()) {
				if (!isValidCoinHolder(player)) {
					continue;
				}
				double d = this.yiShu.distanceToSqr(player);
				if (d <= bestDist) {
					bestDist = d;
					best = player;
				}
			}
			return best;
		}
	}

	private static final class YiShuStealAndFleeGoal extends Goal {
		private static final double STEAL_REACH_SQ = 2.5D * 2.5D;
		private static final double DETECT_RANGE_SQ = STEAL_DETECT_RANGE * STEAL_DETECT_RANGE;
		private static final double SAFE_DIST_SQ = FLEE_SAFE_DISTANCE * FLEE_SAFE_DISTANCE;
		private static final double RESUME_DIST_SQ = FLEE_RESUME_DISTANCE * FLEE_RESUME_DISTANCE;

		private final YiShuEntity yiShu;
		private final double approachSpeed;
		private final double fleeSpeed;
		@Nullable
		private Player approachTarget;
		private int repathTicks;

		YiShuStealAndFleeGoal(YiShuEntity yiShu, double approachSpeed, double fleeSpeed) {
			this.yiShu = yiShu;
			this.approachSpeed = approachSpeed;
			this.fleeSpeed = fleeSpeed;
			this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (this.yiShu.getTarget() != null) {
				return false;
			}
			Player victim = this.yiShu.getRobbedPlayer();
			if (victim != null) {
				if (!victim.isAlive() || victim.isSpectator() || hasHumanity(victim)) {
					this.yiShu.clearRobbedState();
				} else if (isHoldingHahaCoin(victim)) {
					return false;
				} else {
					double distSq = this.yiShu.distanceToSqr(victim);
					if (this.yiShu.waitingAfterEscape) {
						if (distSq <= RESUME_DIST_SQ) {
							this.yiShu.waitingAfterEscape = false;
							return true;
						}
						return false;
					}
					if (distSq > SAFE_DIST_SQ) {
						this.yiShu.waitingAfterEscape = true;
						return false;
					}
					return true;
				}
			}

			if (this.yiShu.hasStolen() || this.yiShu.stealCooldownTicks > 0) {
				return false;
			}
			Player target = findNearestStealablePlayer();
			if (target == null) {
				return false;
			}
			this.approachTarget = target;
			return true;
		}

		@Override
		public boolean canContinueToUse() {
			if (this.yiShu.getTarget() != null) {
				return false;
			}
			Player victim = this.yiShu.getRobbedPlayer();
			if (victim != null) {
				if (!victim.isAlive() || victim.isSpectator() || hasHumanity(victim)) {
					this.yiShu.clearRobbedState();
					return false;
				}
				if (isHoldingHahaCoin(victim)) {
					return false;
				}
				double distSq = this.yiShu.distanceToSqr(victim);
				if (distSq > SAFE_DIST_SQ) {
					this.yiShu.waitingAfterEscape = true;
					return false;
				}
				return !this.yiShu.waitingAfterEscape;
			}
			return this.approachTarget != null && isStealablePlayer(this.approachTarget);
		}

		@Override
		public void start() {
			this.repathTicks = 0;
			this.yiShu.endShow();
		}

		@Override
		public void stop() {
			this.approachTarget = null;
			this.yiShu.getNavigation().stop();
		}

		@Override
		public void tick() {
			Player victim = this.yiShu.getRobbedPlayer();
			if (victim != null && !this.yiShu.waitingAfterEscape) {
				tickFlee(victim);
				return;
			}
			if (this.approachTarget != null) {
				tickApproach(this.approachTarget);
			}
		}

		private void tickApproach(Player player) {
			if (!isStealablePlayer(player)) {
				this.approachTarget = null;
				return;
			}
			this.yiShu.getLookControl().setLookAt(player, 25.0F, (float) this.yiShu.getMaxHeadXRot());
			if (this.yiShu.distanceToSqr(player) <= STEAL_REACH_SQ) {
				this.yiShu.getNavigation().stop();
				if (this.yiShu.level() instanceof ServerLevel serverLevel
					&& this.yiShu.stealItemsFrom(serverLevel, player)) {
					this.approachTarget = null;
					this.repathTicks = 0;
				} else {
					this.approachTarget = null;
					this.yiShu.stealCooldownTicks = 40;
				}
				return;
			}
			if (--this.repathTicks <= 0) {
				this.repathTicks = 5;
				this.yiShu.getNavigation().moveTo(player, this.approachSpeed);
			}
		}

		private void tickFlee(Player victim) {
			if (this.yiShu.distanceToSqr(victim) > SAFE_DIST_SQ) {
				this.yiShu.waitingAfterEscape = true;
				this.yiShu.getNavigation().stop();
				return;
			}
			if (--this.repathTicks <= 0 || this.yiShu.getNavigation().isDone()) {
				this.repathTicks = 6;
				Vec3 away = DefaultRandomPos.getPosAway(this.yiShu, 20, 7, victim.position());
				if (away == null) {
					away = DefaultRandomPos.getPosAway(this.yiShu, 14, 6, victim.position());
				}
				if (away == null) {
					away = DefaultRandomPos.getPosAway(this.yiShu, 8, 4, victim.position());
				}
				if (away == null) {
					Vec3 dir = this.yiShu.position().subtract(victim.position());
					double horizLen = Math.hypot(dir.x, dir.z);
					if (horizLen > 0.001D) {
						away = new Vec3(
							this.yiShu.getX() + (dir.x / horizLen) * 12.0D,
							this.yiShu.getY(),
							this.yiShu.getZ() + (dir.z / horizLen) * 12.0D
						);
					}
				}
				if (away != null) {
					this.yiShu.getNavigation().moveTo(away.x, away.y, away.z, this.fleeSpeed);
				}
			}
		}

		private boolean isStealablePlayer(Player player) {
			return player.isAlive()
				&& !player.isCreative()
				&& !player.isSpectator()
				&& player.level() == this.yiShu.level()
				&& !hasHumanity(player)
				&& !isHoldingHahaCoin(player)
				&& this.yiShu.distanceToSqr(player) <= DETECT_RANGE_SQ
				&& hasStealableItem(player);
		}

		@Nullable
		private Player findNearestStealablePlayer() {
			Player best = null;
			double bestDist = DETECT_RANGE_SQ;
			for (Player player : this.yiShu.level().players()) {
				if (!isStealablePlayer(player)) {
					continue;
				}
				double d = this.yiShu.distanceToSqr(player);
				if (d <= bestDist) {
					bestDist = d;
					best = player;
				}
			}
			return best;
		}
	}

	private static final class IdleShowGoal extends Goal {
		private final YiShuEntity yiShu;

		IdleShowGoal(YiShuEntity yiShu) {
			this.yiShu = yiShu;
			this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (this.yiShu.getTarget() != null
				|| this.yiShu.isActivelyFleeing()
				|| !this.yiShu.onGround()
				|| this.yiShu.isInWater()) {
				return false;
			}
			return this.yiShu.forcedShowIndex > 0
				|| this.yiShu.tickCount >= this.yiShu.nextShowTick;
		}

		@Override
		public boolean canContinueToUse() {
			int cur = this.yiShu.getShowClipIndex();
			if (cur <= 0 || cur >= IDLE_CLIP_TICKS.length) {
				return false;
			}
			if (this.yiShu.getShowElapsedTicks() >= IDLE_CLIP_TICKS[cur]) {
				return false;
			}
			if (!this.yiShu.isAlive()
				|| this.yiShu.getTarget() != null
				|| this.yiShu.isActivelyFleeing()
				|| !this.yiShu.onGround()
				|| this.yiShu.isInWater()) {
				return false;
			}
			// Interrupt idle show if the robbed player closes back within 8 blocks.
			Player victim = this.yiShu.getRobbedPlayer();
			if (victim != null
				&& this.yiShu.waitingAfterEscape
				&& this.yiShu.distanceToSqr(victim) <= FLEE_RESUME_DISTANCE * FLEE_RESUME_DISTANCE) {
				return false;
			}
			return true;
		}

		@Override
		public void start() {
			this.yiShu.getNavigation().stop();
			int pick;
			if (this.yiShu.forcedShowIndex > 0) {
				pick = this.yiShu.forcedShowIndex;
				this.yiShu.forcedShowIndex = 0;
			} else {
				do {
					pick = 1 + this.yiShu.random.nextInt(IDLE_CLIPS.length - 1);
				} while (pick == this.yiShu.lastShowIndex);
			}
			this.yiShu.lastShowIndex = pick;
			this.yiShu.entityData.set(SHOW_START, this.yiShu.level().getGameTime());
			this.yiShu.entityData.set(SHOW_CLIP, pick);
		}

		@Override
		public void stop() {
			this.yiShu.endShow();
		}
	}

	private static final class YiShuStrollGoal extends WaterAvoidingRandomStrollGoal {
		private final YiShuEntity yiShu;

		YiShuStrollGoal(YiShuEntity yiShu, double speed) {
			super(yiShu, speed);
			this.yiShu = yiShu;
		}

		@Override
		public boolean canUse() {
			// Stay stopped after escaping >60 blocks from a robbed player until they approach within 8 blocks.
			return !this.yiShu.isWaitingAfterEscape() && super.canUse();
		}

		@Override
		public boolean canContinueToUse() {
			return !this.yiShu.isWaitingAfterEscape() && super.canContinueToUse();
		}
	}

	private static final class DefendHumanityHolderTargetGoal extends TargetGoal {
		private final YiShuEntity yiShu;
		@Nullable
		private LivingEntity defenderTarget;

		DefendHumanityHolderTargetGoal(YiShuEntity yiShu) {
			super(yiShu, false);
			this.yiShu = yiShu;
		}

		@Override
		public boolean canUse() {
			if (this.yiShu.isActivelyFleeing()) {
				return false;
			}
			LivingEntity threat = findThreatToHumanityHolder();
			if (threat == null) {
				return false;
			}
			this.defenderTarget = threat;
			return true;
		}

		@Override
		public void start() {
			this.yiShu.setTarget(this.defenderTarget);
			super.start();
		}

		@Nullable
		private LivingEntity findThreatToHumanityHolder() {
			if (!(this.yiShu.level() instanceof ServerLevel serverLevel)) {
				return null;
			}
			double rangeSq = PROTECT_RANGE * PROTECT_RANGE;
			List<Player> protectedPlayers = new ArrayList<>();
			for (Player player : serverLevel.players()) {
				if (player.isAlive()
					&& !player.isSpectator()
					&& hasHumanity(player)
					&& this.yiShu.distanceToSqr(player) <= rangeSq) {
					protectedPlayers.add(player);
				}
			}
			if (protectedPlayers.isEmpty()) {
				return null;
			}

			LivingEntity best = null;
			double bestDist = rangeSq;
			for (LivingEntity candidate : serverLevel.getEntitiesOfClass(
				LivingEntity.class,
				this.yiShu.getBoundingBox().inflate(PROTECT_RANGE, 12.0D, PROTECT_RANGE)
			)) {
				if (candidate == this.yiShu
					|| candidate instanceof YiShuEntity
					|| !candidate.isAlive()
					|| (candidate instanceof Player p && (p.isCreative() || p.isSpectator() || hasHumanity(p)))
					|| !this.yiShu.canAttack(candidate)) {
					continue;
				}
				boolean attackingHolder = false;
				for (Player holder : protectedPlayers) {
					if ((candidate == holder.getLastHurtByMob()
							&& holder.tickCount - holder.getLastHurtByMobTimestamp() < 200)
						|| (candidate instanceof Mob m && m.getTarget() == holder)) {
						attackingHolder = true;
						break;
					}
				}
				if (!attackingHolder) {
					continue;
				}
				double d = this.yiShu.distanceToSqr(candidate);
				if (d < bestDist) {
					bestDist = d;
					best = candidate;
				}
			}
			return best;
		}
	}

	private static final class YiShuHurtByTargetGoal extends HurtByTargetGoal {
		private final YiShuEntity yiShu;

		YiShuHurtByTargetGoal(YiShuEntity yiShu) {
			super(yiShu);
			this.yiShu = yiShu;
		}

		@Override
		public boolean canUse() {
			return !this.yiShu.hasStolen() && !this.yiShu.isActivelyFleeing() && super.canUse();
		}

		@Override
		public boolean canContinueToUse() {
			return !this.yiShu.hasStolen() && !this.yiShu.isActivelyFleeing() && super.canContinueToUse();
		}
	}
}
