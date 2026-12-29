package com.mindcontroldog.ant;
import com.mindcontroldog.ant.mix.*;

import java.util.*;
import com.mindcontroldog.titan.Titan;
import com.mindcontroldog.registry.ModItems;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.biome.v1.*;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.level.levelgen.Heightmap;
import static com.mindcontroldog.MindControlDogMod.id;

public final class AntPack implements ModInitializer {
    public static final EntityType<Ant> ANT=Registry.register(BuiltInRegistries.ENTITY_TYPE,id("ant_man"),
        FabricEntityType.Builder.<Ant>createMob(Ant::new,MobCategory.CREATURE,
        b->b.defaultAttributes(Ant::attributes).spawnPlacement(SpawnPlacementTypes.ON_GROUND,
          Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,(type,w,r,p,rng)->Mob.checkMobSpawnRules(type,w,r,p,rng)
            &&(r!=EntitySpawnReason.NATURAL&&r!=EntitySpawnReason.CHUNK_GENERATION||rng.nextInt(6)==0)))
        .sized(.6f,1.8f).eyeHeight(1.62f).clientTrackingRange(16)
        .build(ResourceKey.create(Registries.ENTITY_TYPE,id("ant_man"))));
    static Item.Properties props(String n){return new Item.Properties().setId(ResourceKey.create(Registries.ITEM,id(n)));}
    public static final Item EGG=Registry.register(BuiltInRegistries.ITEM,id("ant_man_spawn_egg"),
        new SpawnEggItem(props("ant_man_spawn_egg").spawns(ANT).dispensed(DispenseBehaviorIds.SPAWN_EGG)));
    public static final Item HELMET=Registry.register(BuiltInRegistries.ITEM,id("ant_helmet"),
        new Item(props("ant_helmet").stacksTo(1).rarity(Rarity.EPIC).fireResistant().equippable(EquipmentSlot.HEAD)
            .component(DataComponents.UNBREAKABLE,Unit.INSTANCE).dispensed(DispenseBehaviorIds.EQUIPMENT)
            .component(DataComponents.LORE,new ItemLore(List.of(Component.translatable("ant.keys"),Component.translatable("ant.gate"))))
            .attributes(ItemAttributeModifiers.builder()
              .add(Attributes.ARMOR,new AttributeModifier(id("ant_shell"),8,AttributeModifier.Operation.ADD_VALUE),EquipmentSlotGroup.HEAD)
              .add(Attributes.ARMOR_TOUGHNESS,new AttributeModifier(id("ant_plate"),3,AttributeModifier.Operation.ADD_VALUE),EquipmentSlotGroup.HEAD)
              .add(Attributes.KNOCKBACK_RESISTANCE,new AttributeModifier(id("ant_brace"),.1,AttributeModifier.Operation.ADD_VALUE),EquipmentSlotGroup.HEAD).build())));
    public void onInitialize(){
        BiomeModifications.addSpawn(BiomeSelectors.all(),MobCategory.CREATURE,ANT,1,1,1);
        CreativeModeTabEvents.modifyOutputEvent(ModItems.MIND_CONTROL_DOG_TAB_KEY).register(e->{e.accept(EGG);e.accept(HELMET);});
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(e->e.accept(HELMET));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(e->e.accept(EGG));
        CommandRegistrationCallback.EVENT.register((dispatcher,registries,env)->{
            var cmd=Commands.literal("ant_size");
            for(String key:List.of("up","down","reset","tiny","small","normal","large","giant")){
                cmd.then(Commands.literal(key).executes(context->Sizes.change(context.getSource().getPlayerOrException(),key)));
            }
            dispatcher.register(cmd);
        });
        ServerEntityEvents.ENTITY_LOAD.register((entity,w)->{
            if(entity instanceof Mob mob && Ant.undead(mob)){
                var selector=((MobGoals)mob).antTargets();
                if(selector.getAvailableGoals().stream().noneMatch(g->g.getGoal() instanceof HuntAnt))
                    selector.addGoal(2,new HuntAnt(mob));
            }
        });
        UseEntityCallback.EVENT.register((player,world,hand,e,hit)->{
            if(!(e instanceof Titan titan)||player.isSpectator()||!Sizes.tiny(player)||!titan.isAlive())return InteractionResult.PASS;
            if(player instanceof ServerPlayer p)Passage.request(p,titan);
            return InteractionResult.SUCCESS;
        });
        ServerLifecycleEvents.SERVER_STARTED.register(Passage::restore);
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((e,src)->{
            if(e instanceof Titan t)Passage.died(t);
        });
        ServerTickEvents.END_SERVER_TICK.register(Passage::tick);
    }
    static final class HuntAnt extends NearestAttackableTargetGoal<Ant>{
        HuntAnt(Mob m){super(m,Ant.class,true);}
    }
}
