package com.mindcontroldog.bistro;

import com.mindcontroldog.MindControlDogMod;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Places and locates the "67餐厅" (`mindcontroldog:restaurant_67`) structure template cleanly.
 * Supports both manual placement via {@link Restaurant67Item} and nearest-structure lookup with
 * automatic in-place generation fallback for {@link Clown67Entity}'s Domain Expansion.
 */
public final class Restaurant67Placer {
	public static final Identifier STRUCTURE_ID = MindControlDogMod.id("restaurant_67");
	public static final ResourceKey<Structure> STRUCTURE_KEY =
		ResourceKey.create(Registries.STRUCTURE, STRUCTURE_ID);

	public static final int CENTER_X = 29;
	public static final int CENTER_Z = 29;
	public static final int FLOOR_Y = 4;
	public static final int CHEF_X = 29;
	public static final int CHEF_Z = 10;

	private Restaurant67Placer() {
	}

	public record PlacedRestaurant(Marker marker, Actor chef, BlockPos markerPos) {
	}

	public static Rotation rotationForEntrance(Direction entranceFacing) {
		return switch (entranceFacing) {
			case WEST -> Rotation.CLOCKWISE_90;
			case NORTH -> Rotation.CLOCKWISE_180;
			case EAST -> Rotation.COUNTERCLOCKWISE_90;
			default -> Rotation.NONE; // Base template entrance faces SOUTH (+Z)
		};
	}

	/**
	 * Places the complete 59x33x59 "67餐厅" structure centered horizontally around {@code centerGroundPos}
	 * with entrance steps resting flush at ground level (matching worldgen start_height -1).
	 */
	@Nullable
	public static PlacedRestaurant placeRestaurantCentered(
		ServerLevel level,
		BlockPos centerGroundPos,
		Rotation rotation
	) {
		Optional<StructureTemplate> opt = level.getStructureTemplateManager().get(STRUCTURE_ID);
		if (opt.isEmpty()) {
			return null;
		}
		StructureTemplate template = opt.get();

		BlockPos centerLocal = new BlockPos(CENTER_X, 0, CENTER_Z);
		BlockPos rotatedCenter = StructureTemplate.transform(centerLocal, Mirror.NONE, rotation, BlockPos.ZERO);
		BlockPos placeOrigin = centerGroundPos.subtract(rotatedCenter).below(1);

		// Ensure all chunks covering the 59x59 footprint are loaded before placement.
		BlockPos cornerA = placeOrigin;
		BlockPos cornerB = placeOrigin.offset(
			StructureTemplate.transform(new BlockPos(58, 0, 58), Mirror.NONE, rotation, BlockPos.ZERO)
		);
		int minCx = Math.min(cornerA.getX(), cornerB.getX()) >> 4;
		int maxCx = Math.max(cornerA.getX(), cornerB.getX()) >> 4;
		int minCz = Math.min(cornerA.getZ(), cornerB.getZ()) >> 4;
		int maxCz = Math.max(cornerA.getZ(), cornerB.getZ()) >> 4;
		for (int cx = minCx; cx <= maxCx; cx++) {
			for (int cz = minCz; cz <= maxCz; cz++) {
				level.getChunk(cx, cz);
			}
		}

		StructurePlaceSettings settings = new StructurePlaceSettings()
			.setRotation(rotation)
			.setMirror(Mirror.NONE)
			.setIgnoreEntities(false);

		template.placeInWorld(level, placeOrigin, placeOrigin, settings, level.getRandom(), Block.UPDATE_CLIENTS);

		BlockPos expectedMarkerPos = placeOrigin.offset(
			StructureTemplate.transform(new BlockPos(CENTER_X, FLOOR_Y, CENTER_Z), Mirror.NONE, rotation, BlockPos.ZERO)
		);
		BlockPos expectedChefPos = placeOrigin.offset(
			StructureTemplate.transform(new BlockPos(CHEF_X, FLOOR_Y, CHEF_Z), Mirror.NONE, rotation, BlockPos.ZERO)
		);

		Marker marker = findMarkerNear(level, expectedMarkerPos, 12.0D);
		if (marker == null) {
			marker = EntityTypes.MARKER.create(level, EntitySpawnReason.STRUCTURE);
			if (marker != null) {
				marker.setPos(expectedMarkerPos.getX() + 0.5D, expectedMarkerPos.getY(), expectedMarkerPos.getZ() + 0.5D);
				marker.addTag("dining67");
				level.addFreshEntity(marker);
			}
		}
		if (marker == null) {
			return null;
		}

		Actor chef = findOrSpawnChef(level, marker, expectedChefPos);
		if (chef == null) {
			return null;
		}
		return new PlacedRestaurant(marker, chef, marker.blockPosition());
	}

	/**
	 * Finds the nearest existing "67餐厅" structure in the current dimension (checking both loaded
	 * restaurants and unloaded natural worldgen structures via {@code findNearestMapStructure}).
	 * If no "67餐厅" exists in the world, generates one directly in place at {@code originPos}.
	 */
	@Nullable
	public static PlacedRestaurant findNearestOrGenerateInPlace(ServerLevel level, BlockPos originPos) {
		Vec3 originVec = Vec3.atCenterOf(originPos);

		// 1. Check all currently loaded dining67 markers (includes natural + item-placed restaurants).
		List<? extends Marker> loadedMarkers = level.getEntities(
			EntityTypes.MARKER,
			m -> m.isAlive() && m.entityTags().contains("dining67")
		);
		Marker nearestLoaded = loadedMarkers.stream()
			.min(Comparator.comparingDouble(m -> m.position().distanceToSqr(originVec)))
			.orElse(null);

		// 2. Also query worldgen for the nearest restaurant_67 structure in this dimension.
		BlockPos nearestWorldgen = null;
		Optional<Holder.Reference<Structure>> structHolder = level.registryAccess()
			.lookupOrThrow(Registries.STRUCTURE)
			.get(STRUCTURE_KEY);
		if (structHolder.isPresent()) {
			nearestWorldgen = level.findNearestMapStructure(
				HolderSet.direct(structHolder.get()),
				originPos,
				100,
				false
			);
		}

		Marker chosenMarker = null;
		double loadedDistSq = nearestLoaded != null ? nearestLoaded.position().distanceToSqr(originVec) : Double.MAX_VALUE;
		double worldgenDistSq = nearestWorldgen != null
			? Vec3.atCenterOf(nearestWorldgen).distanceToSqr(originVec)
			: Double.MAX_VALUE;

		if (nearestLoaded != null && loadedDistSq <= worldgenDistSq) {
			chosenMarker = nearestLoaded;
		} else if (nearestWorldgen != null) {
			ChunkPos centerChunk = ChunkPos.containing(nearestWorldgen);
			// Request short-lived loading/simulation ticket so saved entities hydrate cleanly.
			level.getChunkSource().addTicketWithRadius(TicketType.ENDER_PEARL, centerChunk, 4);
			for (int dx = -3; dx <= 3; dx++) {
				for (int dz = -3; dz <= 3; dz++) {
					level.getChunk(centerChunk.x() + dx, centerChunk.z() + dz);
				}
			}

			final BlockPos foundPos = nearestWorldgen;
			BlockPos searchCenter = foundPos;
			@Nullable
			StructureStart start = structHolder
				.map(h -> level.getChunk(centerChunk.x(), centerChunk.z()).getStartForStructure(h.value()))
				.orElse(null);
			boolean hasValidStart = start != null && !start.getPieces().isEmpty();
			if (hasValidStart) {
				BoundingBox box = start.getBoundingBox();
				searchCenter = new BlockPos(
					(box.minX() + box.maxX()) / 2,
					box.minY() + FLOOR_Y,
					(box.minZ() + box.maxZ()) / 2
				);
			}

			chosenMarker = findMarkerNear(level, searchCenter, 64.0D);
			if (chosenMarker == null) {
				// Briefly pump chunk tasks (bounded to ~150ms) to allow async entity sections to load.
				long deadlineNanos = System.nanoTime() + 150_000_000L;
				while (chosenMarker == null && System.nanoTime() < deadlineNanos) {
					boolean progressed = level.getChunkSource().pollTask();
					chosenMarker = findMarkerNear(level, searchCenter, 64.0D);
					if (!progressed && chosenMarker == null) {
						Thread.yield();
					}
				}
			}

			if (chosenMarker == null && hasValidStart) {
				// Existing worldgen structure is confirmed here, recreate its center marker if missing.
				Marker recreated = EntityTypes.MARKER.create(level, EntitySpawnReason.STRUCTURE);
				if (recreated != null) {
					recreated.setPos(searchCenter.getX() + 0.5D, searchCenter.getY(), searchCenter.getZ() + 0.5D);
					recreated.addTag("dining67");
					level.addFreshEntity(recreated);
					chosenMarker = recreated;
				}
			}
			if (chosenMarker == null) {
				chosenMarker = nearestLoaded;
			}
		}

		if (chosenMarker != null) {
			Actor chef = findOrSpawnChef(level, chosenMarker, chosenMarker.blockPosition().offset(0, 0, -19));
			if (chef != null) {
				return new PlacedRestaurant(chosenMarker, chef, chosenMarker.blockPosition());
			}
		}

		// 3. No restaurant_67 exists in this world -> generate one right in place!
		return placeRestaurantCentered(level, originPos, Rotation.NONE);
	}

	@Nullable
	private static Marker findMarkerNear(ServerLevel level, BlockPos center, double radius) {
		AABB box = new AABB(center).inflate(radius, 96.0D, radius);
		return Dining.centers(level, box).stream()
			.min(Comparator.comparingDouble(m -> m.blockPosition().distSqr(center)))
			.orElse(null);
	}

	@Nullable
	private static Actor findOrSpawnChef(ServerLevel level, Marker marker, BlockPos fallbackChefPos) {
		List<Actor> chefs = level.getEntitiesOfClass(
			Actor.class,
			marker.getBoundingBox().inflate(38.0D, 20.0D, 38.0D),
			a -> a.isAlive() && a.getType() == Bistro.CHEF
		);
		if (!chefs.isEmpty()) {
			return chefs.stream()
				.min(Comparator.comparingDouble(a -> a.distanceToSqr(marker)))
				.orElse(chefs.getFirst());
		}

		// Chef was killed or missing: spawn a fresh 67餐厅厨师 inside this restaurant.
		Actor chef = Bistro.CHEF.create(level, EntitySpawnReason.STRUCTURE);
		if (chef != null) {
			chef.setPos(fallbackChefPos.getX() + 0.5D, fallbackChefPos.getY(), fallbackChefPos.getZ() + 0.5D);
			chef.addTag("staff67");
			chef.setPersistenceRequired();
			level.addFreshEntity(chef);
		}
		return chef;
	}

	/**
	 * Resets all 4 dining table positions (markerPos + (±10, +1, ±10)) to full plated curry
	 * and clears old meal completion tags so the 120s challenge always starts with 4 fresh plates.
	 */
	public static void refillCurryPlates(ServerLevel level, Marker marker) {
		BlockPos center = marker.blockPosition();
		for (int dx : new int[]{-10, 10}) {
			for (int dz : new int[]{-10, 10}) {
				BlockPos platePos = center.offset(dx, 1, dz);
				level.getChunk(platePos.getX() >> 4, platePos.getZ() >> 4);
				level.setBlockAndUpdate(platePos, Bistro.CURRY.defaultBlockState());
			}
		}
		marker.removeTag("meal00");
		marker.removeTag("meal10");
		marker.removeTag("meal01");
		marker.removeTag("meal11");
	}

	/**
	 * Counts how many of the 4 table curry plates in this 67餐厅 are still uneaten.
	 */
	public static int countRemainingCurryPlates(ServerLevel level, BlockPos markerPos) {
		int remaining = 0;
		for (int dx : new int[]{-10, 10}) {
			for (int dz : new int[]{-10, 10}) {
				if (level.getBlockState(markerPos.offset(dx, 1, dz)).is(Bistro.CURRY)) {
					remaining++;
				}
			}
		}
		return remaining;
	}

	/**
	 * Computes a safe clear standing spot directly in front of the 67餐厅厨师 (across the serving counter,
	 * towards the restaurant center) and returns [x, y, z, yawFacingChef].
	 */
	public static double[] computeFrontOfChefSpot(ServerLevel level, Marker marker, Actor chef) {
		double dx = marker.getX() - chef.getX();
		double dz = marker.getZ() - chef.getZ();
		double len = Math.hypot(dx, dz);
		double dirX = len > 0.01D ? dx / len : 0.0D;
		double dirZ = len > 0.01D ? dz / len : 1.0D;

		// Counter is ~2 blocks in front of chef; open red-wool floor starts at ~3.5 blocks toward center.
		for (double dist : new double[]{3.5D, 4.0D, 3.0D, 4.5D, 5.0D, 2.5D}) {
			double tx = chef.getX() + dirX * dist;
			double ty = chef.getY();
			double tz = chef.getZ() + dirZ * dist;
			BlockPos feet = BlockPos.containing(tx, ty, tz);
			if (level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
				&& level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()) {
				float yaw = (float) (Math.atan2(chef.getZ() - tz, chef.getX() - tx) * (180.0D / Math.PI)) - 90.0F;
				return new double[]{tx, ty, tz, yaw};
			}
		}
		float fallbackYaw = (float) (Math.atan2(chef.getZ() - marker.getZ(), chef.getX() - marker.getX()) * (180.0D / Math.PI)) - 90.0F;
		return new double[]{marker.getX(), marker.getY(), marker.getZ(), fallbackYaw};
	}
}
