package com.mindcontroldog.worldgen;

import com.mindcontroldog.registry.ModStructures;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.DimensionPadding;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasLookup;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;

/**
 * Natural surface structure: "67餐厅" (`mindcontroldog:restaurant_67`).
 * Strictly restricted to Plains biomes (`minecraft:plains`) where the terrain surface is at y=67,
 * placing the restaurant flush with the y=67 ground (startY = 66, matching template's -1 foundation offset).
 */
public class Restaurant67Structure extends Structure {
	public static final int TARGET_SURFACE_Y = 67;
	public static final int START_Y = TARGET_SURFACE_Y - 1;
	public static final int MAX_DISTANCE_FROM_CENTER = 90;

	public static final MapCodec<Restaurant67Structure> CODEC = RecordCodecBuilder.mapCodec(instance ->
		instance.group(
			settingsCodec(instance),
			StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s -> s.startPool)
		).apply(instance, Restaurant67Structure::new)
	);

	private static final int[][] CHUNK_SAMPLE_OFFSETS = {
		{8, 8},
		{4, 4}, {12, 4}, {4, 12}, {12, 12},
		{8, 2}, {8, 14}, {2, 8}, {14, 8},
		{0, 0}, {15, 0}, {0, 15}, {15, 15}
	};

	private final Holder<StructureTemplatePool> startPool;

	public Restaurant67Structure(StructureSettings settings, Holder<StructureTemplatePool> startPool) {
		super(settings);
		this.startPool = startPool;
	}

	@Override
	public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		int baseX = context.chunkPos().getMinBlockX();
		int baseZ = context.chunkPos().getMinBlockZ();

		for (int[] offset : CHUNK_SAMPLE_OFFSETS) {
			int x = baseX + offset[0];
			int z = baseZ + offset[1];
			int surfaceY = context.chunkGenerator().getFirstFreeHeight(
				x,
				z,
				Heightmap.Types.WORLD_SURFACE_WG,
				context.heightAccessor(),
				context.randomState()
			);
			if (surfaceY == TARGET_SURFACE_Y) {
				BlockPos startPos = new BlockPos(x, START_Y, z);
				return JigsawPlacement.addPieces(
					context,
					this.startPool,
					Optional.empty(),
					1,
					startPos,
					false,
					Optional.empty(),
					new JigsawStructure.MaxDistance(MAX_DISTANCE_FROM_CENTER, MAX_DISTANCE_FROM_CENTER),
					PoolAliasLookup.EMPTY,
					DimensionPadding.ZERO,
					LiquidSettings.APPLY_WATERLOGGING
				);
			}
		}
		return Optional.empty();
	}

	@Override
	public StructureType<?> type() {
		return ModStructures.RESTAURANT_67;
	}
}
