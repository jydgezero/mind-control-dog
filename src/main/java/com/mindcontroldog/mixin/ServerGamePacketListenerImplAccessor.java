package com.mindcontroldog.mixin;

import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Allows resetting {@code aboveGroundTickCount} while a player is hanging/swinging on spider silk
 * or performing the Spider-Man aerial slam combo so multiplayer servers never falsely kick for flying.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public interface ServerGamePacketListenerImplAccessor {
	@Accessor("aboveGroundTickCount")
	void mindcontroldog$setAboveGroundTickCount(int ticks);
}
