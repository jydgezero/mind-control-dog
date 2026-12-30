package com.mindcontroldog.registry;

import com.mindcontroldog.MindControlDogMod;
import com.mindcontroldog.item.GaokaoPaperItem;
import com.mindcontroldog.item.GjnCabinItem;
import com.mindcontroldog.item.LawyerLetterItem;
import com.mindcontroldog.item.LingguangPromptNoteItem;
import com.mindcontroldog.item.MindControlDeviceItem;
import com.mindcontroldog.item.RedSausageItem;
import com.mindcontroldog.item.ScallionWrapItem;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.TooltipDisplay;

public final class ModItems {
	public static final Identifier MIND_CONTROL_DEVICE_ID = MindControlDogMod.id("mind_control_device");
	public static final ResourceKey<Item> MIND_CONTROL_DEVICE_KEY =
		ResourceKey.create(Registries.ITEM, MIND_CONTROL_DEVICE_ID);

	public static final Identifier RED_SAUSAGE_ID = MindControlDogMod.id("red_sausage");
	public static final ResourceKey<Item> RED_SAUSAGE_KEY =
		ResourceKey.create(Registries.ITEM, RED_SAUSAGE_ID);

	public static final Identifier SCALLION_WRAP_ID = MindControlDogMod.id("scallion_wrap");
	public static final ResourceKey<Item> SCALLION_WRAP_KEY =
		ResourceKey.create(Registries.ITEM, SCALLION_WRAP_ID);

	public static final Identifier HAHA_COIN_ID = MindControlDogMod.id("haha_coin");
	public static final ResourceKey<Item> HAHA_COIN_KEY =
		ResourceKey.create(Registries.ITEM, HAHA_COIN_ID);

	public static final Identifier HUMANITY_ID = MindControlDogMod.id("humanity");
	public static final ResourceKey<Item> HUMANITY_KEY =
		ResourceKey.create(Registries.ITEM, HUMANITY_ID);

	public static final Identifier ASUS_TIANXUAN_LAPTOP_ID = ModBlocks.ASUS_TIANXUAN_LAPTOP_ID;
	public static final ResourceKey<Item> ASUS_TIANXUAN_LAPTOP_KEY =
		ResourceKey.create(Registries.ITEM, ASUS_TIANXUAN_LAPTOP_ID);

	public static final Identifier PC_4060_ID = ModBlocks.PC_4060_ID;
	public static final ResourceKey<Item> PC_4060_KEY =
		ResourceKey.create(Registries.ITEM, PC_4060_ID);

	public static final Identifier PC_MONITOR_ID = ModBlocks.PC_MONITOR_ID;
	public static final ResourceKey<Item> PC_MONITOR_KEY =
		ResourceKey.create(Registries.ITEM, PC_MONITOR_ID);

	public static final Identifier GAOKAO_PAPER_ID = ModBlocks.GAOKAO_PAPER_ID;
	public static final ResourceKey<Item> GAOKAO_PAPER_KEY =
		ResourceKey.create(Registries.ITEM, GAOKAO_PAPER_ID);

	public static final Identifier GJN_CABIN_ID = MindControlDogMod.id("gjn_cabin");
	public static final ResourceKey<Item> GJN_CABIN_KEY =
		ResourceKey.create(Registries.ITEM, GJN_CABIN_ID);

	public static final Identifier LINGGUANG_PROMPT_NOTE_ID = MindControlDogMod.id("lingguang_prompt_note");
	public static final ResourceKey<Item> LINGGUANG_PROMPT_NOTE_KEY =
		ResourceKey.create(Registries.ITEM, LINGGUANG_PROMPT_NOTE_ID);

	public static final Identifier LAWYER_LETTER_ID = MindControlDogMod.id("lawyer_letter");
	public static final ResourceKey<Item> LAWYER_LETTER_KEY =
		ResourceKey.create(Registries.ITEM, LAWYER_LETTER_ID);

	public static final Identifier MIND_CONTROL_DOG_SPAWN_EGG_ID = MindControlDogMod.id("mind_control_dog_spawn_egg");
	public static final ResourceKey<Item> MIND_CONTROL_DOG_SPAWN_EGG_KEY =
		ResourceKey.create(Registries.ITEM, MIND_CONTROL_DOG_SPAWN_EGG_ID);

	public static final Identifier TAN_ZHAN_SPAWN_EGG_ID = MindControlDogMod.id("tan_zhan_spawn_egg");
	public static final ResourceKey<Item> TAN_ZHAN_SPAWN_EGG_KEY =
		ResourceKey.create(Registries.ITEM, TAN_ZHAN_SPAWN_EGG_ID);

	public static final Identifier ZHANG_CHENYU_SPAWN_EGG_ID = MindControlDogMod.id("zhang_chenyu_spawn_egg");
	public static final ResourceKey<Item> ZHANG_CHENYU_SPAWN_EGG_KEY =
		ResourceKey.create(Registries.ITEM, ZHANG_CHENYU_SPAWN_EGG_ID);

	public static final Identifier SHANDONG_PERSON_SPAWN_EGG_ID = MindControlDogMod.id("shandong_person_spawn_egg");
	public static final ResourceKey<Item> SHANDONG_PERSON_SPAWN_EGG_KEY =
		ResourceKey.create(Registries.ITEM, SHANDONG_PERSON_SPAWN_EGG_ID);

	public static final Identifier YI_SHU_SPAWN_EGG_ID = MindControlDogMod.id("yi_shu_spawn_egg");
	public static final ResourceKey<Item> YI_SHU_SPAWN_EGG_KEY =
		ResourceKey.create(Registries.ITEM, YI_SHU_SPAWN_EGG_ID);

	public static final Identifier GUO_JIANING_SPAWN_EGG_ID = MindControlDogMod.id("guo_jianing_spawn_egg");
	public static final ResourceKey<Item> GUO_JIANING_SPAWN_EGG_KEY =
		ResourceKey.create(Registries.ITEM, GUO_JIANING_SPAWN_EGG_ID);

	public static final Identifier LINGGUANG_ROBOT_SPAWN_EGG_ID = MindControlDogMod.id("lingguang_robot_spawn_egg");
	public static final ResourceKey<Item> LINGGUANG_ROBOT_SPAWN_EGG_KEY =
		ResourceKey.create(Registries.ITEM, LINGGUANG_ROBOT_SPAWN_EGG_ID);

	public static final Identifier MIND_CONTROL_DOG_TAB_ID = MindControlDogMod.id("mind_control_dog");
	public static final ResourceKey<CreativeModeTab> MIND_CONTROL_DOG_TAB_KEY =
		ResourceKey.create(Registries.CREATIVE_MODE_TAB, MIND_CONTROL_DOG_TAB_ID);

	public static final Item MIND_CONTROL_DEVICE = Registry.register(
		BuiltInRegistries.ITEM,
		MIND_CONTROL_DEVICE_ID,
		new MindControlDeviceItem(
			new Item.Properties()
				.setId(MIND_CONTROL_DEVICE_KEY)
				.stacksTo(1)
				.rarity(Rarity.RARE)
		)
	);

	public static final Item RED_SAUSAGE = Registry.register(
		BuiltInRegistries.ITEM,
		RED_SAUSAGE_ID,
		new RedSausageItem(
			new Item.Properties()
				.setId(RED_SAUSAGE_KEY)
				.stacksTo(1)
				.rarity(Rarity.UNCOMMON)
		)
	);

	public static final Item SCALLION_WRAP = Registry.register(
		BuiltInRegistries.ITEM,
		SCALLION_WRAP_ID,
		new ScallionWrapItem(
			new Item.Properties()
				.setId(SCALLION_WRAP_KEY)
				.food(ScallionWrapItem.FOOD_PROPERTIES, Consumables.DEFAULT_FOOD)
				.rarity(Rarity.UNCOMMON)
		)
	);

	public static final Item HAHA_COIN = Registry.register(
		BuiltInRegistries.ITEM,
		HAHA_COIN_ID,
		new Item(
			new Item.Properties()
				.setId(HAHA_COIN_KEY)
				.stacksTo(64)
				.rarity(Rarity.UNCOMMON)
		) {
			@Override
			public void appendHoverText(
				ItemStack stack,
				TooltipContext context,
				TooltipDisplay tooltipDisplay,
				Consumer<Component> tooltipAdder,
				TooltipFlag flag
			) {
				tooltipAdder.accept(
					Component.translatable("tooltip.mindcontroldog.haha_coin.use").withStyle(ChatFormatting.GOLD)
				);
			}
		}
	);

	public static final Item HUMANITY = Registry.register(
		BuiltInRegistries.ITEM,
		HUMANITY_ID,
		new Item(
			new Item.Properties()
				.setId(HUMANITY_KEY)
				.stacksTo(1)
				.rarity(Rarity.RARE)
		) {
			@Override
			public void appendHoverText(
				ItemStack stack,
				TooltipContext context,
				TooltipDisplay tooltipDisplay,
				Consumer<Component> tooltipAdder,
				TooltipFlag flag
			) {
				tooltipAdder.accept(
					Component.translatable("tooltip.mindcontroldog.humanity.effect").withStyle(ChatFormatting.AQUA)
				);
			}
		}
	);

	public static final Item ASUS_TIANXUAN_LAPTOP = Registry.register(
		BuiltInRegistries.ITEM,
		ASUS_TIANXUAN_LAPTOP_ID,
		new BlockItem(
			ModBlocks.ASUS_TIANXUAN_LAPTOP,
			new Item.Properties()
				.setId(ASUS_TIANXUAN_LAPTOP_KEY)
				.useBlockDescriptionPrefix()
				.rarity(Rarity.UNCOMMON)
		)
	);

	public static final Item PC_4060 = Registry.register(
		BuiltInRegistries.ITEM,
		PC_4060_ID,
		new BlockItem(
			ModBlocks.PC_4060,
			new Item.Properties()
				.setId(PC_4060_KEY)
				.useBlockDescriptionPrefix()
				.rarity(Rarity.UNCOMMON)
		)
	);

	public static final Item PC_MONITOR = Registry.register(
		BuiltInRegistries.ITEM,
		PC_MONITOR_ID,
		new BlockItem(
			ModBlocks.PC_MONITOR,
			new Item.Properties()
				.setId(PC_MONITOR_KEY)
				.useBlockDescriptionPrefix()
				.rarity(Rarity.UNCOMMON)
		)
	);

	public static final Item GAOKAO_PAPER = Registry.register(
		BuiltInRegistries.ITEM,
		GAOKAO_PAPER_ID,
		new GaokaoPaperItem(
			ModBlocks.GAOKAO_PAPER,
			new Item.Properties()
				.setId(GAOKAO_PAPER_KEY)
				.useBlockDescriptionPrefix()
				.rarity(Rarity.UNCOMMON)
		)
	);

	public static final Item GJN_CABIN = Registry.register(
		BuiltInRegistries.ITEM,
		GJN_CABIN_ID,
		new GjnCabinItem(
			new Item.Properties()
				.setId(GJN_CABIN_KEY)
				.stacksTo(16)
				.rarity(Rarity.RARE)
		)
	);

	public static final Item LINGGUANG_PROMPT_NOTE = Registry.register(
		BuiltInRegistries.ITEM,
		LINGGUANG_PROMPT_NOTE_ID,
		new LingguangPromptNoteItem(
			new Item.Properties()
				.setId(LINGGUANG_PROMPT_NOTE_KEY)
				.stacksTo(64)
				.rarity(Rarity.UNCOMMON)
		)
	);

	public static final Item LAWYER_LETTER = Registry.register(
		BuiltInRegistries.ITEM,
		LAWYER_LETTER_ID,
		new LawyerLetterItem(
			new Item.Properties()
				.setId(LAWYER_LETTER_KEY)
				.stacksTo(64)
				.rarity(Rarity.RARE)
		)
	);

	public static final Item MIND_CONTROL_DOG_SPAWN_EGG = Registry.register(
		BuiltInRegistries.ITEM,
		MIND_CONTROL_DOG_SPAWN_EGG_ID,
		new SpawnEggItem(
			new Item.Properties()
				.setId(MIND_CONTROL_DOG_SPAWN_EGG_KEY)
				.spawns(ModEntities.MIND_CONTROL_DOG)
				.dispensed(DispenseBehaviorIds.SPAWN_EGG)
		)
	);

	public static final Item TAN_ZHAN_SPAWN_EGG = Registry.register(
		BuiltInRegistries.ITEM,
		TAN_ZHAN_SPAWN_EGG_ID,
		new SpawnEggItem(
			new Item.Properties()
				.setId(TAN_ZHAN_SPAWN_EGG_KEY)
				.spawns(ModEntities.TAN_ZHAN)
				.dispensed(DispenseBehaviorIds.SPAWN_EGG)
		)
	);

	public static final Item ZHANG_CHENYU_SPAWN_EGG = Registry.register(
		BuiltInRegistries.ITEM,
		ZHANG_CHENYU_SPAWN_EGG_ID,
		new SpawnEggItem(
			new Item.Properties()
				.setId(ZHANG_CHENYU_SPAWN_EGG_KEY)
				.spawns(ModEntities.ZHANG_CHENYU)
				.dispensed(DispenseBehaviorIds.SPAWN_EGG)
		)
	);

	public static final Item SHANDONG_PERSON_SPAWN_EGG = Registry.register(
		BuiltInRegistries.ITEM,
		SHANDONG_PERSON_SPAWN_EGG_ID,
		new SpawnEggItem(
			new Item.Properties()
				.setId(SHANDONG_PERSON_SPAWN_EGG_KEY)
				.spawns(ModEntities.SHANDONG_PERSON)
				.dispensed(DispenseBehaviorIds.SPAWN_EGG)
		)
	);

	public static final Item YI_SHU_SPAWN_EGG = Registry.register(
		BuiltInRegistries.ITEM,
		YI_SHU_SPAWN_EGG_ID,
		new SpawnEggItem(
			new Item.Properties()
				.setId(YI_SHU_SPAWN_EGG_KEY)
				.spawns(ModEntities.YI_SHU)
				.dispensed(DispenseBehaviorIds.SPAWN_EGG)
		)
	);

	public static final Item GUO_JIANING_SPAWN_EGG = Registry.register(
		BuiltInRegistries.ITEM,
		GUO_JIANING_SPAWN_EGG_ID,
		new SpawnEggItem(
			new Item.Properties()
				.setId(GUO_JIANING_SPAWN_EGG_KEY)
				.spawns(ModEntities.GUO_JIANING)
				.dispensed(DispenseBehaviorIds.SPAWN_EGG)
		)
	);

	public static final Item LINGGUANG_ROBOT_SPAWN_EGG = Registry.register(
		BuiltInRegistries.ITEM,
		LINGGUANG_ROBOT_SPAWN_EGG_ID,
		new SpawnEggItem(
			new Item.Properties()
				.setId(LINGGUANG_ROBOT_SPAWN_EGG_KEY)
				.spawns(ModEntities.LINGGUANG_ROBOT)
				.dispensed(DispenseBehaviorIds.SPAWN_EGG)
		)
	);

	public static final CreativeModeTab MIND_CONTROL_DOG_TAB = Registry.register(
		BuiltInRegistries.CREATIVE_MODE_TAB,
		MIND_CONTROL_DOG_TAB_KEY,
		FabricCreativeModeTab.builder()
			.icon(() -> new ItemStack(MIND_CONTROL_DEVICE))
			.title(Component.translatable("itemGroup.mindcontroldog.main"))
			.displayItems((params, output) -> {
				output.accept(MIND_CONTROL_DEVICE);
				output.accept(RED_SAUSAGE);
				output.accept(SCALLION_WRAP);
				output.accept(HAHA_COIN);
				output.accept(HUMANITY);
				output.accept(ASUS_TIANXUAN_LAPTOP);
				output.accept(PC_4060);
				output.accept(PC_MONITOR);
				output.accept(GAOKAO_PAPER);
				output.accept(GJN_CABIN);
				output.accept(LINGGUANG_PROMPT_NOTE);
				output.accept(LAWYER_LETTER);
				output.accept(MIND_CONTROL_DOG_SPAWN_EGG);
				output.accept(TAN_ZHAN_SPAWN_EGG);
				output.accept(ZHANG_CHENYU_SPAWN_EGG);
				output.accept(SHANDONG_PERSON_SPAWN_EGG);
				output.accept(YI_SHU_SPAWN_EGG);
				output.accept(GUO_JIANING_SPAWN_EGG);
				output.accept(LINGGUANG_ROBOT_SPAWN_EGG);
			})
			.build()
	);

	private ModItems() {
	}

	public static void initialize() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
			.register(entries -> {
				entries.accept(MIND_CONTROL_DEVICE);
				entries.accept(GJN_CABIN);
				entries.accept(LINGGUANG_PROMPT_NOTE);
				entries.accept(LAWYER_LETTER);
			});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT)
			.register(entries -> entries.accept(MIND_CONTROL_DEVICE));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FOOD_AND_DRINKS)
			.register(entries -> {
				entries.accept(RED_SAUSAGE);
				entries.accept(SCALLION_WRAP);
			});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS)
			.register(entries -> {
				entries.accept(HAHA_COIN);
				entries.accept(HUMANITY);
				entries.accept(GAOKAO_PAPER);
				entries.accept(LINGGUANG_PROMPT_NOTE);
				entries.accept(LAWYER_LETTER);
			});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS)
			.register(entries -> {
				entries.accept(ASUS_TIANXUAN_LAPTOP);
				entries.accept(PC_4060);
				entries.accept(PC_MONITOR);
				entries.accept(GAOKAO_PAPER);
			});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS)
			.register(entries -> {
				entries.accept(MIND_CONTROL_DOG_SPAWN_EGG);
				entries.accept(TAN_ZHAN_SPAWN_EGG);
				entries.accept(ZHANG_CHENYU_SPAWN_EGG);
				entries.accept(SHANDONG_PERSON_SPAWN_EGG);
				entries.accept(YI_SHU_SPAWN_EGG);
				entries.accept(GUO_JIANING_SPAWN_EGG);
				entries.accept(LINGGUANG_ROBOT_SPAWN_EGG);
			});
	}
}
