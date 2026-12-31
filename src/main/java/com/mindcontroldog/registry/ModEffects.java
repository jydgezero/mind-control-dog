package com.mindcontroldog.registry;

import com.mindcontroldog.MindControlDogMod;
import com.mindcontroldog.effect.EdgingMobEffect;
import com.mindcontroldog.effect.EnduranceMobEffect;
import com.mindcontroldog.effect.SatisfiedMobEffect;
import com.mindcontroldog.effect.WebBoundMobEffect;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;

public final class ModEffects {
	public static final Holder<MobEffect> ENDURANCE = Registry.registerForHolder(
		BuiltInRegistries.MOB_EFFECT,
		MindControlDogMod.id("endurance"),
		new EnduranceMobEffect()
	);

	public static final Holder<MobEffect> EDGING = Registry.registerForHolder(
		BuiltInRegistries.MOB_EFFECT,
		MindControlDogMod.id("edging"),
		new EdgingMobEffect()
	);

	public static final Holder<MobEffect> SATISFIED = Registry.registerForHolder(
		BuiltInRegistries.MOB_EFFECT,
		MindControlDogMod.id("satisfied"),
		new SatisfiedMobEffect()
	);

	public static final Holder<MobEffect> WEB_BOUND = Registry.registerForHolder(
		BuiltInRegistries.MOB_EFFECT,
		MindControlDogMod.id("web_bound"),
		new WebBoundMobEffect()
	);

	private ModEffects() {
	}

	public static void initialize() {
		// Triggers static registration of custom MobEffects.
	}
}
