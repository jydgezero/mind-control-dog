package com.mindcontroldog.bistro;

import com.mindcontroldog.MindControlDogMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;

/**
 * Full-screen HUD overlay rendering Ming Mao's uploaded photo (`ming_mao_dress_photo.png`)
 * directly in front of the player for 3 seconds during Skill 2 ("欣赏女装照").
 * Registered last on HudElementRegistry so it stays vividly visible above Blindness/Nausea fog.
 */
public final class MingMaoPhotoOverlay {
	private static final Identifier PHOTO_TEXTURE =
		MindControlDogMod.id("textures/gui/ming_mao_dress_photo.png");
	private static final float PHOTO_ASPECT = 540.0F / 720.0F; // exact 3:4 aspect ratio

	private static int remainingTicks;
	private static int totalTicks;

	private MingMaoPhotoOverlay() {
	}

	public static void show(int durationTicks) {
		if (durationTicks <= 0) {
			clear();
			return;
		}
		totalTicks = durationTicks;
		remainingTicks = durationTicks;
	}

	public static void clear() {
		remainingTicks = 0;
		totalTicks = 0;
	}

	public static void clientTick() {
		if (remainingTicks > 0) {
			remainingTicks--;
			if (remainingTicks == 0) {
				totalTicks = 0;
			}
		}
	}

	public static void render(GuiGraphicsExtractor graphics) {
		if (remainingTicks <= 0 || totalTicks <= 0) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		int screenW = graphics.guiWidth();
		int screenH = graphics.guiHeight();

		// Pop-in scale during the first 6 ticks (0.3s)
		int elapsed = totalTicks - remainingTicks;
		float pop = Math.clamp((elapsed + 1) / 6.0F, 0.25F, 1.0F);
		float easedPop = 1.0F - (1.0F - pop) * (1.0F - pop);

		// Semi-transparent dark backdrop behind the photo
		graphics.fill(0, 0, screenW, screenH, 0x99000000);

		int targetH = Math.max(80, Math.round(screenH * 0.76F * easedPop));
		int targetW = Math.max(60, Math.round(targetH * PHOTO_ASPECT));
		if (targetW > screenW - 24) {
			targetW = Math.max(60, screenW - 24);
			targetH = Math.round(targetW / PHOTO_ASPECT);
		}

		int x = (screenW - targetW) / 2;
		int y = (screenH - targetH) / 2;

		// Decorative Polaroid-style pink/white border frame
		int border = 5;
		graphics.fill(x - border - 2, y - border - 18, x + targetW + border + 2, y + targetH + border + 14, 0xEEFF88CC);
		graphics.fill(x - border, y - border - 16, x + targetW + border, y + targetH + border + 12, 0xF51A1624);

		// Render the uploaded photo crisp and full-frame!
		graphics.blit(
			GuiPipeline.TEXTURED,
			PHOTO_TEXTURE,
			x,
			y,
			0.0F,
			0.0F,
			targetW,
			targetH,
			targetW,
			targetH
		);

		Font font = mc.font;
		if (font != null) {
			graphics.centeredText(font, "§d§l★ 正在强制欣赏女装照 ★", screenW / 2, y - 14, 0xFFFFFFFF);
			String timer = String.format("§f无法移动 · 剩余 §e%.1f§f 秒", remainingTicks / 20.0F);
			graphics.centeredText(font, timer, screenW / 2, y + targetH + 4, 0xFFFFFFFF);
		}
	}
}
