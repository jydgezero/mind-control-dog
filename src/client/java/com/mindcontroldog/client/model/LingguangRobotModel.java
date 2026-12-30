package com.mindcontroldog.client.model;

import com.mindcontroldog.MindControlDogMod;
import com.mindcontroldog.client.render.LingguangRobotRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Custom 3D model for 灵光AI机器人 (`mindcontroldog:lingguang_robot`):
 * - Sleek gunmetal robotic head (2x sub-voxel resolution via 0.5x scale) with brow crest,
 *   ear cheek-guards, recessed vertical-slit jaw vent grille, and large oval LED eyes.
 * - Athletic titanium torso with exposed hydraulic neck cables and a 2x-res glowing "灵光"
 *   back emblem screen.
 * - Ultra-detailed 3D ergonomic mesh office swivel chair attached to the right arm when angry
 *   (5-star 72°-spaced chrome base + 5 casters, chrome pneumatic gas lift, tilt box & lever,
 *   white under-seat shell + dark cushion, T-shaped armrests, white contoured backrest frame,
 *   dark headrest trim, grey mesh panel, and signature white Y/V lumbar spine support).
 */
public class LingguangRobotModel extends EntityModel<LingguangRobotRenderState> {
	public static final ModelLayerLocation LAYER_LOCATION =
		new ModelLayerLocation(MindControlDogMod.id("lingguang_robot"), "main");

	private final ModelPart head;
	private final ModelPart body;
	private final ModelPart backScreen;
	private final ModelPart rightArm;
	private final ModelPart leftArm;
	private final ModelPart rightLeg;
	private final ModelPart leftLeg;
	private final ModelPart officeChair;

	public LingguangRobotModel(ModelPart root) {
		super(root);
		this.head = root.getChild("head");
		this.body = root.getChild("body");
		this.backScreen = this.body.getChild("back_screen");
		this.rightArm = root.getChild("right_arm");
		this.leftArm = root.getChild("left_arm");
		this.rightLeg = root.getChild("right_leg");
		this.leftLeg = root.getChild("left_leg");
		this.officeChair = this.rightArm.getChild("office_chair");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		// =========================================================================
		// 1. HEAD (2x voxel resolution, scaled to 0.5F in setupAnim around neck pivot)
		// =========================================================================
		PartDefinition head = root.addOrReplaceChild(
			"head",
			CubeListBuilder.create()
				// Main sculpted cranium (15x17x15 -> front face at u=[15..30], v=[15..32])
				.texOffs(0, 0).addBox(-7.5F, -17.0F, -7.5F, 15.0F, 17.0F, 15.0F)
				// Central brow & nose-bridge armor crest (cleanly between the two oval eyes)
				.texOffs(64, 0).addBox(-1.5F, -16.8F, -8.3F, 3.0F, 8.0F, 2.0F)
				// Upper sculpted helmet crown ridge
				.texOffs(80, 0).addBox(-3.5F, -18.2F, -5.5F, 7.0F, 2.0F, 11.0F)
				// Prominent jaw vent housing & chin plate
				.texOffs(120, 0).addBox(-4.5F, -7.2F, -8.1F, 9.0F, 6.0F, 2.0F)
				.texOffs(120, 10).addBox(-2.5F, -2.0F, -8.3F, 5.0F, 2.0F, 2.0F)
				// Layered cheek/ear armor flanges (photo-1 / photo-2 silhouette)
				.texOffs(64, 14).addBox(-8.6F, -13.5F, -5.0F, 2.0F, 10.0F, 9.0F)
				.texOffs(90, 14).addBox(6.6F, -13.5F, -5.0F, 2.0F, 10.0F, 9.0F)
				.texOffs(116, 16).addBox(-9.5F, -12.5F, -2.5F, 2.0F, 7.0F, 6.0F)
				.texOffs(134, 16).addBox(7.5F, -12.5F, -2.5F, 2.0F, 7.0F, 6.0F),
			PartPose.offset(0.0F, -2.4F, 0.0F)
		);

		// Angled sculpted brow overhangs above eyes
		head.addOrReplaceChild(
			"brow_left",
			CubeListBuilder.create().texOffs(152, 0).addBox(-3.0F, -1.0F, -1.0F, 6.0F, 2.0F, 2.0F),
			PartPose.offsetAndRotation(4.2F, -14.2F, -7.6F, 0.0F, 0.0F, -0.18F)
		);
		head.addOrReplaceChild(
			"brow_right",
			CubeListBuilder.create().texOffs(152, 6).addBox(-3.0F, -1.0F, -1.0F, 6.0F, 2.0F, 2.0F),
			PartPose.offsetAndRotation(-4.2F, -14.2F, -7.6F, 0.0F, 0.0F, 0.18F)
		);

		// =========================================================================
		// 2. BODY, NECK HYDRAULICS & 2x-RES GLOWING "灵光" BACK DISPLAY
		// =========================================================================
		PartDefinition body = root.addOrReplaceChild(
			"body",
			CubeListBuilder.create()
				// Central dark mechanical neck core
				.texOffs(0, 36).addBox(-1.5F, -2.8F, -1.5F, 3.0F, 3.0F, 3.0F)
				// Armored upper chest chassis
				.texOffs(0, 44).addBox(-4.5F, -0.6F, -2.5F, 9.0F, 6.0F, 5.0F)
				// Sculpted front chest plates
				.texOffs(32, 44).addBox(-4.0F, 0.0F, -3.1F, 4.0F, 4.0F, 1.0F)
				.texOffs(44, 44).addBox(0.0F, 0.0F, -3.1F, 4.0F, 4.0F, 1.0F)
				// Collar shoulder brace
				.texOffs(58, 44).addBox(-5.0F, -1.1F, -2.2F, 10.0F, 1.0F, 4.0F)
				// Tapered mechanical waist / abdomen + twin hydraulic pistons
				.texOffs(0, 58).addBox(-3.0F, 5.2F, -2.0F, 6.0F, 4.0F, 4.0F)
				.texOffs(22, 58).addBox(-3.8F, 5.4F, -1.0F, 1.0F, 4.0F, 2.0F)
				.texOffs(30, 58).addBox(2.8F, 5.4F, -1.0F, 1.0F, 4.0F, 2.0F)
				// Armored pelvis
				.texOffs(40, 58).addBox(-4.0F, 9.0F, -2.2F, 8.0F, 3.0F, 4.0F),
			PartPose.offset(0.0F, 0.0F, 0.0F)
		);

		// Exposed diagonal titanium neck cables (photo-1 / photo-2)
		body.addOrReplaceChild(
			"neck_cable_l1",
			CubeListBuilder.create().texOffs(14, 36).addBox(-0.5F, -3.0F, -0.5F, 1.0F, 3.0F, 1.0F),
			PartPose.offsetAndRotation(2.8F, -0.2F, -0.5F, 0.1F, 0.0F, -0.45F)
		);
		body.addOrReplaceChild(
			"neck_cable_r1",
			CubeListBuilder.create().texOffs(20, 36).addBox(-0.5F, -3.0F, -0.5F, 1.0F, 3.0F, 1.0F),
			PartPose.offsetAndRotation(-2.8F, -0.2F, -0.5F, 0.1F, 0.0F, 0.45F)
		);
		body.addOrReplaceChild(
			"neck_cable_l2",
			CubeListBuilder.create().texOffs(26, 36).addBox(-0.5F, -3.0F, -0.5F, 1.0F, 3.0F, 1.0F),
			PartPose.offsetAndRotation(2.2F, -0.2F, 1.0F, -0.15F, 0.0F, -0.35F)
		);
		body.addOrReplaceChild(
			"neck_cable_r2",
			CubeListBuilder.create().texOffs(32, 36).addBox(-0.5F, -3.0F, -0.5F, 1.0F, 3.0F, 1.0F),
			PartPose.offsetAndRotation(-2.2F, -0.2F, 1.0F, -0.15F, 0.0F, 0.35F)
		);

		// 2x-res glowing "灵光" back display module (scaled 0.5F -> 7x6x1 blocks/16 on upper back)
		body.addOrReplaceChild(
			"back_screen",
			CubeListBuilder.create()
				// 14x12x2 -> back face (+Z) is at u=[16..30], v=[72..84]
				.texOffs(0, 70).addBox(-7.0F, -6.0F, 0.0F, 14.0F, 12.0F, 2.0F),
			PartPose.offset(0.0F, 2.3F, 2.25F)
		);

		// =========================================================================
		// 3. ARMS (Broad sculpted shoulders + hydraulic elbows + robotic forearms)
		// =========================================================================
		PartDefinition rightArm = root.addOrReplaceChild(
			"right_arm",
			CubeListBuilder.create()
				.texOffs(0, 90).addBox(-2.2F, -1.6F, -2.2F, 4.0F, 4.0F, 4.0F) // shoulder pauldron
				.texOffs(18, 90).addBox(-1.6F, 2.2F, -1.6F, 3.0F, 5.0F, 3.0F) // upper arm
				.texOffs(34, 90).addBox(-1.2F, 7.0F, -1.2F, 2.0F, 2.0F, 2.0F) // elbow servo
				.texOffs(44, 90).addBox(-1.5F, 8.6F, -1.5F, 3.0F, 5.0F, 3.0F) // forearm armor
				.texOffs(60, 90).addBox(-1.3F, 13.4F, -1.3F, 2.0F, 2.0F, 2.0F), // mechanical hand
			PartPose.offset(-6.3F, 0.6F, 0.0F)
		);

		root.addOrReplaceChild(
			"left_arm",
			CubeListBuilder.create()
				.texOffs(72, 90).addBox(-1.8F, -1.6F, -2.2F, 4.0F, 4.0F, 4.0F)
				.texOffs(90, 90).addBox(-1.4F, 2.2F, -1.6F, 3.0F, 5.0F, 3.0F)
				.texOffs(106, 90).addBox(-0.8F, 7.0F, -1.2F, 2.0F, 2.0F, 2.0F)
				.texOffs(116, 90).addBox(-1.5F, 8.6F, -1.5F, 3.0F, 5.0F, 3.0F)
				.texOffs(132, 90).addBox(-0.7F, 13.4F, -1.3F, 2.0F, 2.0F, 2.0F),
			PartPose.offset(6.3F, 0.6F, 0.0F)
		);

		// =========================================================================
		// 4. LEGS (Athletic titanium thighs, knee servos, tapered shins & feet)
		// =========================================================================
		root.addOrReplaceChild(
			"right_leg",
			CubeListBuilder.create()
				.texOffs(0, 108).addBox(-1.8F, 0.0F, -1.8F, 3.0F, 6.0F, 4.0F) // thigh
				.texOffs(16, 108).addBox(-1.4F, 5.8F, -1.5F, 3.0F, 2.0F, 3.0F) // knee joint
				.texOffs(30, 108).addBox(-1.6F, 7.5F, -1.7F, 3.0F, 5.0F, 3.0F) // shin armor
				.texOffs(44, 108).addBox(-1.8F, 11.4F, -3.0F, 3.0F, 2.0F, 5.0F), // foot
			PartPose.offset(-2.2F, 10.6F, 0.0F)
		);

		root.addOrReplaceChild(
			"left_leg",
			CubeListBuilder.create()
				.texOffs(64, 108).addBox(-1.2F, 0.0F, -1.8F, 3.0F, 6.0F, 4.0F)
				.texOffs(80, 108).addBox(-1.6F, 5.8F, -1.5F, 3.0F, 2.0F, 3.0F)
				.texOffs(94, 108).addBox(-1.4F, 7.5F, -1.7F, 3.0F, 5.0F, 3.0F)
				.texOffs(108, 108).addBox(-1.2F, 11.4F, -3.0F, 3.0F, 2.0F, 5.0F),
			PartPose.offset(2.2F, 10.6F, 0.0F)
		);

		// =========================================================================
		// 5. ULTRA-DETAILED 3D ERGONOMIC MESH OFFICE CHAIR (photo-3.png)
		//    Child of right_arm, scaled to 0.5F in setupAnim (32 units = 1 block).
		//    Origin (0,0,0) = hand grip on pneumatic stem / under-seat bracket.
		// =========================================================================
		PartDefinition chair = rightArm.addOrReplaceChild(
			"office_chair",
			CubeListBuilder.create()
				// --- Pneumatic gas lift & tilt mechanism ---
				.texOffs(0, 132).addBox(-1.0F, 1.8F, -1.0F, 2.0F, 7.0F, 2.0F) // gleaming chrome stem
				.texOffs(10, 132).addBox(-1.4F, 4.5F, -1.4F, 3.0F, 3.0F, 3.0F) // dark piston collar
				.texOffs(24, 132).addBox(-1.8F, 8.2F, -1.8F, 4.0F, 2.0F, 4.0F) // chrome 5-star central hub
				.texOffs(42, 132).addBox(-3.0F, 0.0F, -3.5F, 6.0F, 2.0F, 7.0F) // black under-seat tilt box
				.texOffs(70, 132).addBox(2.5F, 1.2F, -1.0F, 4.0F, 1.0F, 1.0F) // height adjustment lever

				// --- Contoured white under-seat shell + dark charcoal cushion ---
				.texOffs(0, 148).addBox(-7.5F, -0.8F, -7.0F, 15.0F, 1.0F, 14.0F) // white seat shell
				.texOffs(0, 166).addBox(-8.0F, -2.6F, -7.5F, 16.0F, 2.0F, 15.0F) // dark ergonomic cushion
				.texOffs(64, 166).addBox(-7.5F, -2.2F, -8.3F, 15.0F, 2.0F, 1.0F) // waterfall front lip

				// --- Left & Right T-shaped armrests (white L-struts + dark charcoal pads) ---
				.texOffs(84, 132).addBox(-10.2F, -0.7F, -1.0F, 3.0F, 1.0F, 2.0F) // right under-bracket
				.texOffs(98, 132).addBox(7.2F, -0.7F, -1.0F, 3.0F, 1.0F, 2.0F) // left under-bracket
				.texOffs(112, 132).addBox(-10.4F, -8.5F, -1.0F, 1.0F, 8.0F, 2.0F) // right upright post
				.texOffs(122, 132).addBox(9.4F, -8.5F, -1.0F, 1.0F, 8.0F, 2.0F) // left upright post
				.texOffs(132, 132).addBox(-11.0F, -9.4F, -5.2F, 2.0F, 1.0F, 10.0F) // right dark armrest pad
				.texOffs(160, 132).addBox(9.0F, -9.4F, -5.2F, 2.0F, 1.0F, 10.0F) // left dark armrest pad

				// --- Curved rear spine connector + white backrest perimeter frame ---
				.texOffs(64, 148).addBox(-2.0F, -0.6F, 5.5F, 4.0F, 2.0F, 3.0F) // spine bridge
				.texOffs(82, 148).addBox(-7.0F, -4.0F, 6.8F, 14.0F, 2.0F, 2.0F) // bottom white bar
				.texOffs(118, 148).addBox(-7.5F, -21.0F, 6.8F, 15.0F, 2.0F, 2.0F) // top white arch bar
				.texOffs(154, 148).addBox(-6.8F, -21.5F, 6.6F, 14.0F, 2.0F, 2.0F) // dark grey headrest trim

				// --- Breathable woven grey mesh backrest panel ---
				.texOffs(0, 188).addBox(-6.4F, -19.8F, 7.2F, 13.0F, 16.0F, 1.0F)

				// --- Signature white Y/V-shaped rear lumbar exoskeleton (photo-3.png) ---
				.texOffs(34, 188).addBox(-1.3F, -11.4F, 7.9F, 3.0F, 8.0F, 1.0F) // central lower spine
				.texOffs(46, 188).addBox(-6.0F, -11.6F, 8.0F, 12.0F, 2.0F, 1.0F), // horizontal lumbar brace
			PartPose.offsetAndRotation(0.0F, 14.2F, -1.5F, -1.45F, 0.15F, 0.0F)
		);

		// Slightly tapered white backrest side rails
		chair.addOrReplaceChild(
			"back_rail_right",
			CubeListBuilder.create().texOffs(76, 188).addBox(-0.8F, -17.0F, -0.8F, 2.0F, 17.0F, 2.0F),
			PartPose.offsetAndRotation(-6.8F, -3.5F, 7.6F, 0.0F, 0.0F, -0.04F)
		);
		chair.addOrReplaceChild(
			"back_rail_left",
			CubeListBuilder.create().texOffs(88, 188).addBox(-1.2F, -17.0F, -0.8F, 2.0F, 17.0F, 2.0F),
			PartPose.offsetAndRotation(6.8F, -3.5F, 7.6F, 0.0F, 0.0F, 0.04F)
		);

		// Signature angled upper Y/V lumbar arms branching up to the outer frame corners
		chair.addOrReplaceChild(
			"lumbar_v_right",
			CubeListBuilder.create().texOffs(100, 188).addBox(-0.9F, -10.5F, -0.5F, 2.0F, 11.0F, 1.0F),
			PartPose.offsetAndRotation(-0.6F, -10.8F, 8.4F, 0.0F, 0.0F, -0.44F)
		);
		chair.addOrReplaceChild(
			"lumbar_v_left",
			CubeListBuilder.create().texOffs(110, 188).addBox(-1.1F, -10.5F, -0.5F, 2.0F, 11.0F, 1.0F),
			PartPose.offsetAndRotation(0.6F, -10.8F, 8.4F, 0.0F, 0.0F, 0.44F)
		);

		// True 5-star chrome swivel base: 5 legs spaced evenly at 72° with black dual-wheel casters!
		for (int i = 0; i < 5; i++) {
			float angleRad = (float) (i * (2.0D * Math.PI / 5.0D));
			PartDefinition starLeg = chair.addOrReplaceChild(
				"star_leg_" + i,
				CubeListBuilder.create()
					.texOffs(122, 188).addBox(-0.8F, -0.6F, 0.5F, 2.0F, 1.0F, 10.0F),
				PartPose.offsetAndRotation(0.0F, 9.2F, 0.0F, -0.16F, angleRad, 0.0F)
			);
			starLeg.addOrReplaceChild(
				"caster_" + i,
				CubeListBuilder.create()
					.texOffs(150, 188).addBox(-0.8F, 0.2F, -0.8F, 2.0F, 2.0F, 2.0F) // caster fork & wheel
					.texOffs(160, 188).addBox(-1.1F, 1.2F, -1.0F, 2.0F, 2.0F, 2.0F), // dual wheel rim
				PartPose.offset(0.0F, 0.8F, 9.6F)
			);
		}

		return LayerDefinition.create(mesh, 256, 256);
	}

	@Override
	public void setupAnim(LingguangRobotRenderState state) {
		super.setupAnim(state);

		// Apply 2x sub-voxel precision scaling to head, glowing "灵光" back display, and 3D office chair.
		this.head.xScale = 0.5F;
		this.head.yScale = 0.5F;
		this.head.zScale = 0.5F;
		this.backScreen.xScale = 0.5F;
		this.backScreen.yScale = 0.5F;
		this.backScreen.zScale = 0.5F;
		this.officeChair.xScale = 0.5F;
		this.officeChair.yScale = 0.5F;
		this.officeChair.zScale = 0.5F;

		// Head look rotation
		this.head.yRot = state.yRot * Mth.DEG_TO_RAD;
		this.head.xRot = state.xRot * Mth.DEG_TO_RAD;

		float walkPos = state.walkAnimationPos;
		float walkSpeed = Math.min(1.0F, state.walkAnimationSpeed);
		float stride = Mth.cos(walkPos * 0.6662F) * walkSpeed;
		float breathe = Mth.sin(state.ageInTicks * 0.08F);

		// Legs stride cleanly
		this.rightLeg.xRot = stride * 1.1F;
		this.leftLeg.xRot = -stride * 1.1F;

		// Show 3D ergonomic mesh office chair ONLY in Angry Form
		this.officeChair.visible = state.angry;

		if (state.angry) {
			// Menacing battle stance holding the 3D office chair high & swinging it hard on attacks!
			float swing = state.attackAnim;
			float smashCurve = Mth.sin(swing * Mth.PI);
			float rageTremble = state.permanentlyAngry ? Mth.sin(state.ageInTicks * 0.9F) * 0.035F : 0.0F;

			this.body.xRot = 0.08F + smashCurve * 0.24F;
			this.body.yRot = -0.14F + smashCurve * 0.42F;

			// Right arm brandishes the 3D chair overhead/forward and slams it down on swing
			this.rightArm.xRot = -2.25F + smashCurve * 1.85F + breathe * 0.04F;
			this.rightArm.zRot = 0.16F + rageTremble;
			this.rightArm.yRot = -0.18F + smashCurve * 0.25F;

			// Left arm counterbalances aggressively
			this.leftArm.xRot = -0.55F - stride * 0.55F - smashCurve * 0.35F;
			this.leftArm.zRot = -0.18F - rageTremble;

			// Chair grip pitch follows the overhead smash smoothly
			this.officeChair.xRot = -0.95F + smashCurve * 0.55F;
			this.officeChair.yRot = 0.22F;
			this.officeChair.zRot = -0.12F;
		} else {
			// Calm composed humanoid AI stride
			this.body.xRot = 0.0F;
			this.body.yRot = 0.0F;
			this.rightArm.xRot = -stride * 0.85F;
			this.leftArm.xRot = stride * 0.85F;
			this.rightArm.zRot = 0.06F + breathe * 0.025F;
			this.leftArm.zRot = -0.06F - breathe * 0.025F;
			this.rightArm.yRot = 0.0F;
			this.leftArm.yRot = 0.0F;
		}
	}
}
