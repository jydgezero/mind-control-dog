package com.mindcontroldog.mj.mix;

import com.mindcontroldog.mj.FleetingBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
abstract class MJBlockChanges {
    @Inject(method="setBlockState", at=@At("RETURN"))
    private void mjForgetReplaced(BlockPos pos, BlockState placed, int flags, CallbackInfoReturnable<BlockState> result) {
        BlockState old = result.getReturnValue();
        if (old != null && (old.is(Blocks.COBWEB) || old.is(Blocks.POWDER_SNOW)) && !placed.is(old.getBlock())
                && ((LevelChunk)(Object)this).getLevel() instanceof ServerLevel level)
            FleetingBlocks.forget(level, pos);
    }
}
