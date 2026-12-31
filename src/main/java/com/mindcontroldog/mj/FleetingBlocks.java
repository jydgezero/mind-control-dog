package com.mindcontroldog.mj;

import com.mojang.serialization.Codec;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.*;
import static com.mindcontroldog.MindControlDogMod.id;

/** Per world, absolute game ticks. Negative deadlines identify snow, positive ones webs. */
public final class FleetingBlocks extends SavedData {
    public static final int COBWEB_LIFETIME_TICKS = 60;      // 3 seconds
    public static final int POWDER_SNOW_LIFETIME_TICKS = 100; // 5 seconds
    private static final long MAX_REASONABLE_FUTURE_TICKS = 200L;

    private final Map<Long,Long> deadlines = new HashMap<>();
    private static final SavedDataType<FleetingBlocks> TYPE = new SavedDataType<>(id("mj_temporary"),
        FleetingBlocks::new, Codec.LONG.listOf().xmap(FleetingBlocks::new, FleetingBlocks::saveList), null);
    private FleetingBlocks() {}
    private FleetingBlocks(List<Long> entries) {
        for (int i=1; i<entries.size(); i+=2) deadlines.put(entries.get(i-1), entries.get(i));
    }
    private List<Long> saveList() {
        List<Long> values = new ArrayList<>(deadlines.size()*2);
        deadlines.forEach((key,value) -> { values.add(key); values.add(value); });
        return values;
    }
    private static FleetingBlocks get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }
    public static void forget(ServerLevel level, BlockPos pos) {
        var data = get(level);
        if (data.deadlines.remove(pos.asLong()) != null) data.setDirty();
    }

    /**
     * Pure deadline policy: a newly placed temporary block gets a fresh expiration deadline,
     * while repeated hits on an already-tracked temporary block NEVER extend its deadline
     * (so spamming right-click on the same area cannot keep cobwebs alive indefinitely).
     */
    static long computeDeadlineForPlace(Long existingDeadline, long now, boolean snow) {
        long fresh = snow ? -now - POWDER_SNOW_LIFETIME_TICKS : now + COBWEB_LIFETIME_TICKS;
        if (existingDeadline == null) {
            return fresh;
        }
        boolean sameKind = snow ? existingDeadline < 0L : existingDeadline > 0L;
        if (!sameKind) {
            return fresh;
        }
        long existingExpiry = Math.abs(existingDeadline);
        long freshExpiry = Math.abs(fresh);
        // Keep the earlier original expiration; only clamp downward if an existing deadline is abnormally far out.
        return existingExpiry <= freshExpiry ? existingDeadline : fresh;
    }

    static void place(ServerLevel level, BlockPos pos, boolean snow) {
        if (!level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos) || !level.hasChunkAt(pos)) return;
        var data = get(level);
        var block = snow ? Blocks.POWDER_SNOW : Blocks.COBWEB;
        var state = level.getBlockState(pos);
        long key = pos.asLong();
        long now = level.getGameTime();
        if (state.isAir()) {
            if (!level.setBlockAndUpdate(pos, block.defaultBlockState())) return;
            if (!level.getBlockState(pos).is(block)) return;
            data.deadlines.put(key, computeDeadlineForPlace(null, now, snow));
            data.setDirty();
            return;
        }
        // If an overlapping temporary cobweb we placed is hit again, keep its original expiration
        // without extending it. Never claim pre-existing natural/structure cobwebs.
        if (state.is(block)) {
            Long existing = data.deadlines.get(key);
            if (existing == null) return;
            long clamped = computeDeadlineForPlace(existing, now, snow);
            if (clamped != existing) {
                data.deadlines.put(key, clamped);
                data.setDirty();
            }
        }
    }
    public static void tick(ServerLevel level) {
        var data = get(level);
        if (data.deadlines.isEmpty()) return;
        long now = level.getGameTime();
        // Remove ownership before sending neighbour updates. They may in turn change another block.
        List<Long> due = new ArrayList<>();
        List<Long> stale = new ArrayList<>();
        boolean dirty = false;
        for (var entry : data.deadlines.entrySet()) {
            long key = entry.getKey();
            long deadline = entry.getValue();
            BlockPos pos = BlockPos.of(key);
            if (!level.hasChunkAt(pos)) continue;
            long expiry = Math.abs(deadline);
            if (expiry > now + MAX_REASONABLE_FUTURE_TICKS) {
                // Defensive clamp if world gameTime ever jumps backward
                long clamped = deadline < 0L ? -now - POWDER_SNOW_LIFETIME_TICKS : now + COBWEB_LIFETIME_TICKS;
                entry.setValue(clamped);
                dirty = true;
                continue;
            }
            if (now >= expiry) {
                due.add(key);
            } else {
                var expected = deadline < 0L ? Blocks.POWDER_SNOW : Blocks.COBWEB;
                if (!level.getBlockState(pos).is(expected)) {
                    stale.add(key);
                }
            }
        }
        for (long key : stale) {
            if (data.deadlines.remove(key) != null) dirty = true;
        }
        for (long key : due) {
            Long deadline = data.deadlines.remove(key);
            if (deadline == null) continue;
            BlockPos pos = BlockPos.of(key);
            if (level.getBlockState(pos).is(deadline < 0L ? Blocks.POWDER_SNOW : Blocks.COBWEB))
                level.removeBlock(pos, false);
            dirty = true;
        }
        if (dirty) data.setDirty();
    }
}
