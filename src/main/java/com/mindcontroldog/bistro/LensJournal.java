package com.mindcontroldog.bistro;

import static com.mindcontroldog.bistro.LensItem.line;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

final class LensJournal {
	private static final String BOND = "mcd_lens_bond_";
	private static final String WEEK = "mcd_lens_week_";
	private static final String COUNT = "mcd_lens_ap_";
	private static final String TOTAL = "mcd_lens_total_";
	private static final String AUTHOR = "Lens / 67";
	private static final long WEEK_TICKS = 7L * 24000;

	static void clearBonds(ServerPlayer p) {
		for (String tag : List.copyOf(p.entityTags())) {
			if (tag.startsWith(BOND)) p.removeTag(tag);
		}
		p.removeEffect(LensItem.CONFLICT);
		p.sendSystemMessage(line("reset"));
	}

	static void interact(ServerPlayer player, Mob mob) {
		String tag = BOND + mob.getUUID();
		if (player.entityTags().contains(tag)) {
			if (player.isShiftKeyDown() && player.hasEffect(LensItem.SOBER)) {
				player.removeEffect(LensItem.SOBER);
				for (var type : List.of(MobEffects.NAUSEA, MobEffects.SLOWNESS)) {
					MobEffectInstance effect = player.getEffect(type);
					if (effect != null && effect.getDuration() <= LensItem.DURATION) {
						mob.addEffect(new MobEffectInstance(type, Math.min(600, effect.getDuration()), effect.getAmplifier()));
						player.removeEffect(type);
					}
				}
				player.sendSystemMessage(line("drunk", mob.getDisplayName()));
			} else if (player.isShiftKeyDown()) {
				player.removeTag(tag);
				player.sendSystemMessage(line("bye", mob.getDisplayName()));
			} else {
				player.sendSystemMessage(line("best", mob.getDisplayName()));
			}
			return;
		}
		long bonds = player.entityTags().stream().filter(s -> s.startsWith(BOND)).count();
		if (bonds >= 2) {
			player.sendSystemMessage(line("limit"));
			return;
		}
		if (!player.addTag(tag)) return;
		player.sendSystemMessage(line("only", mob.getDisplayName()));
		if (find(player, WEEK) == null) {
			ServerLevel level = (ServerLevel) player.level();
			ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
			book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(
				Filterable.passThrough("67 · Lens"), AUTHOR, 0,
				List.of(Filterable.passThrough(line("first", mob.getDisplayName()))), true));
			if (!player.getInventory().add(book)) player.spawnAtLocation(level, book);
			player.addTag(WEEK + level.getGameTime());
		}
	}

	static void tick(ServerLevel level, ServerPlayer player) {
		String week = find(player, WEEK);
		if (week == null) return;
		if (level.getGameTime() - number(week, WEEK) >= WEEK_TICKS) publish(level, player, week);
		List<Mob> nearby = new ArrayList<>(2);
		for (String tag : player.entityTags()) {
			if (!tag.startsWith(BOND)) continue;
			UUID id;
			try {
				id = UUID.fromString(tag.substring(BOND.length()));
			} catch (IllegalArgumentException ignored) {
				continue;
			}
			if (level.getEntity(id) instanceof Mob mob && mob.isAlive() && player.distanceToSqr(mob) <= 144) {
				nearby.add(mob);
			}
		}
		if (player.hasEffect(LensItem.CONFLICT)) return;
		if (nearby.size() >= 2 && nearby.get(0).distanceToSqr(nearby.get(1)) < 100) {
			player.addEffect(new MobEffectInstance(LensItem.CONFLICT, LensItem.DURATION));
			player.sendSystemMessage(line("conflict"));
			return;
		}
		for (Mob mob : nearby) {
			mob.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 50, 0, false, false));
			if (player.tickCount % 100 == 0) {
				level.sendParticles(ParticleTypes.HEART, mob.getX(), mob.getEyeY()+.3, mob.getZ(), 2,.2,.1,.2,0);
				player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60));
				mob.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60));
			}
		}
	}

	private static String find(ServerPlayer p, String prefix) {
		return p.entityTags().stream().filter(s -> s.startsWith(prefix)).findFirst().orElse(null);
	}

	private static long number(String tag, String prefix) {
		if (tag == null) return 0;
		try {
			return Long.parseLong(tag.substring(prefix.length()));
		} catch (NumberFormatException ignored) {
			return 0;
		}
	}

	static void record(ServerPlayer player) {
		String total = find(player, TOTAL);
		long completed = number(total, TOTAL) + 1;
		if (total != null) player.removeTag(total);
		player.addTag(TOTAL + completed);
		if (completed == 67) {
			List<Filterable<Component>> pages = new ArrayList<>();
			pages.add(Filterable.passThrough(line("sorry")));
			pages.add(Filterable.passThrough(line("zero")));
			while (pages.size() < 66) pages.add(Filterable.passThrough(line("ap")));
			pages.add(Filterable.passThrough(line("finale")));
			ItemStack letter = new ItemStack(Items.WRITTEN_BOOK);
			letter.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(
				Filterable.passThrough("21:48"), "Lens", 0, List.copyOf(pages), true));
			if (!player.getInventory().add(letter)) player.spawnAtLocation((ServerLevel) player.level(), letter);
			player.sendSystemMessage(line("finale"));
		}
		if (find(player, WEEK) == null) return;
		String count = find(player, COUNT);
		if (count != null) player.removeTag(count);
		player.addTag(COUNT + (number(count, COUNT) + 1));
	}

	private static void publish(ServerLevel level, ServerPlayer player, String week) {
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			ItemStack book = player.getInventory().getItem(i);
			WrittenBookContent content = book.get(DataComponents.WRITTEN_BOOK_CONTENT);
			if (content == null || !AUTHOR.equals(content.author())) continue;
			List<Filterable<Component>> pages = new ArrayList<>(content.pages());
			String count = find(player, COUNT);
			if (pages.size() >= 67) pages.remove(0);
			pages.add(Filterable.passThrough(line("weekly", number(count, COUNT))));
			book.set(DataComponents.WRITTEN_BOOK_CONTENT, content.withReplacedPages(pages));
			if (count != null) player.removeTag(count);
			player.removeTag(week);
			player.addTag(WEEK + level.getGameTime());
			player.sendSystemMessage(line("published"));
			return;
		}
	}
}
