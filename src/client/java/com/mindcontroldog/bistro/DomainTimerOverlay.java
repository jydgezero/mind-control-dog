package com.mindcontroldog.bistro;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * Guaranteed-visible right-side Minecraft scoreboard panel for "领域展开 · 67餐厅".
 * Renders in classic vanilla sidebar style on the right edge of the screen whenever the local
 * player is inside an active 120-second 67 Restaurant domain challenge.
 */
public final class DomainTimerOverlay {
	private static boolean active;
	private static int secondsLeft;
	private static int remainingCurry;

	private DomainTimerOverlay() {
	}

	public static void update(boolean isActive, int seconds, int curry) {
		active = isActive;
		secondsLeft = Math.max(0, seconds);
		remainingCurry = Math.max(0, curry);
	}

	public static void clear() {
		active = false;
		secondsLeft = 0;
		remainingCurry = 0;
	}

	public static boolean isActive() {
		return active;
	}

	public static void render(GuiGraphicsExtractor graphics) {
		if (!active) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		Font font = mc.font;
		if (font == null || mc.player == null) {
			return;
		}

		Component title = Component.literal("领域展开 · 67餐厅")
			.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
		Component timeLabel = Component.literal("剩余时间(秒)")
			.withStyle(secondsLeft <= 15 ? ChatFormatting.RED : ChatFormatting.YELLOW);
		Component timeValue = Component.literal(String.valueOf(secondsLeft))
			.withStyle(secondsLeft <= 15 ? ChatFormatting.RED : ChatFormatting.RED);
		Component curryLabel = Component.literal("剩余咖喱饭(盘)")
			.withStyle(ChatFormatting.LIGHT_PURPLE);
		Component curryValue = Component.literal(String.valueOf(remainingCurry))
			.withStyle(ChatFormatting.RED);

		int colonSpace = font.width("  ");
		int row1W = font.width(timeLabel) + colonSpace + font.width(timeValue);
		int row2W = font.width(curryLabel) + colonSpace + font.width(curryValue);
		int titleW = font.width(title);
		int innerW = Math.max(titleW, Math.max(row1W, row2W)) + 6;

		int lineH = 11;
		int headerH = 13;
		int bodyH = lineH * 2 + 4;
		int totalH = headerH + bodyH;

		int right = graphics.guiWidth() - 3;
		int left = right - innerW - 4;
		int top = (graphics.guiHeight() - totalH) / 2;

		// Authentic vanilla-style translucent scoreboard header + body with crisp gold left accent
		int headerBg = 0xAA000000;
		int bodyBg = 0x80000000;
		int accentColor = secondsLeft <= 15 ? 0xFFFF4444 : 0xFFFFAA00;

		graphics.fill(left, top, right, top + headerH, headerBg);
		graphics.fill(left, top + headerH, right, top + totalH, bodyBg);
		graphics.fill(left, top, left + 2, top + totalH, accentColor);

		int titleX = left + ((right - left) - titleW) / 2;
		graphics.text(font, title, titleX, top + 3, 0xFFFFFFFF);

		int row1Y = top + headerH + 3;
		graphics.text(font, timeLabel, left + 5, row1Y, 0xFFFFFFFF);
		graphics.text(font, timeValue, right - 3 - font.width(timeValue), row1Y, 0xFFFFFFFF);

		int row2Y = row1Y + lineH;
		graphics.text(font, curryLabel, left + 5, row2Y, 0xFFFFFFFF);
		graphics.text(font, curryValue, right - 3 - font.width(curryValue), row2Y, 0xFFFFFFFF);
	}
}
