package com.mindcontroldog.bistro;

import static com.mindcontroldog.bistro.LensItem.line;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;

/** One short round per participant. Only players who used a laptop can be paired. */
final class LensDuet {
	private static final Map<ServerPlayer, LensDuet> ROUNDS = new WeakHashMap<>();
	private final long start;
	private LensDuet partner;
	private int hits;

	private LensDuet(long start) {
		this.start = start;
	}

	static void enter(ServerPlayer player) {
		long time = player.level().getGameTime();
		LensDuet round = new LensDuet(time);
		for (var entry : ROUNDS.entrySet()) {
			ServerPlayer other = entry.getKey();
			LensDuet candidate = entry.getValue();
			if (other != player && other.level() == player.level() && player.distanceToSqr(other) <= 36
					&& candidate.partner == null && time >= candidate.start && time - candidate.start <= 40) {
				round.partner = candidate;
				candidate.partner = round;
				other.sendSystemMessage(line("paired", player.getDisplayName()));
				player.sendSystemMessage(line("paired", other.getDisplayName()));
				break;
			}
		}
		ROUNDS.put(player, round);
		player.sendSystemMessage(line("duet"));
	}

	static void tick(ServerPlayer player, int elapsed) {
		LensDuet round = ROUNDS.get(player);
		if (round == null) return;
		if (elapsed < 0 || elapsed >= 180) {
			ROUNDS.remove(player);
			return;
		}
		if (elapsed == 40 || elapsed == 80 || elapsed == 120) {
			player.sendOverlayMessage(line(elapsed == 80 ? "stand" : "sneak"));
		}
		if (elapsed == 55 || elapsed == 95 || elapsed == 135) {
			if (player.isShiftKeyDown() == (elapsed != 95)) round.hits++;
		}
		if (elapsed == 179) {
			player.sendSystemMessage(line("result", round.hits, round.partner == null ? 2 : round.partner.hits));
			player.sendSystemMessage(line("duel"));
			player.sendSystemMessage(line("wrong"));
		}
	}
}
