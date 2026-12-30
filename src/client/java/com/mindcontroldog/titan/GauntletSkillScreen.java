package com.mindcontroldog.titan;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * Transparent non-pausing Alt skill selector wheel/compass for the Infinity Gauntlet.
 * Supports:
 * - Hold Alt + aim mouse toward any of the 4 Infinity Stone cards + release Alt to switch seamlessly
 * - Click any card directly with left mouse
 * - Press keys 1-4 to pick immediately, or Esc to close without changing
 */
public final class GauntletSkillScreen extends Screen {
	private static final int CARD_W = 152;
	private static final int CARD_H = 44;
	private static final int RING_X = 112;
	private static final int RING_Y = 58;

	private final KeyMapping menuKey;
	private GauntletSkill hoveredSkill;

	public GauntletSkillScreen(KeyMapping menuKey) {
		super(Component.translatable("titan.menu.title"));
		this.menuKey = menuKey;
		this.hoveredSkill = GauntletClientHud.getSelectedSkill();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void tick() {
		super.tick();
		if (this.minecraft == null || this.minecraft.player == null
			|| !this.minecraft.player.getMainHandItem().is(TitanPack.GAUNTLET)) {
			this.onClose();
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		// Subtle dark radial dim without hiding the live world behind an opaque blur
		graphics.fill(0, 0, this.width, this.height, 0x6606070F);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		this.extractBackground(graphics);

		int cx = this.width / 2;
		int cy = this.height / 2;
		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();

		GauntletSkill current = GauntletClientHud.getSelectedSkill();
		GauntletSkill underCursor = resolveCardAt(cx, cy, mouseX, mouseY);
		if (underCursor != null) {
			this.hoveredSkill = underCursor;
		} else {
			// Directional radial picking when moving cursor outside the deadzone
			double dx = mouseX - cx;
			double dy = mouseY - cy;
			if (dx * dx + dy * dy >= 28.0D * 28.0D) {
				if (Math.abs(dy) >= Math.abs(dx)) {
					this.hoveredSkill = dy < 0 ? GauntletSkill.MAIN_DEFAULT : GauntletSkill.SOUL;
				} else {
					this.hoveredSkill = dx < 0 ? GauntletSkill.SPACE : GauntletSkill.MIND;
				}
			}
		}

		// Center Infinity Gauntlet medallion
		int hubR = 30;
		graphics.fill(cx - hubR - 1, cy - hubR - 1, cx + hubR + 1, cy + hubR + 1, 0xCCFFD166);
		graphics.fill(cx - hubR, cy - hubR, cx + hubR, cy + hubR, 0xE8131420);
		graphics.centeredText(this.font, Component.translatable("titan.menu.title"), cx, cy - 11, 0xFFFFD166);
		graphics.centeredText(this.font, Component.translatable("titan.menu.release_hint"), cx, cy + 3, 0xFFCBD5E1);

		// Render all 4 Infinity Stone cards around the hub
		for (GauntletSkill skill : GauntletSkill.values()) {
			int[] rect = cardRect(cx, cy, skill);
			int x = rect[0];
			int y = rect[1];
			boolean hovered = skill == this.hoveredSkill;
			boolean active = skill == current;

			int border = hovered ? skill.primaryColor() : (active ? 0xCCF5D061 : 0xAA3A3F58);
			int bgTop = hovered ? 0xEE222538 : 0xD8141624;
			int bgBot = hovered ? 0xEE181A2A : 0xD80E101B;

			// Card drop shadow + gradient + colored stone bar
			graphics.fill(x - 2, y - 2, x + CARD_W + 2, y + CARD_H + 2, hovered ? (border & 0x00FFFFFF) | 0x66000000 : 0x66000000);
			graphics.fillGradient(x, y, x + CARD_W, y + CARD_H, bgTop, bgBot);
			graphics.outline(x, y, CARD_W, CARD_H, border);
			graphics.fill(x + 1, y + 1, x + 5, y + CARD_H - 1, skill.primaryColor());

			// Glowing gem diamond pip
			graphics.fill(x + 11, y + 10, x + 17, y + 16, skill.primaryColor());
			graphics.fill(x + 12, y + 11, x + 16, y + 15, 0xFFFFFFFF);

			// Key number badge [1]..[4]
			String num = "[" + (skill.id() + 1) + "]";
			graphics.text(this.font, num, x + CARD_W - this.font.width(num) - 6, y + 7, hovered ? 0xFFFFE082 : 0xFF94A3B8);

			// Skill name + active indicator
			String nameStr = Component.translatable(skill.nameKey()).getString() + (active ? " ✓" : "");
			graphics.text(this.font, nameStr, x + 22, y + 8, hovered ? 0xFFFFFFFF : 0xFFE2E8F0);

			// Concise description line (wrapped if needed)
			String desc = Component.translatable(skill.descKey()).getString();
			int maxW = CARD_W - 26;
			String line1 = this.font.plainSubstrByWidth(desc, maxW);
			graphics.text(this.font, line1, x + 22, y + 21, 0xFF94A3B8);
			if (line1.length() < desc.length()) {
				String rest = this.font.plainSubstrByWidth(desc.substring(line1.length()), maxW);
				graphics.text(this.font, rest, x + 22, y + 31, 0xFF94A3B8);
			}
		}

		super.extractRenderState(graphics);
	}

	private static int[] cardRect(int cx, int cy, GauntletSkill skill) {
		return switch (skill) {
			case MAIN_DEFAULT -> new int[]{cx - CARD_W / 2, cy - RING_Y - CARD_H / 2};
			case MIND -> new int[]{cx + RING_X - CARD_W / 2 + 24, cy - CARD_H / 2};
			case SOUL -> new int[]{cx - CARD_W / 2, cy + RING_Y - CARD_H / 2};
			case SPACE -> new int[]{cx - RING_X - CARD_W / 2 - 24, cy - CARD_H / 2};
		};
	}

	private static GauntletSkill resolveCardAt(int cx, int cy, double mx, double my) {
		for (GauntletSkill skill : GauntletSkill.values()) {
			int[] rect = cardRect(cx, cy, skill);
			if (mx >= rect[0] && mx <= rect[0] + CARD_W && my >= rect[1] && my <= rect[1] + CARD_H) {
				return skill;
			}
		}
		return null;
	}

	private void commitAndClose(GauntletSkill skill) {
		if (skill != null) {
			GauntletClientHud.selectSkill(skill);
			if (this.minecraft != null && this.minecraft.player != null) {
				this.minecraft.player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F, 1.25F);
			}
		}
		this.onClose();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.isLeftMouse()) {
			GauntletSkill clicked = resolveCardAt(this.width / 2, this.height / 2, event.x(), event.y());
			if (clicked != null) {
				commitAndClose(clicked);
				return true;
			}
			commitAndClose(this.hoveredSkill);
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = event.key();
		if (key == InputConstants.KEY_ESCAPE) {
			this.onClose();
			return true;
		}
		if (key >= InputConstants.KEY_1 && key <= InputConstants.KEY_4) {
			commitAndClose(GauntletSkill.byId(key - InputConstants.KEY_1));
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		if (this.menuKey.matches(event) || event.key() == InputConstants.KEY_LALT || event.key() == InputConstants.KEY_RALT) {
			commitAndClose(this.hoveredSkill);
			return true;
		}
		return super.keyReleased(event);
	}
}
