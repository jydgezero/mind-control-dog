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
    static void place(ServerLevel level, BlockPos pos, boolean snow) {
        if (!level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos) || !level.hasChunkAt(pos)) return;
        var data = get(level);
        var block = snow ? Blocks.POWDER_SNOW : Blocks.COBWEB;
        var state = level.getBlockState(pos);
        // Only place in air. If an overlapping temporary web we already placed is hit again,
        // DO NOT extend its expiration deadline — otherwise repeated shots make webs permanent!
        if (state.isAir()) {
            if (!level.setBlockAndUpdate(pos, block.defaultBlockState())) return;
            data.deadlines.put(pos.asLong(), snow ? -level.getGameTime()-100 : level.getGameTime()+60);
            data.setDirty();
        } else if (!snow && state.is(block) && !data.deadlines.containsKey(pos.asLong())) {
            // Never claim a pre-existing natural cobweb.
            return;
        }
    }
    public static void tick(ServerLevel level) {
        var data = get(level);
        if (data.deadlines.isEmpty()) return;
        long now = level.getGameTime();
        // Remove ownership before sending neighbour updates. They may in turn change another block.
        List<Long> due = new ArrayList<>();
        data.deadlines.forEach((key,deadline) -> {
            if (now >= Math.abs(deadline) && level.hasChunkAt(BlockPos.of(key))) due.add(key);
        });
        for (long key : due) {
            Long deadline = data.deadlines.remove(key);
            if (deadline == null) continue;
            BlockPos pos = BlockPos.of(key);
            if (level.getBlockState(pos).is(deadline < 0 ? Blocks.POWDER_SNOW : Blocks.COBWEB))
                level.removeBlock(pos, false);
            data.setDirty();
        }
    }
}
