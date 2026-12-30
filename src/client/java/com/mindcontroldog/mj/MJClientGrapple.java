package com.mindcontroldog.mj;

import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;

/**
 * Client-side state tracker for MJ's Dominant Hand (`mj_hand`) left-click spider-silk grapple.
 * - Detects left-click press/hold/release while holding `mj_hand` in the main hand.
 * - Tracks which players currently have an active {@link MJGrappleHookEntity} so 3rd-person
 *   MJ swing animation works for both local and remote players.
 */
public final class MJClientGrapple {
	private static final Set<Integer> GRAPPLING_PLAYER_IDS = new HashSet<>();
	private static boolean clientHolding;
	private static boolean serverActive;
	private static int cooldownTicks;

	private MJClientGrapple() {
	}

	public static boolean isHoldingMjHand(LocalPlayer player) {
		return player != null
			&& !player.isSpectator()
			&& player.getMainHandItem().is(MJPack.HAND);
	}

	public static boolean shouldSuppressVanillaAttack(Minecraft mc) {
		return mc != null
			&& mc.player != null
			&& mc.gui.screen() == null
			&& isHoldingMjHand(mc.player);
	}

	public static boolean isPlayerGrappling(int entityId) {
		return GRAPPLING_PLAYER_IDS.contains(entityId);
	}

	public static boolean isLocalPlayerGrappling() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			return false;
		}
		return serverActive || GRAPPLING_PLAYER_IDS.contains(mc.player.getId());
	}

	public static int getCooldownTicks() {
		return cooldownTicks;
	}

	public static void onServerSync(boolean active, int cdTicks) {
		serverActive = active;
		if (!active) {
			clientHolding = false;
		}
		if (cdTicks > 0) {
			cooldownTicks = cdTicks;
		}
	}

	public static void clear() {
		GRAPPLING_PLAYER_IDS.clear();
		clientHolding = false;
		serverActive = false;
		cooldownTicks = 0;
	}

	public static void clientTick(Minecraft mc) {
		if (cooldownTicks > 0) {
			cooldownTicks--;
		}
		GRAPPLING_PLAYER_IDS.clear();
		if (mc.level != null) {
			for (Entity e : mc.level.entitiesForRendering()) {
				if (e instanceof MJGrappleHookEntity hook && !hook.isRemoved()) {
					int ownerId = hook.getOwnerEntityId();
					if (ownerId >= 0) {
						GRAPPLING_PLAYER_IDS.add(ownerId);
					}
				}
			}
		}

		LocalPlayer player = mc.player;
		if (player == null || mc.level == null) {
			clear();
			return;
		}

		boolean canUse = mc.gui.screen() == null && isHoldingMjHand(player);
		boolean attackDown = canUse && mc.options.keyAttack.isDown();

		if (attackDown) {
			if (!clientHolding && !serverActive && cooldownTicks <= 0) {
				clientHolding = true;
				ClientPlayNetworking.send(new MJGrapplePayload.Action(true));
			}
		} else {
			if (clientHolding || serverActive) {
				clientHolding = false;
				serverActive = false;
				ClientPlayNetworking.send(new MJGrapplePayload.Action(false));
			}
		}
	}

	/**
	 * Renders a subtle spider-silk grapple status / 1-second cooldown bar just below the crosshair
	 * when holding MJ's Dominant Hand.
	 */
	public static void renderHud(GuiGraphicsExtractor graphics) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || !isHoldingMjHand(mc.player)) {
			return;
		}
		boolean active = isLocalPlayerGrappling();
		if (!active && cooldownTicks <= 0) {
			return;
		}
		int cx = graphics.guiWidth() / 2;
		int cy = graphics.guiHeight() / 2 + 14;
		Font font = mc.font;
		if (active) {
			if (font != null) {
				graphics.centeredText(font, "§f§l蛛丝牵引中...", cx, cy, 0xFFFFFFFF);
			}
		} else if (cooldownTicks > 0) {
			int barW = 36;
			int barH = 3;
			int x = cx - barW / 2;
			float ratio = 1.0F - Math.clamp(cooldownTicks / (float) MJGrappleManager.COOLDOWN_TICKS, 0.0F, 1.0F);
			graphics.fill(x - 1, cy - 1, x + barW + 1, cy + barH + 1, 0xAA000000);
			graphics.fill(x, cy, x + Math.round(barW * ratio), cy + barH, 0xFF8EEBFF);
		}
	}
}
