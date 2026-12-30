package com.mindcontroldog.arc;

import java.util.List;
import com.mindcontroldog.registry.ModItems;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.Level;
import static com.mindcontroldog.MindControlDogMod.id;

public final class ArcPack implements ModInitializer {
    public static final EntityType<Commander> BOSS = Registry.register(BuiltInRegistries.ENTITY_TYPE, id("gang_jianjun"),
        FabricEntityType.Builder.<Commander>createMob(Commander::new, MobCategory.CREATURE, b -> b.defaultAttributes(Commander::attributes))
            .sized(.84f, 2.08f).eyeHeight(1.83f).clientTrackingRange(14)
            .build(ResourceKey.create(Registries.ENTITY_TYPE,id("gang_jianjun"))));
    public static final EntityType<DisplaySuit> DISPLAY = Registry.register(BuiltInRegistries.ENTITY_TYPE, id("suit_display"),
        FabricEntityType.Builder.<DisplaySuit>createMob(DisplaySuit::new, MobCategory.MISC, b -> b.defaultAttributes(DisplaySuit::attributes))
            .sized(.74f, 1.95f).eyeHeight(1.65f).clientTrackingRange(8)
            .build(ResourceKey.create(Registries.ENTITY_TYPE,id("suit_display"))));
    private static Item.Properties props(String name) {
        return new Item.Properties().setId(ResourceKey.create(Registries.ITEM,id(name)));
    }
    public static final Item EGG=Registry.register(BuiltInRegistries.ITEM,id("gang_jianjun_spawn_egg"),
        new SpawnEggItem(props("gang_jianjun_spawn_egg").spawns(BOSS).dispensed(DispenseBehaviorIds.SPAWN_EGG)));
    public static final Item CORE = core("jarvis", false);
    public static final Item PRIME = core("advanced_jarvis", true);
    private static Item core(String name, boolean prime) {
        return Registry.register(BuiltInRegistries.ITEM,id(name),
            new Item(props(name).stacksTo(1).rarity(prime?Rarity.EPIC:Rarity.RARE).fireResistant()
                .component(DataComponents.LORE, new ItemLore(List.of(Component.translatable("arc.keys"),
                    Component.translatable(prime?"arc.prime":"arc.limit"))))) {
                @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
                    if (player.isSpectator()) return InteractionResult.PASS;
                    if (player instanceof ServerPlayer sp) Suit.toggle(sp, prime);
                    return InteractionResult.SUCCESS;
                }
            });
    }
    @Override public void onInitialize() {
        Suit.init();
        Abyss.init();
        CreativeModeTabEvents.modifyOutputEvent(ModItems.MIND_CONTROL_DOG_TAB_KEY).register(out -> {
            out.accept(CORE); out.accept(PRIME); out.accept(EGG);
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(out -> {out.accept(CORE);out.accept(PRIME);});
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(out -> out.accept(EGG));
        CommandRegistrationCallback.EVENT.register((dispatcher, regs, env) -> {
            var root = Commands.literal("jarvis");
            for (String key : List.of("start","release","cancel"))
                root.then(Commands.literal(key).executes(c -> Suit.control(c.getSource().getPlayerOrException(), key)));
            dispatcher.register(root);
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (var p : server.getPlayerList().getPlayers()) Suit.tick(p);
        });
        ServerTickEvents.END_LEVEL_TICK.register(Weapons::tick);
        ServerLivingEntityEvents.AFTER_DEATH.register((e,src) -> {
            if (e instanceof ServerPlayer p) Suit.shutdown(p);
        });
    }
}
