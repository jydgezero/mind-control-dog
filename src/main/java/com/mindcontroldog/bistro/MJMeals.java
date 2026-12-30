package com.mindcontroldog.bistro;

import com.mindcontroldog.mj.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;

public final class MJMeals {
    private static final Map<ServerLevel, Set<UUID>> PENDING = new WeakHashMap<>();
    private static final String ROLLED = "mj67_checked";
    private static final String WAITING = "mj67_pending";

    public static void loaded(Entity entity, ServerLevel level) {
        if (entity instanceof Marker marker && marker.entityTags().contains("dining67")
                && !marker.entityTags().contains(ROLLED))
            PENDING.computeIfAbsent(level, k -> new HashSet<>()).add(marker.getUUID());
    }
    public static void spawn(ServerLevel level) {
        Set<UUID> pending = PENDING.get(level);
        if (pending == null || pending.isEmpty()) return;
        for (UUID id : List.copyOf(pending)) {
            if (!(level.getEntity(id) instanceof Marker marker) || marker.entityTags().contains(ROLLED)) {
                pending.remove(id);
                continue;
            }
            if (!marker.entityTags().contains(WAITING)) {
                if (level.getRandom().nextInt(10) >= 4) {
                    marker.addTag(ROLLED);
                    pending.remove(id);
                    continue;
                }
                marker.addTag(WAITING);
            }
            else if (level.getGameTime()%100 != 0) continue;
            if (trySpawn(level, marker)) {
                marker.removeTag(WAITING);
                marker.addTag(ROLLED);
                pending.remove(id);
            }
        }
    }
    private static boolean trySpawn(ServerLevel level, Marker marker) {
        var mj = MJPack.TYPE.create(level, EntitySpawnReason.STRUCTURE);
        if (mj == null) return false;
        for (int radius : new int[]{4, 6, 2, 8, 0}) {
            for (int i=0; i<8; i++) {
                var pos = marker.blockPosition().offset((int)Math.round(radius*Math.sin(i*Math.PI/4)), 0,
                    (int)Math.round(radius*Math.cos(i*Math.PI/4)));
                if (!level.hasChunkAt(pos) || !level.getBlockState(pos.below()).isSolid()) continue;
                mj.setPos(Vec3.atBottomCenterOf(pos));
                if (level.noCollision(mj)) {
                    mj.setPersistenceRequired();
                    return level.addFreshEntity(mj);
                }
            }
        }
        return false;
    }
    public static Marker restaurant(ServerLevel level, MJ mj) {
        for (var m : Dining.centers(level, mj.getBoundingBox().inflate(25, 12, 25))) {
            for (var player : level.players()) {
                if (!player.isSpectator() && player.isAlive() && Math.abs(player.getX()-m.getX()) < 23.5
                        && Math.abs(player.getZ()-m.getZ()) < 23.5 && player.getY() >= m.getY()-1 && player.getY() < m.getY()+16)
                    return m;
            }
        }
        return null;
    }
    public static BlockPos nearest(ServerLevel level, Marker marker, MJ mj) {
        BlockPos nearest = null;
        double distance = Double.MAX_VALUE;
        for (int x : new int[]{-10,10}) for (int z : new int[]{-10,10}) {
            var plate = marker.blockPosition().offset(x, 1, z);
            double d = mj.distanceToSqr(Vec3.atCenterOf(plate));
            if (d < distance && level.hasChunkAt(plate) && level.getBlockState(plate).is(Bistro.CURRY)) {
                nearest = plate;
                distance = d;
            }
        }
        return nearest;
    }
    public static boolean eat(ServerLevel level, BlockPos plate) {
        if (!level.getBlockState(plate).is(Bistro.CURRY) || !level.setBlockAndUpdate(plate, Bistro.PLATE.defaultBlockState())) return false;
        Dining.eaten(level, plate);
        return true;
    }
    public static boolean complete(Marker marker) { return Dining.full(marker); }
}
