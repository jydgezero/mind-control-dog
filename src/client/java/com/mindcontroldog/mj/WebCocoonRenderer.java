package com.mindcontroldog.mj;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import static com.mindcontroldog.MindControlDogMod.id;

/**
 * Standard CubeListBuilder renderer for:
 * 1. The 3D coiled white spider-silk cocoon ("蛛丝围困") wrapped snugly around any bound LivingEntity.
 * 2. Dual taut glowing white spider-silk strands from Spider-Man's hands during the aerial combo.
 */
public final class WebCocoonRenderer {
	private static final Identifier COCOON_TEXTURE = id("textures/entity/web_cocoon.png");
	private static final Identifier SILK_TEXTURE = id("textures/entity/mj.png");

	private static final CocoonModel COCOON_MODEL = new CocoonModel();
	private static final ComboStrandModel STRAND_MODEL = new ComboStrandModel();

	private WebCocoonRenderer() {
	}

	/**
	 * Submits the 3D wrapped spider-silk cocoon in entity-feet world space (Y-up).
	 */
	public static void submitCocoon(
		LivingEntityRenderState state,
		PoseStack poseStack,
		SubmitNodeCollector collector
	) {
		if (state.isInvisible) {
			return;
		}
		float bbW = Math.max(0.55F, state.boundingBoxWidth);
		float bbH = Math.max(0.65F, state.boundingBoxHeight);

		// Subtle breathing tension pulse on the spider-silk bands
		float pulse = 1.0F + Mth.sin(state.ageInTicks * 0.45F) * 0.018F;
		float sx = bbW * 1.18F * pulse;
		float sy = bbH * 0.90F;
		float sz = bbW * 1.18F * pulse;

		poseStack.pushPose();
		// Flip to ModelPart Y-down orientation anchored cleanly at entity center height
		poseStack.translate(0.0F, bbH * 0.50F, 0.0F);
		poseStack.scale(sx, -sy, sz);
		poseStack.rotateDegrees(Axis.YP, (state.ageInTicks * 0.8F) % 360.0F);

		collector.order(1).submitModel(
			COCOON_MODEL,
			state,
			poseStack,
			RenderTypes.entityTranslucent(COCOON_TEXTURE),
			state.lightCoords,
			OverlayTexture.NO_OVERLAY,
			0xF2FFFFFF,
			null,
			0
		);
		poseStack.popPose();
	}

	/**
	 * Submits dual taut 3D white spider-silk lines from both of the player's hands to the cocooned target.
	 * Each entry in {@code handToTarget} is {@code [handOffsetFromPlayerFeet, targetOffsetFromPlayerFeet]}.
	 */
	public static void submitDualSilkStrands(
		LivingEntityRenderState state,
		PoseStack poseStack,
		SubmitNodeCollector collector,
		Vec3[][] handToTarget
	) {
		for (Vec3[] pair : handToTarget) {
			if (pair == null || pair.length < 2) {
				continue;
			}
			Vec3 start = pair[0];
			Vec3 end = pair[1];
			Vec3 delta = end.subtract(start);
			float len = (float) delta.length();
			if (len < 0.08F) {
				continue;
			}

			poseStack.pushPose();
			poseStack.translate(start.x, start.y, start.z);
			Quaternionf rot = new Quaternionf().rotationTo(
				new Vector3f(0.0F, 1.0F, 0.0F),
				new Vector3f((float) delta.x / len, (float) delta.y / len, (float) delta.z / len)
			);
			poseStack.rotate(rot);
			poseStack.scale(1.0F, len, 1.0F);

			collector.submitModel(
				STRAND_MODEL,
				state,
				poseStack,
				RenderTypes.entityCutout(SILK_TEXTURE),
				LightCoordsUtil.FULL_BRIGHT,
				OverlayTexture.NO_OVERLAY,
				-1,
				null,
				0
			);
			poseStack.popPose();
		}
	}

	/**
	 * Standard 1x1x1-block normalized 3D woven silk cocoon composed of 4 horizontal perimeter bands,
	 * 2 slanted cross-binding straps, and 4 vertical corner stitch fibers.
	 */
	private static final class CocoonModel extends EntityModel<LivingEntityRenderState> {
		CocoonModel() {
			super(createMesh());
		}

		private static ModelPart createMesh() {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition root = mesh.getRoot();

			// 4 snug horizontal perimeter rings spanning Y = -8..+8 (centered at 0)
			float[] ringYs = {-6.4F, -2.5F, 1.4F, 5.1F};
			float[] ringHeights = {1.55F, 1.85F, 1.85F, 1.55F};
			float[] ringHalfW = {8.2F, 8.6F, 8.6F, 8.2F};
			float bandThick = 1.05F;

			CubeListBuilder rings = CubeListBuilder.create();
			for (int i = 0; i < ringYs.length; i++) {
				float y = ringYs[i];
				float h = ringHeights[i];
				float r = ringHalfW[i];
				float span = r * 2.0F;
				// North, South, West, East strips forming a tight hollow ring around the entity
				rings.texOffs(0, (i * 12) % 48).addBox(-r, y, -r, span, h, bandThick);
				rings.texOffs(0, (i * 12 + 4) % 48).addBox(-r, y, r - bandThick, span, h, bandThick);
				rings.texOffs(0, (i * 12 + 8) % 48).addBox(-r, y, -r + bandThick, bandThick, h, span - bandThick * 2.0F);
				rings.texOffs(0, (i * 12 + 12) % 48).addBox(r - bandThick, y, -r + bandThick, bandThick, h, span - bandThick * 2.0F);
			}

			// 4 vertical corner binding cables stitching the horizontal bands together
			float cr = 7.9F;
			float cw = 1.1F;
			rings.texOffs(0, 0).addBox(-cr, -6.5F, -cr, cw, 13.0F, cw);
			rings.texOffs(8, 0).addBox(cr - cw, -6.5F, -cr, cw, 13.0F, cw);
			rings.texOffs(16, 0).addBox(-cr, -6.5F, cr - cw, cw, 13.0F, cw);
			rings.texOffs(24, 0).addBox(cr - cw, -6.5F, cr - cw, cw, 13.0F, cw);
			root.addOrReplaceChild("rings", rings, PartPose.ZERO);

			// Two slanted criss-crossing diagonal silk straps wrapping tightly across front/back/sides
			CubeListBuilder diagBand = CubeListBuilder.create()
				.texOffs(0, 16).addBox(-8.9F, -1.1F, -8.9F, 17.8F, 2.2F, 1.1F)
				.texOffs(0, 20).addBox(-8.9F, -1.1F, 7.8F, 17.8F, 2.2F, 1.1F)
				.texOffs(0, 24).addBox(-8.9F, -1.1F, -7.8F, 1.1F, 2.2F, 15.6F)
				.texOffs(0, 28).addBox(7.8F, -1.1F, -7.8F, 1.1F, 2.2F, 15.6F);

			root.addOrReplaceChild("diag_a", diagBand, PartPose.rotation(0.42F, 0.35F, 0.32F));
			root.addOrReplaceChild("diag_b", diagBand, PartPose.rotation(-0.42F, -0.35F, -0.32F));

			return LayerDefinition.create(mesh, 64, 64).bakeRoot();
		}
	}

	private static final class ComboStrandModel extends EntityModel<LivingEntityRenderState> {
		ComboStrandModel() {
			super(createMesh());
		}

		private static ModelPart createMesh() {
			MeshDefinition mesh = new MeshDefinition();
			mesh.getRoot().addOrReplaceChild(
				"strand",
				CubeListBuilder.create().texOffs(0, 0).addBox(-0.45F, 0.0F, -0.45F, 0.90F, 16.0F, 0.90F),
				PartPose.ZERO
			);
			return LayerDefinition.create(mesh, 512, 512).bakeRoot();
		}
	}
}
