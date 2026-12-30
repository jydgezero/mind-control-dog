package com.mindcontroldog.titan;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * Client-side state & HUD badge for the Infinity Gauntlet's Alt skill selector menu.
 */
public final class GauntletClientHud {
	private static GauntletSkill selectedSkill = GauntletSkill.MAIN_DEFAULT;

	private GauntletClientHud() {
	}

	public static GauntletSkill getSelectedSkill() {
		return selectedSkill;
	}

	public static void onServerSync(int skillId) {
		selectedSkill = GauntletSkill.byId(skillId);
	}

	public static void selectSkill(GauntletSkill skill) {
		if (skill == null) {
			return;
		}
		selectedSkill = skill;
		ClientPlayNetworking.send(new GauntletModePayload.Select(skill.id()));
	}

	public static void clear() {
		selectedSkill = GauntletSkill.MAIN_DEFAULT;
	}

	public static void clientTick(Minecraft mc, KeyMapping menuKey) {
		if (mc.player == null || mc.level == null) {
			return;
		}
		boolean holdingGauntlet = !mc.player.isSpectator()
			&& mc.player.getMainHandItem().is(TitanPack.GAUNTLET);
		while (menuKey.consumeClick()) {
			if (holdingGauntlet && mc.gui.screen() == null) {
				mc.gui.setScreen(new GauntletSkillScreen(menuKey));
			}
		}
	}

	/**
	 * Displays a compact active Infinity Stone skill pill above the hotbar whenever the player
	 * holds the Infinity Gauntlet in the main hand.
	 */
	public static void renderHud(GuiGraphicsExtractor graphics, KeyMapping menuKey) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.player.isSpectator()
			|| !mc.player.getMainHandItem().is(TitanPack.GAUNTLET)
			|| mc.gui.screen() instanceof GauntletSkillScreen) {
			return;
		}
		Font font = mc.font;
		if (font == null) {
			return;
		}
		GauntletSkill skill = selectedSkill;
		String label = Component.translatable(skill.nameKey()).getString();
		String keyText = "[" + menuKey.getTranslatedKeyMessage().getString() + "]";
		String full = "◆ " + label + "  " + keyText;

		int textW = font.width(full);
		int boxW = textW + 12;
		int boxH = 14;
		int x = (graphics.guiWidth() - boxW) / 2;
		int y = graphics.guiHeight() - 56;

		graphics.fill(x, y, x + boxW, y + boxH, 0xB810121C);
		graphics.outline(x, y, boxW, boxH, (skill.primaryColor() & 0x00FFFFFF) | 0xCC000000);
		graphics.fill(x + 1, y + 1, x + 3, y + boxH - 1, skill.primaryColor());
		graphics.text(font, "◆ " + label, x + 6, y + 3, skill.primaryColor());
		graphics.text(font, keyText, x + boxW - font.width(keyText) - 5, y + 3, 0xFFCBD5E1);
	}
}
