package com.mindcontroldog.bistro;

import com.mindcontroldog.MindControlDogMod;
import com.mindcontroldog.registry.ModItems;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

public final class Bistro implements ModInitializer {
	static final Map<String, Item> items = new LinkedHashMap<>();
	static final Map<String, EntityType<Actor>> actors = new LinkedHashMap<>();

	public static final EntityType<Actor> YANG = actor("yang_yujie", 40.0D, 9.0D, 0.3D, 0.62F, 1.86F);
	public static final EntityType<Actor> CHEF = actor("chef_67", 20.0D, 10.0D, 0.28D, 0.93F, 1.99F);
	public static final EntityType<Actor> GUARD = actor("wang_guard", 30.0D, 5.0D, 0.3D, 0.72F, 1.94F);
	public static final EntityType<Actor> DOG = actor("poodle", 40.0D, 7.0D, 0.45D, 0.74F, 1.16F);
	public static final EntityType<Actor> BOSS = actor("ming_mao", 200.0D, 10.0D, 0.3D, 0.78F, 2.2F);

	public static final EntityType<Clown67Entity> CLOWN = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		MindControlDogMod.id("clown_67"),
		FabricEntityType.Builder.createMob(
			Clown67Entity::new,
			MobCategory.CREATURE,
			mob -> mob.defaultAttributes(Clown67Entity::createAttributes)
				.spawnPlacement(
					SpawnPlacementTypes.ON_GROUND,
					Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
					(t, level, reason, pos, rng) -> level.getBlockState(pos.below()).isSolid()
						&& level.getFluidState(pos).isEmpty()
				)
		)
			.sized(0.93F, 1.99F)
			.eyeHeight(1.99F * 0.86F)
			.clientTrackingRange(10)
			.build(ResourceKey.create(Registries.ENTITY_TYPE, MindControlDogMod.id("clown_67")))
	);

	public static final EntityType<WaterPearlEntity> WATER_PEARL = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		MindControlDogMod.id("water_pearl"),
		EntityType.Builder.of(WaterPearlEntity::new, MobCategory.MISC)
			.sized(0.45F, 0.45F)
			.clientTrackingRange(8)
			.updateInterval(1)
			.build(ResourceKey.create(Registries.ENTITY_TYPE, MindControlDogMod.id("water_pearl")))
	);

	public static final EntityType<ForcedSeatEntity> FORCED_SEAT = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		MindControlDogMod.id("forced_seat"),
		EntityType.Builder.of(ForcedSeatEntity::new, MobCategory.MISC)
			.sized(0.2F, 0.2F)
			.clientTrackingRange(8)
			.updateInterval(1)
			.build(ResourceKey.create(Registries.ENTITY_TYPE, MindControlDogMod.id("forced_seat")))
	);

	public static final Item OIL = item("motor_oil", new Item(props("motor_oil")));
	public static final Item RICE = item("purple_curry", new Meal("purple_curry", false));
	public static final Item SAUCE = item("soy_paste", new Meal("soy_paste", true));

	public static final Item BATON = item("stun_baton", new Item(props("stun_baton").sword(ToolMaterial.IRON, 2.0F, -2.4F)) {
		@Override
		public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
			super.hurtEnemy(stack, target, attacker);
			if (!target.level().isClientSide()) {
				shock(target);
			}
		}
	});

	public static final Item BLADE = item("freljord", new Item(props("freljord")
		.sword(ToolMaterial.DIAMOND, 11.0F, -2.4F)
		.component(DataComponents.UNBREAKABLE, Unit.INSTANCE)
		.rarity(Rarity.EPIC)) {
		@Override
		public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, @Nullable EquipmentSlot slot) {
			if ((slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND) && entity.tickCount % 4 == 0) {
				Vec3 look = entity.getLookAngle();
				Vec3 pos = entity.getEyePosition()
					.add(look.scale(0.76D))
					.add(-look.z * 0.34D, -0.32D, look.x * 0.34D);
				level.sendParticles(ParticleTypes.SNOWFLAKE, pos.x, pos.y, pos.z, 3, 0.18D, 0.25D, 0.18D, 0.016D);
			}
		}

		@Override
		public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
			super.hurtEnemy(stack, target, attacker);
			if (target.level() instanceof ServerLevel level) {
				level.sendParticles(
					ParticleTypes.SNOWFLAKE,
					target.getX(),
					target.getY() + 1.0D,
					target.getZ(),
					28,
					0.45D,
					0.6D,
					0.45D,
					0.09D
				);
			}
		}
	});

	public static final Item NORTHEAST_STAFF = item(
		"northeast_staff",
		new NortheastStaffItem(props("northeast_staff").stacksTo(1).rarity(Rarity.EPIC))
	);

	public static final int ALARM_COOLDOWN_TICKS = 10 * 20; // Reduced from 60s (1200) to 10s (200)

	public static final Item ALARM = item("alarm", new Item(props("alarm").stacksTo(1).rarity(Rarity.RARE)) {
		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			ItemStack stack = player.getItemInHand(hand);
			if (player.getCooldowns().isOnCooldown(stack)) {
				return InteractionResult.FAIL;
			}
			if (level instanceof ServerLevel sl) {
				Actor.guards(sl, player, player, null);
				player.getCooldowns().addCooldown(stack, ALARM_COOLDOWN_TICKS);
			}
			return InteractionResult.SUCCESS;
		}
	});

	public static final Item RESTAURANT_ITEM = item(
		"restaurant_67",
		new Restaurant67Item(props("restaurant_67").stacksTo(16).rarity(Rarity.RARE))
	);

	public static final Block PLATE = plate("empty_plate", false);
	public static final Block CURRY = plate("plated_curry", true);

	public static final Holder<MobEffect> FROST = Registry.registerForHolder(
		BuiltInRegistries.MOB_EFFECT,
		MindControlDogMod.id("frost"),
		new MobEffect(MobEffectCategory.HARMFUL, 0x8DE0FF) {}
			.addAttributeModifier(
				Attributes.MOVEMENT_SPEED,
				MindControlDogMod.id("frost_walk"),
				-0.25D,
				AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
			)
			.addAttributeModifier(
				Attributes.ATTACK_SPEED,
				MindControlDogMod.id("frost_attack"),
				-0.2D,
				AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
			)
	);

	static void shock(LivingEntity target) {
		target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 1));
		target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
	}

	private static Block plate(String id, boolean full) {
		Block block = Registry.register(
			BuiltInRegistries.BLOCK,
			MindControlDogMod.id(id),
			new Block(BlockBehaviour.Properties.of()
				.setId(ResourceKey.create(Registries.BLOCK, MindControlDogMod.id(id)))
				.strength(0.4F)
				.noOcclusion()) {
				@Override
				protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
					return Block.box(1.0D, 0.0D, 1.0D, 15.0D, full ? 4.0D : 2.0D, 15.0D);
				}

				@Override
				protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
					if (!full) {
						return InteractionResult.PASS;
					}
					if (level instanceof ServerLevel sl) {
						sl.setBlockAndUpdate(pos, PLATE.defaultBlockState());
						player.getFoodData().eat(2, 0.1F);
						player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 600, 1));
						player.addEffect(new MobEffectInstance(MobEffects.POISON, 600, 0));
						player.playSound(SoundEvents.PLAYER_BURP, 0.7F, 1.0F);
						Dining.eaten(sl, pos);
					}
					return InteractionResult.SUCCESS;
				}
			}
		);
		item(id, new BlockItem(block, props(id).useBlockDescriptionPrefix()));
		return block;
	}

	static Item.Properties props(String id) {
		return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, MindControlDogMod.id(id)));
	}

	static Item item(String id, Item item) {
		items.put(id, item);
		return Registry.register(BuiltInRegistries.ITEM, MindControlDogMod.id(id), item);
	}

	static class Meal extends Item {
		final boolean sauce;

		Meal(String id, boolean sauce) {
			super(props(id).food(
				new FoodProperties.Builder()
					.nutrition(sauce ? 20 : 8)
					.saturationModifier(0.6F)
					.alwaysEdible()
					.build(),
				Consumables.DEFAULT_FOOD
			));
			this.sauce = sauce;
		}

		@Override
		public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
			ItemStack result = super.finishUsingItem(stack, level, entity);
			if (level instanceof ServerLevel sl && entity instanceof Player player) {
				if (this.sauce) {
					player.getFoodData().setFoodLevel(20);
					player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 200));
					Trail.get(sl).start(sl, player);
				} else {
					player.addEffect(new MobEffectInstance(MobEffects.SATURATION, 1200));
					player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 1200, 1));
				}
			}
			return result;
		}
	}

	static EntityType<Actor> actor(String id, double health, double damage, double speed, float width, float height) {
		EntityType<Actor> type = Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			MindControlDogMod.id(id),
			FabricEntityType.Builder.createMob(
				Actor::new,
				MobCategory.CREATURE,
				mob -> mob.defaultAttributes(() -> Mob.createMobAttributes()
						.add(Attributes.MAX_HEALTH, health)
						.add(Attributes.ATTACK_DAMAGE, damage)
						.add(Attributes.MOVEMENT_SPEED, speed)
						.add(Attributes.ATTACK_SPEED, id.equals("ming_mao") ? 1.5D : 1.0D)
						.add(Attributes.FOLLOW_RANGE, 42.0D))
					.spawnPlacement(
						SpawnPlacementTypes.ON_GROUND,
						Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
						(t, level, reason, pos, rng) -> level.getBlockState(pos.below()).isSolid()
							&& level.getFluidState(pos).isEmpty()
							&& (!id.equals("ming_mao") || rng.nextInt(8) == 0)
					)
			)
				.sized(width, height)
				.eyeHeight(height * 0.86F)
				.clientTrackingRange(10)
				.build(ResourceKey.create(Registries.ENTITY_TYPE, MindControlDogMod.id(id)))
		);
		actors.put(id, type);
		return type;
	}

	@Override
	public void onInitialize() {
		PayloadTypeRegistry.clientboundPlay().register(MingMaoPhotoPayload.TYPE, MingMaoPhotoPayload.STREAM_CODEC);
		PayloadTypeRegistry.clientboundPlay().register(DomainTimerPayload.TYPE, DomainTimerPayload.STREAM_CODEC);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamageTaken, damageTaken, blocked) -> {
			if (!(entity instanceof Player victim) || !(victim.level() instanceof ServerLevel sl)) {
				return;
			}
			Entity attacker = source.getEntity();
			if (attacker instanceof Player attackerPlayer && attackerPlayer != victim) {
				WaterPearlEntity.recordPlayerAttack(victim.getUUID(), attackerPlayer.getUUID(), sl.getGameTime());
			} else if (attacker instanceof OwnableEntity ownable && ownable.getOwnerReference() != null) {
				java.util.UUID ownerUuid = ownable.getOwnerReference().getUUID();
				if (ownerUuid != null && !ownerUuid.equals(victim.getUUID())) {
					WaterPearlEntity.recordPlayerAttack(victim.getUUID(), ownerUuid, sl.getGameTime());
				}
			}
		});
		actors.forEach((id, type) -> {
			String eggId = id + "_spawn_egg";
			item(eggId, new SpawnEggItem(props(eggId).spawns(type).dispensed(DispenseBehaviorIds.SPAWN_EGG)));
		});
		item(
			"clown_67_spawn_egg",
			new SpawnEggItem(props("clown_67_spawn_egg").spawns(CLOWN).dispensed(DispenseBehaviorIds.SPAWN_EGG))
		);
		CreativeModeTabEvents.modifyOutputEvent(ModItems.MIND_CONTROL_DOG_TAB_KEY)
			.register(output -> items.values().forEach(output::accept));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS)
			.register(output -> items.forEach((id, item) -> {
				if (id.endsWith("_spawn_egg")) {
					output.accept(item);
				}
			}));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
			.register(output -> output.accept(RESTAURANT_ITEM));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT)
			.register(output -> output.accept(NORTHEAST_STAFF));
		BiomeModifications.addSpawn(
			BiomeSelectors.includeByKey(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS),
			MobCategory.CREATURE,
			YANG,
			4,
			1,
			1
		);
		// Lowered Ming Mao spawn weight (3 -> 1) combined with 1/8 placement roll for rarer Boss encounters.
		BiomeModifications.addSpawn(
			BiomeSelectors.includeByKey(Biomes.ICE_SPIKES, Biomes.FROZEN_PEAKS, Biomes.FROZEN_OCEAN, Biomes.DEEP_FROZEN_OCEAN),
			MobCategory.CREATURE,
			BOSS,
			1,
			1,
			1
		);
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			Dining.tick(level);
			Trail.get(level).tick(level);
			DomainChallengeManager.tick(level);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			DomainChallengeManager.clearAll(server);
			WaterPearlEntity.clearAttackerMemory();
		});
	}
}
