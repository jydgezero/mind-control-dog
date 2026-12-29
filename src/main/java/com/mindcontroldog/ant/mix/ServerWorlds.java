package com.mindcontroldog.ant.mix;
import java.util.Map;
import java.util.concurrent.Executor;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.resources.ResourceKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(MinecraftServer.class)
public interface ServerWorlds {
    @Accessor("levels") Map<ResourceKey<Level>,ServerLevel> antLevels();
    @Accessor("storageSource") LevelStorageSource.LevelStorageAccess antStorage();
    @Accessor("executor") Executor antExecutor();
}
