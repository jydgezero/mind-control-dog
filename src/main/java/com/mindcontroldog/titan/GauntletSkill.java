package com.mindcontroldog.titan;

/**
 * Selectable skill modes in the Infinity Gauntlet's Alt menu:
 * - {@link #MAIN_DEFAULT}: Original main-hand skills unchanged (Right-click = Reality beam + cage;
 *   Sneak + Right-click = Space blink).
 * - {@link #SPACE}: Direct Space Stone blink on Right-click (no sneak required).
 * - {@link #MIND}: Mind Stone mob conversion (60s ally, transferred from off-hand).
 * - {@link #SOUL}: Soul Stone summon 3 flying GunMu spirits (30s, transferred from off-hand).
 */
public enum GauntletSkill {
	MAIN_DEFAULT(0, "titan.menu.skill.main", "titan.menu.desc.main", 0xFFE63946, 0xFF3B82F6),
	SPACE(1, "titan.menu.skill.space", "titan.menu.desc.space", 0xFF38BDF8, 0xFF2563EB),
	MIND(2, "titan.menu.skill.mind", "titan.menu.desc.mind", 0xFFFACC15, 0xFFEAB308),
	SOUL(3, "titan.menu.skill.soul", "titan.menu.desc.soul", 0xFFFB923C, 0xFFEA580C);

	private final int id;
	private final String nameKey;
	private final String descKey;
	private final int primaryColor;
	private final int accentColor;

	GauntletSkill(int id, String nameKey, String descKey, int primaryColor, int accentColor) {
		this.id = id;
		this.nameKey = nameKey;
		this.descKey = descKey;
		this.primaryColor = primaryColor;
		this.accentColor = accentColor;
	}

	public int id() {
		return this.id;
	}

	public String nameKey() {
		return this.nameKey;
	}

	public String descKey() {
		return this.descKey;
	}

	public int primaryColor() {
		return this.primaryColor;
	}

	public int accentColor() {
		return this.accentColor;
	}

	public static GauntletSkill byId(int id) {
		for (GauntletSkill skill : values()) {
			if (skill.id == id) {
				return skill;
			}
		}
		return MAIN_DEFAULT;
	}
}
