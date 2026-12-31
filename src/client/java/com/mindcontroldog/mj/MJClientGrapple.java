package com.mindcontroldog.mj;

import com.mindcontroldog.mixin.EntityAccessor;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Client-side controller for MJ's Dominant Hand (`mj_hand`) Spider-Man web swinging, clinging, and HUD.
 * Runs smooth local pendulum + WASD pump + Space reel-in + Shift rappel + non-disconnecting block-cling
 * physics at START_CLIENT_TICK (before LocalPlayer.aiStep/travel) so ground friction and gravity never stall
 * entity zip approaches or block swings.
 */
public final class MJClientGrapple {
	private static final Map<Integer, MJGrappleHookEntity> HOOKS_BY_OWNER = new HashMap<>();
	private static boolean clientHolding;
	private static boolean serverActive;
	private static boolean tappedThisTick;
	private static int cooldownTicks;
	private static int activeHookEntityId = -1;
	private static double localRopeLength = 6.0D;
	private static boolean localClinging;
	private static boolean localBlockAnchor = true;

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
			&& (isHoldingMjHand(mc.player) || MJClientCombo.isLocalPlayerInCombo());
	}

	/**
	 * Called from {@code MinecraftMixin.startAttack} so even a single quick left-click tap
	 * on a nearby mob sends {@code Action(true)} immediately on the same tick instead of dropping.
	 */
	public static void onAttackPressed(Minecraft mc) {
		if (mc == null || mc.player == null || mc.level == null || mc.gui.screen() != null) {
			return;
		}
		if (!isHoldingMjHand(mc.player) || MJClientCombo.isLocalPlayerInCombo()) {
			return;
		}
		if (!clientHolding && !serverActive && cooldownTicks <= 0) {
			clientHolding = true;
			tappedThisTick = true;
			ClientPlayNetworking.send(new MJGrapplePayload.Action(true));
		}
	}

	public static boolean isPlayerGrappling(int entityId) {
		return HOOKS_BY_OWNER.containsKey(entityId);
	}

	@Nullable
	public static MJGrappleHookEntity getHookForPlayer(int entityId) {
		return HOOKS_BY_OWNER.get(entityId);
	}

	public static boolean isLocalPlayerGrappling() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			return false;
		}
		return serverActive || HOOKS_BY_OWNER.containsKey(mc.player.getId());
	}

	public static boolean isLocalPlayerClinging() {
		return isLocalPlayerGrappling() && localClinging;
	}

	public static int getCooldownTicks() {
		return cooldownTicks;
	}

	public static void onServerSync(boolean active, int cdTicks) {
		serverActive = active;
		if (!active) {
			clientHolding = false;
			tappedThisTick = false;
			activeHookEntityId = -1;
			localClinging = false;
		}
		if (cdTicks > 0) {
			cooldownTicks = cdTicks;
		}
	}

	public static void onComboStarted() {
		clientHolding = false;
		serverActive = false;
		tappedThisTick = false;
		activeHookEntityId = -1;
		localClinging = false;
	}

	public static void onComboEnded() {
		clientHolding = false;
		serverActive = false;
		tappedThisTick = false;
		activeHookEntityId = -1;
		localClinging = false;
	}

	public static void clear() {
		HOOKS_BY_OWNER.clear();
		clientHolding = false;
		serverActive = false;
		tappedThisTick = false;
		cooldownTicks = 0;
		activeHookEntityId = -1;
		localRopeLength = 6.0D;
		localClinging = false;
		localBlockAnchor = true;
	}

	private static void refreshHooks(Minecraft mc) {
		HOOKS_BY_OWNER.clear();
		if (mc.level != null) {
			for (Entity e : mc.level.entitiesForRendering()) {
				if (e instanceof MJGrappleHookEntity hook && !hook.isRemoved()) {
					int ownerId = hook.getOwnerEntityId();
					if (ownerId >= 0) {
						HOOKS_BY_OWNER.put(ownerId, hook);
					}
				}
			}
		}
	}

	/**
	 * Runs at START_CLIENT_TICK BEFORE {@code LocalPlayer.aiStep()} and {@code Player.travel()}.
	 * Drives both the Spider-Man aerial slam combo and web swinging / entity web-strike zip cleanly!
	 */
	public static void clientPreTick(Minecraft mc) {
		refreshHooks(mc);

		LocalPlayer player = mc.player;
		if (player == null || mc.level == null) {
			clear();
			MJClientCombo.clear(mc);
			return;
		}

		// Drive cinematic combo motion first; while in combo, suppress new grapple inputs
		MJClientCombo.preTick(mc);
		if (MJClientCombo.isLocalPlayerInCombo()) {
			return;
		}

		boolean canUse = mc.gui.screen() == null && isHoldingMjHand(player);
		boolean attackDown = canUse && mc.options.keyAttack.isDown();

		if (attackDown) {
			tappedThisTick = false;
			if (!clientHolding && !serverActive && cooldownTicks <= 0) {
				clientHolding = true;
				ClientPlayNetworking.send(new MJGrapplePayload.Action(true));
			}
		} else if (tappedThisTick) {
			// Give a single-tick grace for a crisp quick left-click tap so the server packet isn't immediately cancelled
			tappedThisTick = false;
		} else {
			if (clientHolding || serverActive) {
				// Spider-Man swing release catapult when letting go mid-swing at speed!
				if (localBlockAnchor && !localClinging) {
					Vec3 vel = player.getDeltaMovement();
					double horizSpeed = Math.hypot(vel.x, vel.z);
					if (horizSpeed > 0.42D) {
						double boostY = vel.y > -0.15D ? Math.min(0.95D, vel.y + 0.14D) : vel.y;
						player.setDeltaMovement(vel.x * 1.07D, boostY, vel.z * 1.07D);
					}
				}
				clientHolding = false;
				serverActive = false;
				activeHookEntityId = -1;
				localClinging = false;
				ClientPlayNetworking.send(new MJGrapplePayload.Action(false));
			}
		}

		// Apply movie-style Spider-Man pendulum / reel / rappel / cling / entity-zip physics BEFORE travel()!
		MJGrappleHookEntity localHook = HOOKS_BY_OWNER.get(player.getId());
		if (localHook != null && (clientHolding || serverActive)) {
			if (activeHookEntityId != localHook.getId()) {
				activeHookEntityId = localHook.getId();
				localRopeLength = localHook.getRopeLength();
			}
			localBlockAnchor = localHook.isBlockAnchor();
			applyLocalSwingPhysics(mc, player, localHook);
		} else {
			activeHookEntityId = -1;
			localClinging = false;
		}
	}

	/**
	 * Runs at END_CLIENT_TICK for cooldown decrement, hook cache refresh, and combo stale timeout.
	 */
	public static void clientPostTick(Minecraft mc) {
		if (cooldownTicks > 0) {
			cooldownTicks--;
		}
		refreshHooks(mc);
		MJClientCombo.postTick(mc);
	}

	private static void applyLocalSwingPhysics(Minecraft mc, LocalPlayer player, MJGrappleHookEntity hook) {
		Vec3 playerCenter = player.position().add(0.0D, 1.35D, 0.0D);
		Vec3 anchor = hook.position();

		Vec3 look = player.getLookAngle();
		Vec3 lookHoriz = new Vec3(look.x, 0.0D, look.z);
		if (lookHoriz.lengthSqr() < 1.0E-4D) {
			float yawRad = (float) Math.toRadians(player.getYRot());
			lookHoriz = new Vec3(-Math.sin(yawRad), 0.0D, Math.cos(yawRad));
		} else {
			lookHoriz = lookHoriz.normalize();
		}
		Vec3 lookRight = new Vec3(-lookHoriz.z, 0.0D, lookHoriz.x);

		float inputForward = (mc.options.keyUp.isDown() ? 1.0F : 0.0F) - (mc.options.keyDown.isDown() ? 1.0F : 0.0F);
		float inputStrafe = (mc.options.keyRight.isDown() ? 1.0F : 0.0F) - (mc.options.keyLeft.isDown() ? 1.0F : 0.0F);
		boolean reelIn = mc.options.keyJump.isDown();
		boolean reelOut = mc.options.keyShift.isDown();

		MJSwingPhysics.SwingStep step = MJSwingPhysics.step(
			playerCenter,
			player.getDeltaMovement(),
			anchor,
			localRopeLength,
			hook.isBlockAnchor(),
			lookHoriz,
			lookRight,
			inputForward,
			inputStrafe,
			reelIn,
			reelOut,
			player.onGround()
		);

		localRopeLength = step.ropeLength();
		localClinging = step.clinging();
		((EntityAccessor) player).mindcontroldog$setStuckSpeedMultiplier(Vec3.ZERO);
		if ((!hook.isBlockAnchor() || step.clinging()) && step.velocity().y > 0.18D) {
			player.setOnGround(false);
		}
		player.setDeltaMovement(step.velocity());
		player.resetFallDistance();
	}

	/**
	 * Renders Spider-Man web swing / block cling / aerial combo status and 1-second cooldown bar below the crosshair.
	 */
	public static void renderHud(GuiGraphicsExtractor graphics) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			return;
		}
		int cx = graphics.guiWidth() / 2;
		int cy = graphics.guiHeight() / 2 + 14;
		Font font = mc.font;

		MJClientCombo.Entry combo = MJClientCombo.getLocalEntry();
		if (combo != null && font != null) {
			String label = switch (combo.phase) {
				case MJAerialComboManager.PHASE_GRAB -> "§f§l蛛丝抓取 · 围困!";
				case MJAerialComboManager.PHASE_KICK_LAUNCH -> "§b§l空翻上踢!";
				case MJAerialComboManager.PHASE_VAULT_OVER -> "§b§l跃至上空!";
				case MJAerialComboManager.PHASE_WEB_YANK -> "§f§l双丝猛拉!";
				case MJAerialComboManager.PHASE_METEOR_SLAM -> "§e§l陨石飞踢砸地!";
				case MJAerialComboManager.PHASE_LAND_POSE -> "§a§l轰地重击 · 10伤害!";
				default -> "";
			};
			if (!label.isEmpty()) {
				graphics.centeredText(font, label, cx, cy, 0xFFFFFFFF);
			}
			return;
		}

		if (!isHoldingMjHand(mc.player)) {
			return;
		}
		boolean active = isLocalPlayerGrappling();
		if (!active && cooldownTicks <= 0) {
			return;
		}
		if (active && font != null) {
			String text;
			if (!localBlockAnchor) {
				text = "§b§l蛛丝突进 · 准备连招!";
			} else if (localClinging) {
				text = "§f§l蛛丝固定中 · 松开左键脱离";
			} else {
				text = "§f§l蛛丝摆荡中 · [Space]收丝 [Shift]放丝";
			}
			graphics.centeredText(font, text, cx, cy, 0xFFFFFFFF);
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
