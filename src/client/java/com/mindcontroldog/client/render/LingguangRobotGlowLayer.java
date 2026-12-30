package com.mindcontroldog.client.render;

import com.mindcontroldog.MindControlDogMod;
import com.mindcontroldog.client.model.LingguangRobotModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

/**
 * Full-bright emissive overlay for the Lingguang AI Robot's ribbed oval LED eyes and
 * glowing "灵光" back emblem screen — electric cyan-blue in calm form, blazing crimson-red in angry form.
 */
public class LingguangRobotGlowLayer extends RenderLayer<LingguangRobotRenderState, LingguangRobotModel> {
	private static final Identifier GLOW_CALM_TEXTURE =
		MindControlDogMod.id("textures/entity/lingguang_robot_glow_calm.png");
	private static final Identifier GLOW_ANGRY_TEXTURE =
		MindControlDogMod.id("textures/entity/lingguang_robot_glow_angry.png");

	public LingguangRobotGlowLayer(RenderLayerParent<LingguangRobotRenderState, LingguangRobotModel> parent) {
		super(parent);
	}

	@Override
	public void submit(
		PoseStack poseStack,
		SubmitNodeCollector collector,
		int packedLight,
		LingguangRobotRenderState state,
		float yRot,
		float xRot
	) {
		if (state.isInvisible) {
			return;
		}

		Identifier glowTexture = state.angry ? GLOW_ANGRY_TEXTURE : GLOW_CALM_TEXTURE;
		RenderType renderType = RenderTypes.entityTranslucentEmissive(glowTexture);

		float pulseSpeed = state.permanentlyAngry ? 0.42F : (state.angry ? 0.28F : 0.10F);
		float pulseMin = state.angry ? 0.88F : 0.82F;
		float alpha = pulseMin + (1.0F - pulseMin) * (0.5F + 0.5F * Mth.sin(state.ageInTicks * pulseSpeed));
		int tintArgb = ARGB.color(Math.round(alpha * 255.0F), 255, 255, 255);

		collector.order(1).submitModel(
			this.getParentModel(),
			state,
			poseStack,
			renderType,
			LightCoordsUtil.FULL_BRIGHT,
			OverlayTexture.NO_OVERLAY,
			tintArgb,
			null,
			state.outlineColor
		);
	}
}
