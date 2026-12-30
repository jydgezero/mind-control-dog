package com.mindcontroldog.registry;

import com.mindcontroldog.MindControlDogMod;
import com.mindcontroldog.entity.GuoJianingEntity;
import com.mindcontroldog.entity.LingguangRobotEntity;
import com.mindcontroldog.entity.MindControlDogEntity;
import com.mindcontroldog.entity.ShandongPersonEntity;
import com.mindcontroldog.entity.TanZhanEntity;
import com.mindcontroldog.entity.YiShuEntity;
import com.mindcontroldog.entity.ZhangChenyuEntity;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;

public final class ModEntities {
	public static final Identifier MIND_CONTROL_DOG_ID = MindControlDogMod.id("mind_control_dog");
	public static final ResourceKey<EntityType<?>> MIND_CONTROL_DOG_KEY =
		ResourceKey.create(Registries.ENTITY_TYPE, MIND_CONTROL_DOG_ID);

	public static final Identifier TAN_ZHAN_ID = MindControlDogMod.id("tan_zhan");
	public static final ResourceKey<EntityType<?>> TAN_ZHAN_KEY =
		ResourceKey.create(Registries.ENTITY_TYPE, TAN_ZHAN_ID);

	public static final Identifier ZHANG_CHENYU_ID = MindControlDogMod.id("zhang_chenyu");
	public static final ResourceKey<EntityType<?>> ZHANG_CHENYU_KEY =
		ResourceKey.create(Registries.ENTITY_TYPE, ZHANG_CHENYU_ID);

	public static final Identifier SHANDONG_PERSON_ID = MindControlDogMod.id("shandong_person");
	public static final ResourceKey<EntityType<?>> SHANDONG_PERSON_KEY =
		ResourceKey.create(Registries.ENTITY_TYPE, SHANDONG_PERSON_ID);

	public static final Identifier YI_SHU_ID = MindControlDogMod.id("yi_shu");
	public static final ResourceKey<EntityType<?>> YI_SHU_KEY =
		ResourceKey.create(Registries.ENTITY_TYPE, YI_SHU_ID);

	public static final Identifier GUO_JIANING_ID = MindControlDogMod.id("guo_jianing");
	public static final ResourceKey<EntityType<?>> GUO_JIANING_KEY =
		ResourceKey.create(Registries.ENTITY_TYPE, GUO_JIANING_ID);

	public static final Identifier LINGGUANG_ROBOT_ID = MindControlDogMod.id("lingguang_robot");
	public static final ResourceKey<EntityType<?>> LINGGUANG_ROBOT_KEY =
		ResourceKey.create(Registries.ENTITY_TYPE, LINGGUANG_ROBOT_ID);

	public static final EntityType<MindControlDogEntity> MIND_CONTROL_DOG = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		MIND_CONTROL_DOG_ID,
		EntityType.Builder.of(MindControlDogEntity::new, MobCategory.CREATURE)
			.sized(0.7F, 0.95F)
			.eyeHeight(0.78F)
			.clientTrackingRange(10)
			.build(MIND_CONTROL_DOG_KEY)
	);

	public static final EntityType<TanZhanEntity> TAN_ZHAN = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		TAN_ZHAN_ID,
		EntityType.Builder.of(TanZhanEntity::new, MobCategory.CREATURE)
			.sized(0.6F, 1.8F)
			.eyeHeight(1.62F)
			.clientTrackingRange(10)
			.build(TAN_ZHAN_KEY)
	);

	public static final EntityType<ZhangChenyuEntity> ZHANG_CHENYU = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		ZHANG_CHENYU_ID,
		EntityType.Builder.of(ZhangChenyuEntity::new, MobCategory.CREATURE)
			.sized(0.6F, 1.8F)
			.eyeHeight(1.62F)
			.clientTrackingRange(10)
			.build(ZHANG_CHENYU_KEY)
	);

	public static final EntityType<ShandongPersonEntity> SHANDONG_PERSON = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		SHANDONG_PERSON_ID,
		EntityType.Builder.of(ShandongPersonEntity::new, MobCategory.CREATURE)
			.sized(0.6F, 1.8F)
			.eyeHeight(1.62F)
			.clientTrackingRange(10)
			.build(SHANDONG_PERSON_KEY)
	);

	public static final EntityType<YiShuEntity> YI_SHU = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		YI_SHU_ID,
		FabricEntityType.Builder.createMob(
				YiShuEntity::new,
				MobCategory.CREATURE,
				mob -> mob
					.defaultAttributes(YiShuEntity::createAttributes)
					.spawnPlacement(
						SpawnPlacementTypes.ON_GROUND,
						Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
						YiShuEntity::canSpawnHere
					)
			)
			.sized(0.75F, 1.56F)
			.eyeHeight(1.32F)
			.clientTrackingRange(10)
			.build(YI_SHU_KEY)
	);

	public static final EntityType<GuoJianingEntity> GUO_JIANING = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		GUO_JIANING_ID,
		EntityType.Builder.of(GuoJianingEntity::new, MobCategory.CREATURE)
			.sized(0.6F, 1.8F)
			.eyeHeight(1.62F)
			.clientTrackingRange(10)
			.build(GUO_JIANING_KEY)
	);

	public static final EntityType<LingguangRobotEntity> LINGGUANG_ROBOT = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		LINGGUANG_ROBOT_ID,
		EntityType.Builder.of(LingguangRobotEntity::new, MobCategory.CREATURE)
			.sized(0.75F, 2.05F)
			.eyeHeight(1.78F)
			.clientTrackingRange(12)
			.build(LINGGUANG_ROBOT_KEY)
	);

	private ModEntities() {
	}

	public static void initialize() {
		FabricDefaultAttributeRegistry.register(MIND_CONTROL_DOG, MindControlDogEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(TAN_ZHAN, TanZhanEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ZHANG_CHENYU, ZhangChenyuEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(SHANDONG_PERSON, ShandongPersonEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(GUO_JIANING, GuoJianingEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(LINGGUANG_ROBOT, LingguangRobotEntity.createAttributes());
		BiomeModifications.addSpawn(
			BiomeSelectors.includeByKey(Biomes.PLAINS, Biomes.MEADOW, Biomes.WINDSWEPT_HILLS),
			MobCategory.CREATURE,
			YI_SHU,
			5,
			1,
			1
		);
	}
}
