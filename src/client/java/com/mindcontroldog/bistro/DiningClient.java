package com.mindcontroldog.bistro;

import com.mindcontroldog.MindControlDogMod;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class DiningClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		Bistro.actors.forEach((id, type) -> {
			if (type == Bistro.DOG) {
				EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, type, PoodleRenderer::new);
			} else {
				EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, type, ctx -> new Human(ctx, id));
			}
		});
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, Bistro.CLOWN, ClownRenderer::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, Bistro.WATER_PEARL, WaterPearlRenderer::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, Bistro.FORCED_SEAT, NoopRenderer::new);

		ClientPlayNetworking.registerGlobalReceiver(
			MingMaoPhotoPayload.TYPE,
			(payload, context) -> context.client().execute(() -> MingMaoPhotoOverlay.show(payload.durationTicks()))
		);
		ClientPlayNetworking.registerGlobalReceiver(
			DomainTimerPayload.TYPE,
			(payload, context) -> context.client().execute(() ->
				DomainTimerOverlay.update(payload.active(), payload.secondsLeft(), payload.remainingCurry())
			)
		);
		HudElementRegistry.addLast(
			MindControlDogMod.id("domain_67_timer_overlay"),
			DomainTimerOverlay::render
		);
		HudElementRegistry.addLast(
			MindControlDogMod.id("ming_mao_photo_overlay"),
			MingMaoPhotoOverlay::render
		);
		ClientTickEvents.END_CLIENT_TICK.register(client -> MingMaoPhotoOverlay.clientTick());
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			MingMaoPhotoOverlay.clear();
			DomainTimerOverlay.clear();
		});
	}

	static final class WaterPearlState extends EntityRenderState {
		float age;
	}

	static final class WaterPearlModel extends EntityModel<WaterPearlState> {
		private final ModelPart outer;
		private final ModelPart core;

		WaterPearlModel() {
			super(mesh());
			this.outer = this.root.getChild("outer");
			this.core = this.root.getChild("core");
		}

		static ModelPart mesh() {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition root = mesh.getRoot();
			// Outer glistening water sphere (3 overlapping bevel boxes -> smooth spherical orb)
			root.addOrReplaceChild(
				"outer",
				CubeListBuilder.create()
					.texOffs(0, 0).addBox(-3.2F, -3.2F, -3.2F, 6.4F, 6.4F, 6.4F)
					.texOffs(0, 12).addBox(-3.8F, -2.2F, -2.2F, 7.6F, 4.4F, 4.4F)
					.texOffs(0, 12).addBox(-2.2F, -3.8F, -2.2F, 4.4F, 7.6F, 4.4F)
					.texOffs(0, 12).addBox(-2.2F, -2.2F, -3.8F, 4.4F, 4.4F, 7.6F),
				PartPose.offset(0.0F, 0.0F, 0.0F)
			);
			// Inner glowing sapphire pearl core
			root.addOrReplaceChild(
				"core",
				CubeListBuilder.create()
					.texOffs(16, 0).addBox(-1.8F, -1.8F, -1.8F, 3.6F, 3.6F, 3.6F),
				PartPose.offset(0.0F, 0.0F, 0.0F)
			);
			return LayerDefinition.create(mesh, 32, 32).bakeRoot();
		}

		@Override
		public void setupAnim(WaterPearlState state) {
			super.setupAnim(state);
			this.outer.yRot = state.age * 0.16F;
			this.outer.xRot = state.age * 0.11F;
			this.core.yRot = -state.age * 0.25F;
			this.core.zRot = state.age * 0.18F;
		}
	}

	static final class WaterPearlRenderer extends EntityRenderer<WaterPearlEntity, WaterPearlState> {
		private static final Identifier TEXTURE = MindControlDogMod.id("textures/entity/water_pearl.png");
		private final WaterPearlModel model = new WaterPearlModel();

		WaterPearlRenderer(EntityRendererProvider.Context ctx) {
			super(ctx);
		}

		@Override
		public WaterPearlState createRenderState() {
			return new WaterPearlState();
		}

		@Override
		public void extractRenderState(WaterPearlEntity entity, WaterPearlState state, float partialTick) {
			super.extractRenderState(entity, state, partialTick);
			state.age = entity.getPearlAge() + partialTick;
		}

		@Override
		public void submit(
			WaterPearlState state,
			PoseStack poseStack,
			SubmitNodeCollector collector,
			CameraRenderState camera
		) {
			poseStack.pushPose();
			poseStack.translate(0.0F, 0.24F, 0.0F);
			collector.submitModel(
				this.model,
				state,
				poseStack,
				RenderTypes.entityTranslucent(TEXTURE),
				LightCoordsUtil.FULL_BRIGHT,
				OverlayTexture.NO_OVERLAY,
				-1,
				null,
				0
			);
			poseStack.popPose();
			super.submit(state, poseStack, collector, camera);
		}
	}

	static class ClownRenderer extends HumanoidMobRenderer<Clown67Entity, HumanoidRenderState, Person> {
		private static final Identifier CHEF_SKIN = MindControlDogMod.id("textures/entity/chef_67.png");

		ClownRenderer(EntityRendererProvider.Context ctx) {
			super(ctx, new Person("chef_67"), 0.5F);
		}

		@Override
		public HumanoidRenderState createRenderState() {
			return new HumanoidRenderState();
		}

		@Override
		public Identifier getTextureLocation(HumanoidRenderState state) {
			return CHEF_SKIN;
		}

		@Override
		protected void scale(HumanoidRenderState state, PoseStack poseStack) {
			poseStack.scale(1.03F, 1.03F, 1.03F);
		}
	}

	static class Human extends HumanoidMobRenderer<Actor, HumanoidRenderState, Person> {
		final Identifier skin;
		final float size;

		Human(EntityRendererProvider.Context ctx, String id) {
			super(ctx, new Person(id), 0.5F);
			this.skin = MindControlDogMod.id("textures/entity/" + id + ".png");
			this.size = switch (id) {
				case "ming_mao" -> 1.12F;
				case "chef_67" -> 1.03F;
				default -> 0.96F;
			};
		}

		@Override
		public HumanoidRenderState createRenderState() {
			return new HumanoidRenderState();
		}

		@Override
		public Identifier getTextureLocation(HumanoidRenderState state) {
			return this.skin;
		}

		@Override
		protected void scale(HumanoidRenderState state, PoseStack poseStack) {
			poseStack.scale(this.size, this.size, this.size);
		}

		@Override
		protected HumanoidModel.ArmPose getArmPose(Actor entity, HumanoidArm arm) {
			ItemStack stack = arm == entity.getMainArm() ? entity.getMainHandItem() : entity.getOffhandItem();
			if (stack.getItem() == Items.SHIELD && entity.isUsingItem()) {
				return HumanoidModel.ArmPose.BLOCK;
			}
			return stack.isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
		}
	}

	static class Person extends HumanoidModel<HumanoidRenderState> {
		final String name;

		Person(String name) {
			super(humanMesh(name));
			this.name = name;
		}

		@Override
		public void setupAnim(HumanoidRenderState state) {
			super.setupAnim(state);
			if (this.name.equals("chef_67")) {
				this.body.xScale = 1.65F;
				this.body.zScale = 1.88F;
				this.body.z -= 0.55F;
				this.rightArm.x -= 2.15F;
				this.leftArm.x += 2.15F;
				this.rightLeg.xScale = this.leftLeg.xScale = 1.35F;
				this.rightLeg.x -= 0.7F;
				this.leftLeg.x += 0.7F;
				this.head.xScale = 1.16F;
			}
			if (this.name.equals("ming_mao")) {
				this.body.xScale = 1.22F;
				this.rightArm.x -= 0.85F;
				this.leftArm.x += 0.85F;
			}
		}
	}

	static ModelPart humanMesh(String id) {
		MeshDefinition mesh = id.equals("yang_yujie")
			? PlayerModel.createMesh(CubeDeformation.NONE, false)
			: HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
		PartDefinition head = mesh.getRoot().getChild("head");
		if (id.equals("wang_guard")) {
			head.addOrReplaceChild(
				"k9",
				CubeListBuilder.create()
					.texOffs(0, 32).addBox(-2.0F, -3.1F, -7.0F, 4.0F, 3.0F, 3.0F)
					.texOffs(15, 32).addBox(-1.0F, -3.3F, -7.5F, 2.0F, 1.0F, 1.0F)
					.texOffs(0, 39).addBox(-5.0F, -7.0F, -1.0F, 2.0F, 5.0F, 3.0F)
					.addBox(3.0F, -7.0F, -1.0F, 2.0F, 5.0F, 3.0F)
					.texOffs(17, 36).addBox(-5.0F, -9.0F, -5.0F, 10.0F, 2.0F, 9.0F)
					.texOffs(0, 48).addBox(-4.0F, -7.3F, -6.0F, 8.0F, 1.0F, 3.0F)
					.texOffs(24, 48).addBox(-1.0F, -9.2F, -5.2F, 2.0F, 2.0F, 1.0F),
				PartPose.ZERO
			);
		}
		if (id.equals("chef_67")) {
			head.addOrReplaceChild(
				"toque",
				CubeListBuilder.create()
					.texOffs(0, 32).addBox(-4.0F, -10.0F, -4.0F, 8.0F, 3.0F, 8.0F)
					.texOffs(0, 43).addBox(-5.0F, -12.0F, -5.0F, 10.0F, 3.0F, 10.0F),
				PartPose.ZERO
			);
		}
		return LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	static class DogState extends LivingEntityRenderState {
		boolean sit;
		float bite;
	}

	static class PoodleRenderer extends MobRenderer<Actor, DogState, PoodleModel> {
		PoodleRenderer(EntityRendererProvider.Context ctx) {
			super(ctx, new PoodleModel(), 0.42F);
		}

		@Override
		public DogState createRenderState() {
			return new DogState();
		}

		@Override
		public Identifier getTextureLocation(DogState state) {
			return MindControlDogMod.id("textures/entity/poodle.png");
		}

		@Override
		public void extractRenderState(Actor entity, DogState state, float partialTick) {
			super.extractRenderState(entity, state, partialTick);
			state.sit = entity.seated();
			state.bite = entity.getSwingAnimation(partialTick);
		}
	}

	static class PoodleModel extends EntityModel<DogState> {
		static ModelPart mesh() {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition root = mesh.getRoot();
			PartDefinition head = root.addOrReplaceChild(
				"head",
				CubeListBuilder.create()
					.texOffs(0, 0).addBox(-4.0F, -4.0F, -4.0F, 8.0F, 7.0F, 7.0F)
					.texOffs(0, 0).addBox(-3.6F, -5.0F, -3.6F, 7.2F, 2.0F, 6.5F)
					.texOffs(0, 0).addBox(-2.0F, 0.0F, -6.5F, 4.0F, 3.0F, 3.0F)
					.texOffs(0, 32).addBox(-1.0F, 0.0F, -7.0F, 2.0F, 1.0F, 1.0F)
					.texOffs(0, 32).addBox(-2.6F, -1.3F, -4.2F, 1.0F, 1.3F, 1.0F)
					.addBox(1.6F, -1.3F, -4.2F, 1.0F, 1.3F, 1.0F)
					.texOffs(35, 2).addBox(-5.5F, -2.0F, -2.6F, 2.5F, 7.0F, 5.0F)
					.addBox(3.0F, -2.0F, -2.6F, 2.5F, 7.0F, 5.0F),
				PartPose.offset(0.0F, 10.0F, -6.0F)
			);
			head.addOrReplaceChild(
				"rose",
				CubeListBuilder.create()
					.texOffs(11, 32).addBox(-4.0F, 0.0F, 0.0F, 9.0F, 0.45F, 0.45F)
					.addBox(-3.0F, -1.0F, 0.1F, 2.0F, 1.0F, 0.4F)
					.texOffs(34, 32).addBox(3.0F, -1.0F, -1.0F, 2.5F, 2.5F, 2.0F)
					.texOffs(46, 32).addBox(3.3F, -1.4F, -1.4F, 1.8F, 2.0F, 1.0F),
				PartPose.offsetAndRotation(0.0F, 2.0F, -6.75F, 0.0F, 0.0F, -0.25F)
			);
			root.addOrReplaceChild(
				"body",
				CubeListBuilder.create()
					.texOffs(0, 15).addBox(-3.0F, -3.0F, -5.0F, 6.0F, 6.0F, 11.0F)
					.texOffs(0, 15).addBox(-4.0F, -4.0F, -7.0F, 8.0F, 8.0F, 6.0F)
					.texOffs(34, 32).addBox(-3.0F, -5.0F, -7.0F, 6.0F, 1.0F, 5.0F),
				PartPose.offset(0.0F, 14.0F, 0.0F)
			);
			root.addOrReplaceChild(
				"tail",
				CubeListBuilder.create()
					.texOffs(0, 0).addBox(-0.8F, -5.0F, -0.8F, 1.6F, 5.0F, 1.6F)
					.addBox(-2.0F, -7.0F, -2.0F, 4.0F, 4.0F, 4.0F),
				PartPose.offset(0.0F, 13.0F, 5.0F)
			);
			for (int i = 0; i < 4; i++) {
				root.addOrReplaceChild(
					"leg" + i,
					CubeListBuilder.create()
						.texOffs(0, 0).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 8.0F, 2.0F)
						.addBox(-1.7F, 4.0F, -1.7F, 3.4F, 3.0F, 3.4F)
						.addBox(-1.4F, 6.5F, -2.0F, 2.8F, 1.5F, 3.0F),
					PartPose.offset(i % 2 == 0 ? -2.1F : 2.1F, 16.0F, i < 2 ? -4.0F : 4.0F)
				);
			}
			return LayerDefinition.create(mesh, 64, 64).bakeRoot();
		}

		PoodleModel() {
			super(mesh());
		}

		@Override
		public void setupAnim(DogState state) {
			super.setupAnim(state);
			ModelPart head = this.root.getChild("head");
			ModelPart body = this.root.getChild("body");
			ModelPart tail = this.root.getChild("tail");
			head.yRot = state.yRot * 0.015F;
			head.xRot = state.xRot * 0.015F + (float) Math.sin(state.bite * Math.PI) * 0.5F;
			head.getChild("rose").visible = state.sit;
			tail.xRot = -0.55F;
			tail.zRot = 0.52F * (float) Math.sin(0.38D * state.ageInTicks);
			if (state.sit) {
				head.y = 10.0F;
				head.z = -3.0F;
				body.xRot = -0.78F;
				body.y = 17.0F;
				body.z = 1.0F;
				tail.y = 20.0F;
				tail.z = 5.0F;
				tail.xRot = -1.1F;
			}
			for (int i = 0; i < 4; i++) {
				ModelPart leg = this.root.getChild("leg" + i);
				if (state.sit) {
					leg.z = i < 2 ? -3.0F : 5.0F;
					if (i >= 2) {
						leg.xRot = -1.5F;
						leg.y = 22.0F;
					}
				} else {
					leg.xRot = (float) Math.cos(state.walkAnimationPos * 0.7F)
						* state.walkAnimationSpeed
						* (i == 0 || i == 3 ? 1.3F : -1.3F);
				}
			}
		}
	}
}
