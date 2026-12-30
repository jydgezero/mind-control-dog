package com.mindcontroldog.bistro;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

/**
 * Orchestrates "领域展开，67餐厅" triggered by {@link Clown67Entity} in exact requested order:
 * 1. Apply 5s Blindness (amplifier 0) and 20s Hunger III (amplifier 2) to the player.
 * 2. Show colorful bold title "领域展开，67餐厅" on the player's screen.
 * 3. Find the nearest 67餐厅 (or generate one in place if none exists), teleport the player
 *    in front of 67餐厅厨师, and discard the Clown.
 * 4. Buff 67餐厅厨师 with Resistance III (amplifier 2) and Speed II (amplifier 1).
 * 5. Display a 120-second sidebar scoreboard countdown on the right and warn the player to
 *    eat all curry plates on the tables within 120s, otherwise the Chef summons Wang Guards.
 * 6. If all curry plates are eaten in time, remove the Chef's buff effects and clear the timer;
 *    otherwise when the 120s timer expires, the Chef summons Wang Guards to attack the player.
 */
public final class DomainChallengeManager {
	public static final int CHALLENGE_DURATION_TICKS = 120 * 20;
	private static final String TIMER_OBJECTIVE = "mcd_domain_67";
	private static final ScoreHolder TIME_ROW = ScoreHolder.forNameOnly("§e剩余时间(秒)");
	private static final ScoreHolder CURRY_ROW = ScoreHolder.forNameOnly("§d剩余咖喱饭(盘)");

	private static final Map<UUID, ActiveChallenge> ACTIVE = new HashMap<>();

	private DomainChallengeManager() {
	}

	private static final class ActiveChallenge {
		final UUID playerUuid;
		final ServerLevel level;
		final UUID markerUuid;
		final UUID chefUuid;
		final BlockPos markerPos;
		int ticksRemaining;
		int lastDisplayedSeconds = -1;
		int lastDisplayedCurry = -1;

		ActiveChallenge(
			UUID playerUuid,
			ServerLevel level,
			UUID markerUuid,
			UUID chefUuid,
			BlockPos markerPos,
			int ticksRemaining
		) {
			this.playerUuid = playerUuid;
			this.level = level;
			this.markerUuid = markerUuid;
			this.chefUuid = chefUuid;
			this.markerPos = markerPos.immutable();
			this.ticksRemaining = ticksRemaining;
		}
	}

	public static MutableComponent buildRainbowDomainTitle() {
		String text = "领域展开，67餐厅";
		ChatFormatting[] colors = {
			ChatFormatting.RED,
			ChatFormatting.GOLD,
			ChatFormatting.YELLOW,
			ChatFormatting.GREEN,
			ChatFormatting.AQUA,
			ChatFormatting.BLUE,
			ChatFormatting.LIGHT_PURPLE,
			ChatFormatting.RED,
			ChatFormatting.GOLD
		};
		MutableComponent root = Component.empty();
		for (int i = 0; i < text.length(); i++) {
			String ch = text.substring(i, i + 1);
			root.append(Component.literal(ch).withStyle(colors[i % colors.length], ChatFormatting.BOLD));
		}
		return root;
	}

	public static void triggerDomainExpansion(ServerLevel level, Clown67Entity clown, ServerPlayer player) {
		// Step 1: Give player 5s Blindness 0 and 20s Hunger 3.
		player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 5 * 20, 0));
		player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 20 * 20, 2));

		// Step 2: Show colorful bold title "领域展开，67餐厅" on the player's screen.
		player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
		player.connection.send(new ClientboundSetTitleTextPacket(buildRainbowDomainTitle()));
		level.playSound(
			null,
			player.getX(),
			player.getY(),
			player.getZ(),
			SoundEvents.EVOKER_PREPARE_WOLOLO,
			SoundSource.HOSTILE,
			1.2F,
			0.95F
		);

		// Step 3: Locate nearest 67餐厅 (or generate in place if none exists), teleport player
		// directly in front of 67餐厅厨师, and discard the Clown.
		Restaurant67Placer.PlacedRestaurant restaurant =
			Restaurant67Placer.findNearestOrGenerateInPlace(level, player.blockPosition());
		if (restaurant == null) {
			clown.discard();
			return;
		}

		Marker marker = restaurant.marker();
		Actor chef = restaurant.chef();
		BlockPos markerPos = restaurant.markerPos();

		// Ensure the 4 tables have fresh curry plates ready for the 120s challenge.
		Restaurant67Placer.refillCurryPlates(level, marker);
		marker.addTag("guest_" + player.getUUID());

		double[] spot = Restaurant67Placer.computeFrontOfChefSpot(level, marker, chef);
		level.getChunk((int) Math.floor(spot[0]) >> 4, (int) Math.floor(spot[2]) >> 4);
		player.stopRiding();
		player.teleportTo(level, spot[0], spot[1], spot[2], Set.of(), (float) spot[3], 0.0F, true);
		player.setDeltaMovement(0.0D, 0.0D, 0.0D);
		player.fallDistance = 0.0D;

		level.sendParticles(
			ParticleTypes.WITCH,
			clown.getX(),
			clown.getY() + 1.0D,
			clown.getZ(),
			24,
			0.5D,
			0.8D,
			0.5D,
			0.05D
		);
		clown.discard();

		// Step 4: Buff 67餐厅厨师 with Resistance III and Speed II.
		chef.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, MobEffectInstance.INFINITE_DURATION, 2));
		chef.addEffect(new MobEffectInstance(MobEffects.SPEED, MobEffectInstance.INFINITE_DURATION, 1));
		level.sendParticles(
			ParticleTypes.ENCHANT,
			chef.getX(),
			chef.getY() + 1.2D,
			chef.getZ(),
			20,
			0.5D,
			0.7D,
			0.5D,
			0.2D
		);

		// Step 5: Start 120-second sidebar scoreboard countdown and remind the player.
		ActiveChallenge challenge = new ActiveChallenge(
			player.getUUID(),
			level,
			marker.getUUID(),
			chef.getUUID(),
			markerPos,
			CHALLENGE_DURATION_TICKS
		);
		ACTIVE.put(player.getUUID(), challenge);
		updateSidebar(level.getServer(), 120, Restaurant67Placer.countRemainingCurryPlates(level, markerPos));

		player.sendSystemMessage(
			Component.translatable("message.mindcontroldog.domain_67.reminder")
				.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
		);
	}

	public static void tick(ServerLevel level) {
		if (ACTIVE.isEmpty()) {
			return;
		}
		MinecraftServer server = level.getServer();
		boolean changed = false;

		Iterator<Map.Entry<UUID, ActiveChallenge>> it = ACTIVE.entrySet().iterator();
		while (it.hasNext()) {
			ActiveChallenge c = it.next().getValue();
			if (c.level != level) {
				continue;
			}

			ServerPlayer player = server.getPlayerList().getPlayer(c.playerUuid);
			if (player == null || !player.isAlive() || player.level() != level) {
				it.remove();
				changed = true;
				continue;
			}

			int remainingCurry = Restaurant67Placer.countRemainingCurryPlates(level, c.markerPos);
			Entity markerEnt = level.getEntity(c.markerUuid);
			boolean allEaten = remainingCurry == 0
				|| (markerEnt instanceof Marker marker && Dining.full(marker));

			Entity chefEnt = level.getEntity(c.chefUuid);
			Actor chef = chefEnt instanceof Actor a && a.isAlive() ? a : null;

			if (allEaten) {
				// Step 6a: All curry plates eaten -> remove Chef's Resistance & Speed buffs!
				if (chef != null) {
					chef.removeEffect(MobEffects.RESISTANCE);
					chef.removeEffect(MobEffects.SPEED);
				}
				level.playSound(
					null,
					player.getX(),
					player.getY(),
					player.getZ(),
					SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
					SoundSource.PLAYERS,
					1.0F,
					1.1F
				);
				player.sendSystemMessage(
					Component.translatable("message.mindcontroldog.domain_67.cleared")
						.withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)
				);
				it.remove();
				changed = true;
				continue;
			}

			c.ticksRemaining--;
			int secondsLeft = Math.max(0, (c.ticksRemaining + 19) / 20);
			if (secondsLeft != c.lastDisplayedSeconds || remainingCurry != c.lastDisplayedCurry) {
				c.lastDisplayedSeconds = secondsLeft;
				c.lastDisplayedCurry = remainingCurry;
				updateSidebar(server, secondsLeft, remainingCurry);
			}

			if (c.ticksRemaining <= 0) {
				// Step 6b: Timer expired -> 67餐厅厨师 summons Wang Guards to attack the player!
				player.sendSystemMessage(
					Component.translatable("message.mindcontroldog.domain_67.timeout")
						.withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
				);
				if (chef != null) {
					Actor.guards(level, chef, null, player);
					chef.hunt(player);
				} else {
					Actor.guards(level, player, null, player);
				}
				it.remove();
				changed = true;
			}
		}

		if (changed && ACTIVE.isEmpty()) {
			clearSidebar(server);
		}
	}

	private static void updateSidebar(MinecraftServer server, int secondsLeft, int remainingCurry) {
		ServerScoreboard sb = server.getScoreboard();
		Objective obj = sb.getObjective(TIMER_OBJECTIVE);
		if (obj == null) {
			obj = sb.addObjective(
				TIMER_OBJECTIVE,
				ObjectiveCriteria.DUMMY,
				Component.literal("§6§l领域展开 · 67餐厅"),
				ObjectiveCriteria.RenderType.INTEGER,
				false,
				null
			);
		}
		sb.setDisplayObjective(DisplaySlot.SIDEBAR, obj);
		sb.getOrCreatePlayerScore(TIME_ROW, obj).set(secondsLeft);
		sb.getOrCreatePlayerScore(CURRY_ROW, obj).set(remainingCurry);
	}

	public static void clearAll() {
		ACTIVE.clear();
	}

	private static void clearSidebar(MinecraftServer server) {
		ServerScoreboard sb = server.getScoreboard();
		Objective obj = sb.getObjective(TIMER_OBJECTIVE);
		if (obj != null) {
			sb.removeObjective(obj);
		}
	}
}
