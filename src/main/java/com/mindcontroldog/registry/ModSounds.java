package com.mindcontroldog.registry;

import com.mindcontroldog.MindControlDogMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

public final class ModSounds {
	public static final Identifier BOPI_LAOMAMA_JIGAZI_ID = MindControlDogMod.id("bopi_laomama_jigazi");

	public static final SoundEvent BOPI_LAOMAMA_JIGAZI = Registry.register(
		BuiltInRegistries.SOUND_EVENT,
		BOPI_LAOMAMA_JIGAZI_ID,
		SoundEvent.createVariableRangeEvent(BOPI_LAOMAMA_JIGAZI_ID)
	);

	public static final Identifier YI_SHU_LAUGH_ID = MindControlDogMod.id("yi_shu_laugh");

	public static final SoundEvent YI_SHU_LAUGH = Registry.register(
		BuiltInRegistries.SOUND_EVENT,
		YI_SHU_LAUGH_ID,
		SoundEvent.createVariableRangeEvent(YI_SHU_LAUGH_ID)
	);

	public static final Identifier LINGGUANG_PROMPT_1_ID = MindControlDogMod.id("lingguang_prompt_1");

	public static final SoundEvent LINGGUANG_PROMPT_1 = Registry.register(
		BuiltInRegistries.SOUND_EVENT,
		LINGGUANG_PROMPT_1_ID,
		SoundEvent.createVariableRangeEvent(LINGGUANG_PROMPT_1_ID)
	);

	public static final Identifier LINGGUANG_PROMPT_2_ID = MindControlDogMod.id("lingguang_prompt_2");

	public static final SoundEvent LINGGUANG_PROMPT_2 = Registry.register(
		BuiltInRegistries.SOUND_EVENT,
		LINGGUANG_PROMPT_2_ID,
		SoundEvent.createVariableRangeEvent(LINGGUANG_PROMPT_2_ID)
	);

	private ModSounds() {
	}

	public static void initialize() {
		// Triggers static registration of custom SoundEvents.
	}
}
