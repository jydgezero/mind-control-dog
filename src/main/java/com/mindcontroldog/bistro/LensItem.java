package com.mindcontroldog.bistro;

import com.mindcontroldog.MindControlDogMod;
import com.mindcontroldog.registry.ModBlocks;
import com.mindcontroldog.registry.ModItems;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

public final class LensItem extends Item {
	static final int DURATION = 67 * 20;
	public static final Holder<MobEffect> AP = effect("ap", MobEffectCategory.BENEFICIAL, 0xffd648);
	static final Holder<MobEffect> DEFLECT = effect("deflect", MobEffectCategory.BENEFICIAL, 0x73ddff);
	static final Holder<MobEffect> REFLECTION = effect("reflection", MobEffectCategory.NEUTRAL, 0xbe98ff);
	static final Holder<MobEffect> SOBER = effect("sober", MobEffectCategory.HARMFUL, 0xff7489);
	static final Holder<MobEffect> CONFLICT = effect("conflict", MobEffectCategory.HARMFUL, 0xff9e58);

	private static Holder<MobEffect> effect(String name, MobEffectCategory type, int color) {
		return Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, MindControlDogMod.id(name),
			new MobEffect(type, color) {});
	}

	LensItem(Properties properties) {
		super(properties);
	}

	static Component line(String key, Object... args) {
		return Component.translatable("lens.mindcontroldog." + key, args);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> add, TooltipFlag flag) {
		for (int i = 0; i < 3; i++) add.accept(line("ap").copy().withStyle(ChatFormatting.GOLD));
		add.accept(line("hint").copy().withStyle(ChatFormatting.AQUA));
		add.accept(line("bind").copy().withStyle(ChatFormatting.LIGHT_PURPLE));
		add.accept(line("zero").copy().withStyle(ChatFormatting.GRAY));
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player.isShiftKeyDown() && hand == InteractionHand.MAIN_HAND
				&& player.getOffhandItem().is(net.minecraft.world.item.Items.PAPER)) {
			if (player instanceof ServerPlayer p) LensJournal.clearBonds(p);
			return InteractionResult.SUCCESS;
		}
		if (player instanceof ServerPlayer p) start(p, hand, false);
		return InteractionResult.SUCCESS;
	}

	private static void start(ServerPlayer p, InteractionHand hand, boolean laptop) {
		ItemStack stack = p.getItemInHand(hand);
		if (p.getCooldowns().isOnCooldown(stack)) return;
		p.getCooldowns().addCooldown(stack, DURATION);
		p.addEffect(new MobEffectInstance(REFLECTION, DURATION));
		if (laptop) {
			p.sendSystemMessage(line("warm"));
			LensDuet.enter(p);
			p.setTicksFrozen(0);
		}
		if (p.isShiftKeyDown()) {
			p.addEffect(new MobEffectInstance(SOBER, DURATION));
			p.addEffect(new MobEffectInstance(MobEffects.NAUSEA, DURATION, 1));
			p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, DURATION));
			p.sendSystemMessage(line("sober"));
		}
		p.sendSystemMessage(line("ap"));
		p.sendOverlayMessage(line("sorry"));
	}

	static void tick(ServerLevel level) {
		for (ServerPlayer p : level.players()) {
			if (!p.isAlive() || p.isSpectator()) continue;
			MobEffectInstance reflection = p.getEffect(REFLECTION);
			LensDuet.tick(p, reflection == null ? -1 : DURATION - reflection.getDuration());
			if (reflection != null) {
				int elapsed = DURATION - reflection.getDuration();
				if (elapsed == 60) p.sendOverlayMessage(line("excuse"));
				if (elapsed == 120 || elapsed == 140 || elapsed == 160) {
					p.connection.send(new ClientboundSetTitleTextPacket(line("count", (180 - elapsed) / 20)));
					level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY()+1, p.getZ(), 12, .4,.5,.4,.03);
				}
				if (elapsed == 180) finish(level, p);
				if (elapsed > 0 && elapsed % 200 == 0) p.sendOverlayMessage(line("zero"));
			}
			if (p.hasEffect(SOBER) && p.tickCount % 40 == 0) {
				level.sendParticles(ParticleTypes.ANGRY_VILLAGER, p.getX(), p.getEyeY(), p.getZ(), 2,.2,.1,.2,0);
				if (p.tickCount % 240 == 0) p.sendOverlayMessage(line("hehe"));
			}
			if (p.tickCount % 20 == 0) LensJournal.tick(level, p);
		}
	}

	private static void finish(ServerLevel level, ServerPlayer p) {
		p.addEffect(new MobEffectInstance(AP, DURATION));
		p.addEffect(new MobEffectInstance(DEFLECT, DURATION));
		level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, p.getX(), p.getY()+1, p.getZ(), 67,.6,.8,.6,.12);
		p.playSound(SoundEvents.PLAYER_LEVELUP, .7F, 1.2F);
		p.connection.send(new ClientboundSetSubtitleTextPacket(line("ap")));
		p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("φ 1 000 000").withStyle(ChatFormatting.GOLD)));
		p.sendOverlayMessage(line("score").copy().withStyle(ChatFormatting.GOLD));
		p.sendSystemMessage(line("ap").copy().withStyle(ChatFormatting.GOLD));
		for (Actor actor : level.getEntitiesOfClass(Actor.class, p.getBoundingBox().inflate(12))) {
			if (actor.getType() == Bistro.BOSS) {
				p.sendSystemMessage(line("teach", actor.getDisplayName()));
				break;
			}
		}
		p.sendSystemMessage(line("meow"));
		p.sendSystemMessage(line("ap"));
		LensJournal.record(p);
	}

	static void register() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> {
			if (amount > 0 && victim instanceof ServerPlayer p && p.hasEffect(DEFLECT)
					&& source.getEntity() instanceof Mob mob && p.level() instanceof ServerLevel level) {
				p.removeEffect(DEFLECT);
				mob.hurtServer(level, p.damageSources().thorns(p), amount);
				p.sendOverlayMessage(line("excuse"));
				return false;
			}
			return true;
		});
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (player.isSpectator()) return InteractionResult.PASS;
			ItemStack held = player.getItemInHand(hand);
			if (entity.getType() == Bistro.CHEF && held.is(ModItems.HAHA_COIN)) {
				if (player instanceof ServerPlayer p && level instanceof ServerLevel sl) trade(sl, p);
				return InteractionResult.SUCCESS;
			}
			if (held.is(Bistro.LENS) && entity instanceof Mob mob && mob.isAlive()) {
				if (player instanceof ServerPlayer p) LensJournal.interact(p, mob);
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (player.isSpectator() || !player.getItemInHand(hand).is(Bistro.LENS)
					|| !level.getBlockState(hit.getBlockPos()).is(ModBlocks.ASUS_TIANXUAN_LAPTOP)) {
				return InteractionResult.PASS;
			}
			if (player instanceof ServerPlayer p) start(p, hand, true);
			return InteractionResult.SUCCESS;
		});
	}

	private static void trade(ServerLevel level, ServerPlayer p) {
		if (Dining.centers(level, p.getBoundingBox().inflate(24,16,24)).stream().noneMatch(Dining::full)) {
			p.sendSystemMessage(line("meal"));
			return;
		}
		Inventory inv = p.getInventory();
		int price = 67;
		int coins = 0;
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			ItemStack stack = inv.getItem(i);
			if (stack.is(ModItems.HAHA_COIN)) coins += stack.getCount();
		}
		ItemStack off = p.getOffhandItem();
		if (off.is(ModItems.HAHA_COIN)) coins += off.getCount();
		if (coins < price) {
			p.sendSystemMessage(line("price", coins));
			return;
		}
		for (int i = 0; i < Inventory.INVENTORY_SIZE && price > 0; i++) {
			if (inv.getItem(i).is(ModItems.HAHA_COIN)) price -= inv.removeItem(i, price).getCount();
		}
		if (price > 0) off.split(price);
		ItemStack lens = new ItemStack(Bistro.LENS);
		if (!inv.add(lens)) p.spawnAtLocation(level, lens);
		p.inventoryMenu.broadcastChanges();
		p.sendSystemMessage(line("ap"));
	}
}
