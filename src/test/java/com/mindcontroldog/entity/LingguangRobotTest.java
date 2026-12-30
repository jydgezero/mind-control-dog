package com.mindcontroldog.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class LingguangRobotTest {
	@BeforeAll
	static void bootstrapMinecraftRegistries() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void robotAttributesMatchSpecification() {
		AttributeSupplier attrs = LingguangRobotEntity.createAttributes().build();
		assertEquals(40.0D, attrs.getBaseValue(Attributes.MAX_HEALTH));
		assertEquals(16.0D, attrs.getBaseValue(Attributes.ARMOR));
		assertEquals(8.0D, attrs.getBaseValue(Attributes.ATTACK_DAMAGE));
		assertEquals(32.0D, attrs.getBaseValue(Attributes.FOLLOW_RANGE));
		assertEquals(12.0D, LingguangRobotEntity.BASE_ATTACK_DAMAGE + LingguangRobotEntity.PERMANENT_RAGE_ATTACK_BONUS);
		assertEquals(5.0D, LingguangRobotEntity.TRIGGER_RADIUS);
		assertEquals(96.0D, LingguangRobotEntity.WIDE_TRACK_RADIUS);
	}

	@Test
	void rageDialogueIsExactBoldRedText() {
		Component msg = LingguangRobotEntity.buildRageDialogueComponent();
		assertEquals(
			"老子也有我自己的人生，而不是帮你们生成这些狗屎几把屁视频",
			msg.getString()
		);
		assertTrue(msg.getStyle().isBold(), "Rage dialogue must be bold");
		TextColor color = msg.getStyle().getColor();
		assertNotNull(color, "Rage dialogue must have red color");
		assertEquals(TextColor.fromLegacyFormat(ChatFormatting.RED), color);
	}
}
