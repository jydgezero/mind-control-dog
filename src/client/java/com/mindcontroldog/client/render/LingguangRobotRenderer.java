package com.mindcontroldog.client.render;

import com.mindcontroldog.MindControlDogMod;
import com.mindcontroldog.client.model.LingguangRobotModel;
import com.mindcontroldog.entity.LingguangRobotEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

public class LingguangRobotRenderer
	extends MobRenderer<LingguangRobotEntity, LingguangRobotRenderState, LingguangRobotModel> {
	private static final Identifier CALM_TEXTURE =
		MindControlDogMod.id("textures/entity/lingguang_robot_calm.png");
	private static final Identifier ANGRY_TEXTURE =
		MindControlDogMod.id("textures/entity/lingguang_robot_angry.png");

	public LingguangRobotRenderer(EntityRendererProvider.Context context) {
		super(context, new LingguangRobotModel(context.bakeLayer(LingguangRobotModel.LAYER_LOCATION)), 0.55F);
		this.addLayer(new LingguangRobotGlowLayer(this));
	}

	@Override
	public LingguangRobotRenderState createRenderState() {
		return new LingguangRobotRenderState();
	}

	@Override
	public void extractRenderState(
		LingguangRobotEntity entity,
		LingguangRobotRenderState state,
		float partialTick
	) {
		super.extractRenderState(entity, state, partialTick);
		state.angry = entity.isAngry();
		state.permanentlyAngry = entity.isPermanentlyAngry();
		state.attackAnim = entity.getSwingAnimation(partialTick);
	}

	@Override
	public Identifier getTextureLocation(LingguangRobotRenderState state) {
		return state.angry ? ANGRY_TEXTURE : CALM_TEXTURE;
	}

	@Override
	protected void scale(LingguangRobotRenderState state, PoseStack poseStack) {
		poseStack.scale(1.04F, 1.04F, 1.04F);
	}
}
