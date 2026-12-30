package com.mindcontroldog.titan;

import com.mindcontroldog.MindControlDogMod;
import com.mindcontroldog.registry.ModItems;
import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.Weapon;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

public final class TitanPack implements ModInitializer {
    public static final EntityType<Titan> BOSS = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            MindControlDogMod.id("mie_jian_guo"),
            FabricEntityType.Builder.createMob(Titan::new, MobCategory.CREATURE, mob -> mob.defaultAttributes(Titan::attributes))
                    .sized(1.55F, 2.95F)
                    .eyeHeight(2.58F)
                    .clientTrackingRange(12)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, MindControlDogMod.id("mie_jian_guo")))
    );

    public static final EntityType<GunMu> GHOST = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            MindControlDogMod.id("gun_mu"),
            FabricEntityType.Builder.createMob(GunMu::new, MobCategory.MISC, mob -> mob.defaultAttributes(GunMu::attributes))
                    .sized(0.54F, 1.06F)
                    .eyeHeight(0.78F)
                    .clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, MindControlDogMod.id("gun_mu")))
    );

    public static final EntityType<GoldenHammer> HAMMER = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            MindControlDogMod.id("golden_hammer"),
            EntityType.Builder.of(GoldenHammer::new, MobCategory.MISC)
                    .sized(7.0F, 14.0F)
                    .noSave()
                    .noSummon()
                    .clientTrackingRange(12)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, MindControlDogMod.id("golden_hammer")))
    );

    public static final Item EGG = Registry.register(
            BuiltInRegistries.ITEM,
            MindControlDogMod.id("mie_jian_guo_spawn_egg"),
            new SpawnEggItem(
                    props("mie_jian_guo_spawn_egg")
                            .spawns(BOSS)
                            .dispensed(DispenseBehaviorIds.SPAWN_EGG)
            )
    );

    public static final Item GAUNTLET = Registry.register(
            BuiltInRegistries.ITEM,
            MindControlDogMod.id("infinity_gauntlet"),
            new Gauntlet(
                    props("infinity_gauntlet")
                            .stacksTo(1)
                            .rarity(Rarity.EPIC)
                            .fireResistant()
                            .component(DataComponents.WEAPON, new Weapon(0))
                            .component(DataComponents.LORE, new ItemLore(List.of(
                                    Component.translatable("titan.melee"),
                                    Component.translatable("titan.bind"),
                                    Component.translatable("titan.blink"),
                                    Component.translatable("titan.mind"),
                                    Component.translatable("titan.soul"),
                                    Component.translatable("titan.menu.hint")
                            )))
                            .attributes(
                                    ItemAttributeModifiers.builder()
                                            .add(
                                                    Attributes.ATTACK_DAMAGE,
                                                    new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 14.0D, AttributeModifier.Operation.ADD_VALUE),
                                                    EquipmentSlotGroup.MAINHAND
                                            )
                                            .add(
                                                    Attributes.ATTACK_SPEED,
                                                    new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -2.8D, AttributeModifier.Operation.ADD_VALUE),
                                                    EquipmentSlotGroup.MAINHAND
                                            )
                                            .build()
                            )
            )
    );

    public static final Item PYTHON = Registry.register(
            BuiltInRegistries.ITEM,
            MindControlDogMod.id("golden_python"),
            new Item(
                    props("golden_python")
                            .rarity(Rarity.RARE)
                            .component(DataComponents.LORE, new ItemLore(List.of(Component.translatable("titan.summon"))))
            ) {
                @Override
                public InteractionResult useOn(UseOnContext context) {
                    Player player = context.getPlayer();
                    BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
                    if (player == null || player.isSpectator() || !player.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand())) {
                        return InteractionResult.FAIL;
                    }
                    if (!(context.getLevel() instanceof ServerLevel level)) {
                        return InteractionResult.SUCCESS;
                    }
                    Titan boss = BOSS.create(level, EntitySpawnReason.MOB_SUMMONED);
                    Vec3 spawnPos = Vec3.atBottomCenterOf(pos);
                    if (boss == null || !Stones.safe(level, boss, spawnPos)) {
                        if (player instanceof ServerPlayer serverPlayer) {
                            serverPlayer.sendSystemMessage(Component.translatable("titan.no_space"), true);
                        }
                        return InteractionResult.FAIL;
                    }
                    boss.snapTo(spawnPos.x, spawnPos.y, spawnPos.z, player.getYRot() + 180.0F, 0.0F);
                    if (!level.addFreshEntity(boss)) {
                        return InteractionResult.FAIL;
                    }
                    Stones.gate(level, spawnPos, boss.getBbHeight(), true);
                    context.getItemInHand().consume(1, player);
                    return InteractionResult.SUCCESS;
                }
            }
    );

    static Item.Properties props(String name) {
        return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, MindControlDogMod.id(name)));
    }

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.serverboundPlay().register(GauntletModePayload.Select.TYPE, GauntletModePayload.Select.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GauntletModePayload.Sync.TYPE, GauntletModePayload.Sync.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(GauntletModePayload.Select.TYPE, (payload, context) ->
                context.server().execute(() -> Gauntlet.setSelectedSkill(context.player(), payload.skillId()))
        );
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            GauntletSkill skill = Gauntlet.getSelectedSkill(handler.player.getUUID());
            sender.sendPacket(new GauntletModePayload.Sync(skill.id()));
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> Gauntlet.clearPlayer(handler.player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> Gauntlet.clearAll());

        ServerTickEvents.END_LEVEL_TICK.register(RealityCage::tick);
        UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (player.isSpectator() || hand != InteractionHand.MAIN_HAND || !(entity instanceof LivingEntity living)) {
                return InteractionResult.PASS;
            }
            if (player.getItemInHand(hand).getItem() != GAUNTLET) {
                return InteractionResult.PASS;
            }
            return Gauntlet.cast(player, living, hand);
        });
        CreativeModeTabEvents.modifyOutputEvent(ModItems.MIND_CONTROL_DOG_TAB_KEY).register(out -> {
            out.accept(PYTHON);
            out.accept(GAUNTLET);
            out.accept(EGG);
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(out -> out.accept(EGG));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(out -> out.accept(GAUNTLET));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(out -> out.accept(PYTHON));
    }
}
