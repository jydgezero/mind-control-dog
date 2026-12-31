package com.mindcontroldog.mj;

import com.mindcontroldog.registry.ModItems;
import com.mindcontroldog.bistro.MJMeals;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType;
import net.minecraft.core.Registry;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.registries.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import static com.mindcontroldog.MindControlDogMod.id;

public final class MJPack implements ModInitializer {
    public static final EntityType<MJ> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, id("mj"),
        FabricEntityType.Builder.<MJ>createMob(MJ::new, MobCategory.CREATURE, b -> b.defaultAttributes(MJ::attributes))
            .sized(1.05f, 2.08f).eyeHeight(1.83f).clientTrackingRange(12)
            .build(ResourceKey.create(Registries.ENTITY_TYPE, id("mj"))));
    public static final EntityType<MJGrappleHookEntity> HOOK = Registry.register(BuiltInRegistries.ENTITY_TYPE, id("mj_grapple_hook"),
        EntityType.Builder.of(MJGrappleHookEntity::new, MobCategory.MISC)
            .sized(0.25f, 0.25f).clientTrackingRange(12).updateInterval(1).noSave().noSummon()
            .build(ResourceKey.create(Registries.ENTITY_TYPE, id("mj_grapple_hook"))));
    private static Item.Properties props(String name) {
        return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id(name)));
    }
    public static final Item EGG = Registry.register(BuiltInRegistries.ITEM, id("mj_spawn_egg"),
        new SpawnEggItem(props("mj_spawn_egg").spawns(TYPE).dispensed(DispenseBehaviorIds.SPAWN_EGG)));
    public static final Item HAND = Registry.register(BuiltInRegistries.ITEM, id("mj_hand"),
        new WebShooter(props("mj_hand").stacksTo(1).rarity(Rarity.RARE)));
    public static final SoundEvent VOICE = Registry.register(BuiltInRegistries.SOUND_EVENT, id("mj_kungfu"),
        SoundEvent.createVariableRangeEvent(id("mj_kungfu")));

    @Override public void onInitialize() {
        WebBoundHelper.init();
        PayloadTypeRegistry.serverboundPlay().register(MJGrapplePayload.Action.TYPE, MJGrapplePayload.Action.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(MJGrapplePayload.Sync.TYPE, MJGrapplePayload.Sync.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(MJGrapplePayload.ComboSync.TYPE, MJGrapplePayload.ComboSync.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(MJGrapplePayload.Action.TYPE, (payload, context) ->
            context.server().execute(() -> MJGrappleManager.handleAction(context.player(), payload.holding()))
        );
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
            MJGrappleManager.clearPlayer(handler.player.getUUID())
        );
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> MJGrappleManager.clearAll());

        CreativeModeTabEvents.modifyOutputEvent(ModItems.MIND_CONTROL_DOG_TAB_KEY).register(e -> {
            e.accept(EGG);
            e.accept(HAND);
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(e -> e.accept(HAND));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(e -> e.accept(EGG));
        ServerEntityEvents.ENTITY_LOAD.register(MJMeals::loaded);
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            MJMeals.spawn(level);
            WebShooter.tick(level);
            FleetingBlocks.tick(level);
            WebBoundHelper.tick(level);
            MJGrappleManager.tick(level);
            MJAerialComboManager.tick(level);
        });
    }
}
