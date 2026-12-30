package com.mindcontroldog.client;

import com.mindcontroldog.client.model.LingguangRobotModel;
import com.mindcontroldog.client.model.MindControlDogModel;
import com.mindcontroldog.client.model.ShandongPersonModel;
import com.mindcontroldog.client.render.GuoJianingRenderer;
import com.mindcontroldog.client.render.LingguangRobotRenderer;
import com.mindcontroldog.client.render.MindControlDogRenderer;
import com.mindcontroldog.client.render.ShandongPersonRenderer;
import com.mindcontroldog.client.render.TanZhanRenderer;
import com.mindcontroldog.client.render.YiShuRenderer;
import com.mindcontroldog.client.render.ZhangChenyuRenderer;
import com.mindcontroldog.registry.ModEntities;
import com.mindcontroldog.registry.ModParticles;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.particle.WaterDropParticle;
import net.minecraft.client.renderer.entity.EntityRenderers;

public class MindControlDogClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ParticleProviderRegistry.getInstance().register(
			ModParticles.WHITE_WATER_DROPLET,
			WaterDropParticle.Provider::new
		);
		ModelLayerRegistry.registerModelLayer(
			MindControlDogModel.LAYER_LOCATION,
			MindControlDogModel::createBodyLayer
		);
		ModelLayerRegistry.registerModelLayer(
			ShandongPersonModel.LAYER_LOCATION,
			ShandongPersonModel::createBodyLayer
		);
		ModelLayerRegistry.registerModelLayer(
			LingguangRobotModel.LAYER_LOCATION,
			LingguangRobotModel::createBodyLayer
		);
		EntityRenderers.register(
			BuiltInClientRegistries.ENTITY_RENDERER,
			ModEntities.MIND_CONTROL_DOG,
			MindControlDogRenderer::new
		);
		EntityRenderers.register(
			BuiltInClientRegistries.ENTITY_RENDERER,
			ModEntities.TAN_ZHAN,
			TanZhanRenderer::new
		);
		EntityRenderers.register(
			BuiltInClientRegistries.ENTITY_RENDERER,
			ModEntities.ZHANG_CHENYU,
			ZhangChenyuRenderer::new
		);
		EntityRenderers.register(
			BuiltInClientRegistries.ENTITY_RENDERER,
			ModEntities.SHANDONG_PERSON,
			ShandongPersonRenderer::new
		);
		EntityRenderers.register(
			BuiltInClientRegistries.ENTITY_RENDERER,
			ModEntities.YI_SHU,
			YiShuRenderer::new
		);
		EntityRenderers.register(
			BuiltInClientRegistries.ENTITY_RENDERER,
			ModEntities.GUO_JIANING,
			GuoJianingRenderer::new
		);
		EntityRenderers.register(
			BuiltInClientRegistries.ENTITY_RENDERER,
			ModEntities.LINGGUANG_ROBOT,
			LingguangRobotRenderer::new
		);
	}
}
