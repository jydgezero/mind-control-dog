package com.mindcontroldog.titan;

import com.mindcontroldog.MindControlDogMod;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class TitanClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Apparitions.register();
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, TitanPack.BOSS, Renderer::new);

        KeyMapping gauntletMenuKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.mindcontroldog.gauntlet_menu", InputConstants.KEY_LALT, KeyMapping.Category.GAMEPLAY)
        );
        ClientPlayNetworking.registerGlobalReceiver(
                GauntletModePayload.Sync.TYPE,
                (payload, context) -> context.client().execute(() -> GauntletClientHud.onServerSync(payload.skillId()))
        );
        ClientTickEvents.END_CLIENT_TICK.register(mc -> GauntletClientHud.clientTick(mc, gauntletMenuKey));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> GauntletClientHud.clear());
        HudElementRegistry.addLast(
                MindControlDogMod.id("gauntlet_skill_hud"),
                graphics -> GauntletClientHud.renderHud(graphics, gauntletMenuKey)
        );
    }

    static class State extends LivingEntityRenderState {
        int attack;
        float time;
    }

    static final class Renderer extends MobRenderer<Titan, State, Model> {
        private static final Identifier SKIN = MindControlDogMod.id("textures/entity/mie_jian_guo.png");

        Renderer(EntityRendererProvider.Context context) {
            super(context, new Model(), 0.89F);
        }

        @Override
        public State createRenderState() {
            return new State();
        }

        @Override
        public Identifier getTextureLocation(State state) {
            return SKIN;
        }

        @Override
        public void extractRenderState(Titan entity, State state, float partialTicks) {
            super.extractRenderState(entity, state, partialTicks);
            state.attack = entity.action();
            state.time = entity.actionProgress(partialTicks);
        }
    }

    static class Model extends EntityModel<State> {
        Model() {
            super(mesh());
        }

        static ModelPart mesh() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            Boxes torsoBoxes = new Boxes()
                    .bar(1, 0.0F, -17.0F, -4.0F, 14.0F, 16.5F, 8.0F)
                    .bar(2, 0.0F, -16.0F, -4.7F, 16.0F, 8.0F, 9.4F)
                    .bar(3, 0.0F, -10.0F, -4.2F, 14.6F, 7.0F, 8.4F)
                    .bar(2, 0.0F, -5.0F, -4.45F, 15.0F, 4.0F, 8.9F)
                    .bar(0, 0.0F, -1.7F, -4.6F, 15.4F, 2.2F, 9.2F)
                    .bar(6, 0.0F, -0.4F, -4.65F, 15.5F, 0.48F, 9.3F)
                    .bar(32, 0.0F, -17.05F, -4.8F, 14.6F, 4.7F, 9.6F)
                    .bar(6, 0.0F, -15.0F, -4.95F, 15.5F, 2.1F, 1.0F)
                    .bar(6, 0.0F, -12.95F, -4.93F, 11.0F, 1.15F, 1.0F)
                    .bar(6, 0.0F, -11.9F, -4.91F, 5.5F, 0.94F, 1.0F)
                    .bar(1, 0.0F, -11.04F, -4.9F, 1.1F, 9.48F, 1.0F)
                    .bar(7, 0.0F, -16.9F, -5.05F, 0.42F, 15.25F, 1.0F)
                    .bar(20, 0.0F, -15.83F, -5.21F, 0.75F, 1.06F, 0.5F)
                    .bar(1, 0.0F, -18.25F, -3.35F, 9.2F, 2.0F, 7.0F)
                    .bar(9, 0.0F, -19.0F, -3.4F, 7.0F, 3.0F, 6.8F);
            for (int side : new int[]{-1, 1}) {
                torsoBoxes
                        .bar(3, side * 4.2F, -18.76F, -4.06F, 2.6F, 2.1F, 8.8F)
                        .bar(4, side * 4.2F, -18.86F, -4.3F, 2.8F, 0.6F, 9.0F)
                        .bar(2, side * 3.25F, -17.83F, -4.94F, 2.1F, 1.5F, 1.2F)
                        .bar(1, side * 2, -17.08F, -5.06F, 1.6F, 1.15F, 1.3F)
                        .bar(0, side, -16.4F, -5.06F, 1.0F, 0.9F, 1.3F)
                        .bar(1, side * 6.7F, -7.0F, -4.48F, 0.7F, 4.0F, 0.8F)
                        .bar(1, side * 5.9F, -4.4F, -4.55F, 1.3F, 0.65F, 0.8F)
                        .bar(4, side * 4.2F, -3.7F, -4.52F, 2.3F, 0.55F, 0.7F);
            }
            PartDefinition torso = torsoBoxes.part(root, "torso", 0.0F, 6.0F, 0.0F);
            for (int side : new int[]{-1, 1}) {
                new Boxes()
                        .bar(32, 0.0F, 0.0F, 0.0F, 0.72F, 5.0F, 0.47F)
                        .part(torso, "welt" + side, side * 6.9F, -7.5F, -4.78F);
                legs(root, side);
                arms(torso, side);
            }
            head(torso);
            return LayerDefinition.create(mesh, 512, 512).bakeRoot();
        }

        static void head(PartDefinition torso) {
            Boxes headBoxes = new Boxes()
                    .bar(8, 0.0F, -11.0F, -4.75F, 10.5F, 9.8F, 9.5F)
                    .bar(8, 0.0F, -11.72F, -4.1F, 9.0F, 1.2F, 8.2F)
                    .bar(13, 0.0F, -11.78F, -3.7F, 6.8F, 0.27F, 5.95F)
                    .bar(9, 0.0F, -5.0F, -5.07F, 9.8F, 4.85F, 9.1F)
                    .bar(8, 0.0F, -4.15F, -5.88F, 9.3F, 4.2F, 5.0F)
                    .bar(9, 0.0F, -1.05F, -5.44F, 8.3F, 1.75F, 4.7F)
                    .bar(10, 0.0F, -3.32F, -5.96F, 7.55F, 0.7F, 0.48F)
                    .bar(12, 0.0F, -3.46F, -6.02F, 6.81F, 0.38F, 0.48F)
                    .bar(13, 0.0F, -2.93F, -6.01F, 4.85F, 0.36F, 0.38F)
                    .bar(8, 0.0F, -7.2F, -5.4F, 1.5F, 2.9F, 1.45F)
                    .bar(13, 0.0F, -6.45F, -5.65F, 0.64F, 1.7F, 1.16F)
                    .bar(8, 0.0F, -5.45F, -6.2F, 2.55F, 1.1F, 1.7F)
                    .bar(10, 0.0F, -4.56F, -6.11F, 2.25F, 0.44F, 1.0F)
                    .bar(9, 0.0F, -9.28F, -4.8F, 4.5F, 0.25F, 0.45F)
                    .bar(9, 0.0F, -8.66F, -4.8F, 6.4F, 0.23F, 0.45F);
            for (int side : new int[]{-1, 1}) {
                headBoxes
                        .bar(9, side * 5.25F, -7.4F, -1.1F, 1.46F, 3.8F, 2.4F)
                        .bar(10, side * 5.48F, -6.6F, -1.22F, 0.9F, 2.1F, 1.4F)
                        .bar(8, side * 4, -5.64F, -5.33F, 2.14F, 1.7F, 2.9F)
                        .bar(9, side * 3.65F, -5.9F, -5.53F, 2.2F, 0.52F, 1.45F)
                        .bar(13, side * 3.93F, -5.49F, -5.55F, 1.81F, 0.48F, 1.0F)
                        .bar(10, side * 2.95F, -4.97F, -5.79F, 0.51F, 1.2F, 1.0F)
                        .bar(10, side * 3.48F, -4.43F, -5.99F, 0.61F, 0.97F, 1.0F)
                        .bar(12, side * 3.51F, -3.94F, -6.06F, 0.52F, 0.71F, 0.5F)
                        .bar(10, side * 2.55F, -7.48F, -5.02F, 3.74F, 1.65F, 1.3F)
                        .bar(12, side * 2.49F, -7.18F, -5.25F, 3.25F, 1.3F, 0.75F)
                        .bar(15, side * 2.35F, -6.92F, -5.33F, 2.46F, 0.76F, 0.75F)
                        .bar(12, side * 2.12F, -6.96F, -5.44F, 0.95F, 0.9F, 0.55F)
                        .bar(30, side * 2.12F, -6.89F, -5.48F, 0.42F, 0.38F, 0.55F)
                        .bar(9, side * 1.02F, -7.81F, -5.2F, 0.95F, 0.95F, 1.0F);
            }
            for (int i = -3; i <= 3; i++) {
                float y = -2.35F + 0.15F * Math.abs(i);
                headBoxes
                        .bar(10, i * 1.06F, y, -5.97F, 0.32F, -y, 0.45F)
                        .bar(9, i * 1.06F, -0.02F, -5.53F, 0.32F, 0.48F, 0.37F);
            }
            PartDefinition head = headBoxes.part(torso, "head", 0.0F, -17.45F, -0.7F);
            for (int side : new int[]{-1, 1}) {
                new Boxes()
                        .bar(8, 0.0F, -0.64F, -0.15F, 4.0F, 0.85F, 1.3F)
                        .bar(10, 0.0F, -0.02F, -0.16F, 4.0F, 0.5F, 1.4F)
                        .bar(12, 0.0F, 0.23F, -0.21F, 3.8F, 0.37F, 1.4F)
                        .part(head, "brow" + side, side * 2.55F, -7.42F, -5.38F);
            }
        }

        static void legs(PartDefinition root, int side) {
            Boxes thighBoxes = new Boxes()
                    .bar(2, 0.0F, -1.0F, -3.55F, 7.14F, 9.8F, 7.3F)
                    .bar(1, 0.0F, -0.2F, 2.75F, 6.67F, 9.0F, 1.27F)
                    .bar(3, side * 2.72F, -0.15F, -3.65F, 0.7F, 8.24F, 1.1F)
                    .bar(2, side * 3.36F, 0.3F, -3.1F, 0.68F, 7.95F, 6.78F)
                    .bar(32, side * 3.7F, 0.22F, -1.8F, 0.33F, 8.66F, 1.1F)
                    .bar(32, side * 3.7F, 0.22F, -0.21F, 0.33F, 8.66F, 0.47F)
                    .bar(4, 0.0F, 6.2F, -3.65F, 4.6F, 0.5F, 1.04F);
            PartDefinition leg = thighBoxes.part(root, "leg" + side, side * 3.62F, 6.0F, 0.0F);

            Boxes shinBoxes = new Boxes()
                    .bar(2, 0.0F, -1.0F, -3.23F, 6.66F, 8.0F, 6.5F)
                    .bar(1, 0.0F, -0.75F, -3.45F, 6.7F, 1.4F, 6.85F)
                    .bar(3, 0.0F, 0.6F, -3.36F, 6.45F, 1.63F, 1.0F)
                    .bar(1, 0.0F, 5.0F, -3.48F, 6.6F, 1.22F, 6.86F)
                    .bar(32, side * 3.33F, -0.63F, -1.8F, 0.42F, 6.66F, 1.1F)
                    .bar(32, side * 3.33F, -0.63F, -0.21F, 0.42F, 6.66F, 0.47F)
                    .bar(0, 0.0F, 5.7F, -4.0F, 6.75F, 2.68F, 7.5F)
                    .bar(7, 0.0F, 7.5F, -6.58F, 7.2F, 1.5F, 10.45F)
                    .bar(6, 0.0F, 7.43F, -6.74F, 7.35F, 0.82F, 10.7F)
                    .bar(32, 0.0F, 6.28F, -6.63F, 6.9F, 1.21F, 3.4F)
                    .bar(4, 0.0F, 5.93F, -5.83F, 4.52F, 1.4F, 2.29F)
                    .bar(6, 0.0F, 5.75F, -4.98F, 3.87F, 0.94F, 0.51F)
                    .bar(6, 0.0F, 5.48F, -4.15F, 3.87F, 1.11F, 0.55F);
            shinBoxes.part(leg, "shin", 0.0F, 9.0F, 0.0F);
        }

        static void arms(PartDefinition torso, int side) {
            new Boxes()
                    .bar(2, 0.0F, -2.92F, -3.5F, 6.75F, 10.92F, 7.0F)
                    .bar(3, 0.0F, -2.35F, -3.86F, 6.2F, 7.94F, 1.39F)
                    .bar(3, 0.0F, -2.0F, -3.4F, 7.46F, 6.6F, 6.66F)
                    .bar(3, 0.0F, -3.41F, -2.84F, 5.56F, 1.66F, 5.75F)
                    .bar(3, side * 3.12F, -1.9F, -2.95F, 1.16F, 8.0F, 6.0F)
                    .bar(4, side * 3.84F, -0.6F, -2.51F, 0.35F, 3.21F, 0.98F)
                    .bar(32, side * 3.88F, -1.79F, -1.05F, 0.41F, 8.0F, 1.1F)
                    .bar(32, side * 3.88F, -1.79F, 0.61F, 0.41F, 8.0F, 0.48F)
                    .bar(32, 0.0F, -3.46F, -1.05F, 5.48F, 0.37F, 1.1F)
                    .bar(1, 0.0F, 5.88F, -3.67F, 6.9F, 2.4F, 7.31F)
                    .part(torso, "upper" + side, side * 9.42F, -13.24F, 0.0F);

            Boxes foreBoxes = new Boxes()
                    .bar(2, 0.0F, -2.05F, -3.41F, 6.72F, 9.52F, 6.82F)
                    .bar(3, 0.0F, -1.2F, -3.57F, 5.26F, 5.77F, 1.26F)
                    .bar(4, 0.0F, 0.6F, -3.61F, 3.65F, 0.69F, 0.86F)
                    .bar(1, 0.0F, 3.4F, -3.62F, 6.62F, 1.34F, 7.18F)
                    .bar(1, 0.0F, 5.0F, -3.18F, 6.3F, 2.95F, 6.39F);
            for (int i = 0; i < 2; i++) {
                foreBoxes.bar(6, 0.0F, 5.6F + i * 1.16F, -3.25F, 6.55F, 0.57F, 6.55F);
            }
            if (side < 0) {
                foreBoxes
                        .bar(16, 0.0F, 1.65F, -3.85F, 7.65F, 5.86F, 7.62F)
                        .bar(19, 0.0F, 1.68F, -3.98F, 7.78F, 0.82F, 7.87F)
                        .bar(20, 0.0F, 1.9F, -4.1F, 7.57F, 0.33F, 1.27F)
                        .bar(17, 0.0F, 2.84F, -3.95F, 7.69F, 3.81F, 7.84F)
                        .bar(18, 0.0F, 3.06F, -4.15F, 5.12F, 3.37F, 1.2F)
                        .bar(19, 0.0F, 4.0F, -4.28F, 3.06F, 3.0F, 1.19F)
                        .bar(20, 0.0F, 5.1F, -4.41F, 1.43F, 1.71F, 1.12F)
                        .bar(19, 0.0F, 6.45F, -4.01F, 7.85F, 0.91F, 7.92F);
                for (int s : new int[]{-1, 1}) {
                    foreBoxes.bar(19, s * 3.08F, 2.82F, -4.1F, 0.65F, 3.67F, 1.0F);
                }
            }
            foreBoxes.part(torso, "fore" + side, 0.0F, 0.0F, 0.0F);

            if (side > 0) {
                Boxes handBoxes = new Boxes()
                        .bar(9, 0.0F, -0.55F, -2.45F, 5.49F, 5.25F, 4.9F)
                        .bar(8, -2.0F, 0.32F, -2.79F, 2.27F, 3.11F, 2.0F);
                for (int i = 0; i < 4; i++) {
                    handBoxes.bar(8, (i - 1.5F) * 1.34F, 2.34F, -2.57F, 1.21F, 2.59F, 4.63F);
                }
                handBoxes.part(torso, "hand1", 0.0F, 0.0F, 0.0F);
            } else {
                Boxes gauntletBoxes = new Boxes()
                        .bar(16, 0.0F, -0.75F, -2.37F, 6.87F, 5.65F, 4.7F)
                        .bar(17, 0.0F, -0.6F, -2.65F, 6.6F, 4.62F, 5.16F)
                        .bar(19, 0.0F, -0.6F, -2.8F, 5.52F, 4.14F, 0.94F)
                        .bar(16, 0.0F, -0.07F, -3.0F, 3.0F, 2.84F, 0.81F)
                        .bar(20, 0.0F, 0.17F, -3.16F, 2.58F, 2.31F, 0.85F)
                        .bar(29, 0.0F, 0.41F, -3.33F, 1.99F, 1.82F, 0.89F)
                        .bar(30, -0.39F, 0.57F, -3.5F, 0.68F, 0.68F, 0.59F)
                        .bar(18, 0.0F, -0.04F, 2.27F, 5.67F, 4.35F, 0.45F)
                        .bar(16, 0.0F, 0.61F, 2.69F, 3.01F, 2.9F, 0.31F)
                        .bar(20, 0.0F, 0.94F, 2.91F, 2.39F, 2.31F, 0.38F)
                        .bar(18, 3.68F, 0.53F, -1.75F, 1.91F, 3.41F, 4.09F)
                        .bar(28, 3.67F, 1.69F, -2.03F, 1.23F, 1.38F, 0.66F)
                        .bar(21, 3.39F, 1.73F, -2.16F, 0.53F, 0.57F, 0.53F);
                PartDefinition hand = gauntletBoxes.part(torso, "hand-1", 0.0F, 0.0F, 0.0F);
                for (int i = 0; i < 4; i++) {
                    float fx = (1.5F - i) * 1.75F;
                    new Boxes()
                            .bar(17, 0.0F, -0.85F, -2.72F, 1.68F, 2.6F, 4.95F)
                            .bar(20, 0.0F, -0.68F, -2.87F, 1.56F, 1.76F, 4.8F)
                            .bar(24 + i, 0.0F, -0.45F, -3.1F, 1.29F, 1.33F, 0.87F)
                            .bar(24 + i, 0.0F, 1.04F, -2.58F, 1.2F, 0.24F, 1.91F)
                            .bar(30, -0.29F, -0.38F, -3.18F, 0.45F, 0.45F, 0.44F)
                            .bar(18, 0.0F, 1.17F, -2.0F, 1.52F, 0.83F, 3.48F)
                            .part(hand, "finger" + i, fx, 3.75F, 0.0F);
                }
                new Boxes()
                        .bar(30, 0.0F, 1.36F, 3.23F, 1.62F, 1.55F, 0.44F)
                        .part(hand, "charge", 0.0F, 0.0F, 0.0F);
                new Boxes()
                        .bar(26, 0.0F, 0.93F, 3.23F, 2.42F, 2.32F, 0.53F)
                        .bar(14, 0.0F, 1.58F, 3.62F, 1.06F, 1.01F, 0.34F)
                        .part(hand, "reality", 0.0F, 0.0F, 0.0F);
            }
        }

        private static float ease(float min, float max, float value) {
            float t = Math.clamp((value - min) / (max - min), 0.0F, 1.0F);
            return t * t * (3.0F - 2.0F * t);
        }

        private static Quaternionf point(Vector3f dir) {
            return new Quaternionf().rotationTo(0.0F, 1.0F, 0.0F, dir.x, dir.y, dir.z);
        }

        private static void joint(ModelPart part, Vector3f pos, Quaternionf rot) {
            part.setPos(pos.x, pos.y, pos.z);
            Vector3f euler = rot.getEulerAnglesZYX(new Vector3f());
            part.setRotation(euler.x, euler.y, euler.z);
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            float time = state.time;
            float rise = ease(0.0F, 0.26F, time);
            float strike = ease(0.23F, 0.45F, time);
            float fade = 1.0F - ease(0.69F, 1.0F, time);
            if (state.attack == 7) {
                strike = ease(0.25F, 0.42F, time);
                fade = 1.0F - ease(0.73F, 1.0F, time);
            }
            if (state.attack == 8) {
                rise = ease(0.0F, 0.095F, time);
                strike = 1.0F;
                fade = 1.0F - ease(0.78F, 1.0F, time);
            }
            if (state.attack == 9) {
                rise = ease(0.0F, 0.18F, time);
                strike = ease(0.45F, 0.76F, time);
                fade = 1.0F - ease(0.84F, 1.0F, time);
            }
            float weight = state.attack != 0 ? rise * fade : 0.0F;
            float peak = strike * weight;
            float breath = (float) Math.sin(state.ageInTicks * 0.085D);
            float walkPos = state.walkAnimationPos * 0.62F;
            float walkAmp = Math.clamp(state.walkAnimationSpeed * 2.6F, 0.0F, 1.0F);
            float stride = (float) Math.sin(walkPos) * walkAmp * (1.0F - weight);
            float aimX = Math.clamp(state.xRot * 0.01745F, -0.85F, 0.9F);
            if (state.attack >= 5) {
                aimX = 0.0F;
            }

            ModelPart torso = this.root.getChild("torso");
            ModelPart head = torso.getChild("head");
            torso.y += 0.16F * breath + 0.32F * Math.abs(stride);
            torso.yRot = 0.17F * stride;
            torso.xRot = 0.08F * stride * stride;
            if (state.attack == 1) {
                torso.yRot += weight * (0.58F - strike * 0.97F);
                torso.xRot += weight * (-0.13F + strike * 0.29F);
            } else if (state.attack == 4) {
                torso.yRot += 0.49F * weight;
                torso.xRot += 0.1F * weight;
            } else {
                torso.yRot -= 0.19F * peak;
            }
            if (state.attack == 5) {
                torso.yRot = -0.38F * weight;
                head.zRot = 0.2F * weight;
            }
            if (state.attack == 6) {
                torso.xRot = -0.24F * peak;
            }
            if (state.attack == 7) {
                torso.yRot = weight * (0.66F - 1.11F * strike);
                torso.xRot = weight * (0.28F - 0.63F * strike);
                torso.y += weight * (2.7F - 3.42F * strike);
            }
            if (state.attack == 8) {
                torso.xRot = 0.64F * weight;
            }
            if (state.attack == 9) {
                torso.xRot = weight * (-0.28F + 0.86F * strike);
                torso.y += 1.76F * peak;
            }
            torso.z = 15.0F * torso.xRot * 0.16F;

            head.xRot = aimX * 0.82F - torso.xRot - 0.16F * (1.0F - weight) + 0.025F * breath;
            head.yRot = state.yRot * 0.015F - torso.yRot * 0.86F;
            head.zRot = -0.045F * (1.0F - weight) + (state.attack == 5 ? 0.19F * weight : 0.0F);
            if (state.attack == 8) {
                head.xRot = 0.5F * weight;
            }
            if (state.attack == 7) {
                head.xRot = -0.41F * peak;
            }

            for (int side : new int[]{-1, 1}) {
                torso.getChild("welt" + side).zRot = side * 0.45F;
                head.getChild("brow" + side).zRot = -side * (0.178F + 0.08F * peak);
                ModelPart leg = this.root.getChild("leg" + side);
                leg.zRot = -side * 0.069F;
                leg.yRot = -side * 0.13F;
                leg.xRot = side * (stride * 0.61F + 0.2F * weight);
                leg.getChild("shin").xRot = Math.max(0.0F, side * (float) Math.cos(walkPos)) * 0.45F * walkAmp * (1.0F - weight) + weight * 0.08F;
                arm(torso, side, state, weight, strike, stride, walkAmp, breath, aimX);
            }
        }

        private static void arm(
                ModelPart torso,
                int side,
                State state,
                float weight,
                float strike,
                float stride,
                float walkAmp,
                float breath,
                float aimX
        ) {
            boolean gauntlet = side < 0;
            float time = state.time;
            ModelPart upper = torso.getChild("upper" + side);
            ModelPart fore = torso.getChild("fore" + side);
            ModelPart hand = torso.getChild("hand" + side);

            Vector3f shoulder = new Vector3f(upper.x, upper.y, upper.z);
            Vector3f u = new Vector3f(gauntlet ? 0.03F : -0.55F, gauntlet ? 2.8F : 7.15F, gauntlet ? -8.1F : -5.51F);
            Vector3f f = new Vector3f(-side * 8.23F, gauntlet ? -1.28F : -0.48F, gauntlet ? -0.68F : -3.46F);
            float walkWeight = walkAmp * (1.0F - weight);
            u.lerp(new Vector3f(side * 1.4F, 8.86F, side * stride * 5.62F - 1.0F), walkWeight);
            f.lerp(new Vector3f(side * 0.36F, 7.46F, side * stride * 4.42F - 3.2F), walkWeight);

            Vector3f au = new Vector3f(side * 2.6F, 7.8F, 2.5F);
            Vector3f af = new Vector3f(-side * 2.4F, 4.1F, -6.1F);
            if (gauntlet) {
                switch (state.attack) {
                    case 1 -> {
                        au.set(-5.2F, 3.9F, 4.74F).lerp(new Vector3f(1.62F, -1.0F, -8.75F), strike);
                        af.set(-1.1F, -4.3F, -7.0F).lerp(new Vector3f(1.2F, -0.77F, -7.5F), strike);
                    }
                    case 2 -> {
                        au.set(-3.0F, 5.7F, -6.0F).lerp(new Vector3f(-2.0F, -2.5F, -8.7F), strike);
                        af.set(1.0F, -7.0F, -3.0F).lerp(new Vector3f(5.0F, 2.3F, -7.8F), strike);
                    }
                    case 3 -> {
                        au.set(-1.0F, 7.8F, 3.1F).lerp(new Vector3f(1.45F, -0.32F, -8.7F), strike);
                        af.set(2.9F, -5.9F, -5.1F).lerp(new Vector3f(1.36F, -0.45F, -7.5F), strike);
                    }
                    case 4 -> {
                        au.set(-5.0F, 3.3F, -5.6F).lerp(new Vector3f(-6.6F, -2.6F, -4.5F), strike);
                        af.set(2.0F, -6.5F, -3.0F).lerp(new Vector3f(-1.0F, -7.0F, -2.0F), strike);
                    }
                    default -> {
                    }
                }
                au.rotateX(aimX * strike);
                af.rotateX(aimX * strike);
            } else if (state.attack == 4) {
                au.set(4.0F, 7.0F, 1.0F);
                af.set(-4.0F, 5.0F, -3.0F);
            }

            switch (state.attack) {
                case 5 -> {
                    if (gauntlet) {
                        au.set(-5.0F, 3.0F, -5.0F);
                        af.set(5.0F, -7.0F, -2.0F).lerp(new Vector3f(4.0F, -3.0F, -6.0F), strike);
                    } else {
                        au.set(2.0F, 8.0F, 1.0F);
                        af.set(-6.0F, 2.0F, -5.0F);
                    }
                }
                case 6 -> {
                    au.set(side * 5, 5.0F, -2.0F).lerp(new Vector3f(side * 7, -4.0F, -1.0F), strike);
                    af.set(-side * 5, -1.0F, -6.0F).lerp(new Vector3f(side * 2, -7.0F, -3.0F), strike);
                }
                case 7 -> {
                    if (gauntlet) {
                        au.set(-4.0F, 6.0F, 3.0F).lerp(new Vector3f(1.0F, -4.0F, -7.0F), strike);
                        af.set(2.0F, 5.0F, -5.0F).lerp(new Vector3f(2.0F, -7.0F, -2.0F), strike);
                    } else {
                        au.set(3.0F, 7.0F, 1.0F);
                        af.set(-3.0F, 5.0F, -4.0F);
                    }
                }
                case 8 -> {
                    au.set(-side * 2, 4.0F, -7.0F);
                    af.set(-side * 4, 5.0F, -6.0F);
                }
                case 9 -> {
                    au.set(side * 2, -8.0F, -2.0F).lerp(new Vector3f(-side, 1.0F, -8.0F), strike);
                    af.set(-side * 5, -5.0F, -4.0F).lerp(new Vector3f(-side * 4, 3.0F, -6.0F), strike);
                }
                default -> {
                }
            }

            u.lerp(au, weight).normalize(8.73F);
            f.lerp(af, weight).normalize(7.58F);
            Vector3f elbow = shoulder.add(u, new Vector3f());
            Vector3f wrist = elbow.add(f, new Vector3f());
            Quaternionf foreRot = point(f);
            joint(upper, shoulder, point(u));
            joint(fore, elbow, foreRot);

            if (gauntlet) {
                float open = (state.attack == 2 || state.attack == 3 || state.attack == 5 || state.attack == 8) ? weight : 0.0F;
                if (open > 0.0F) {
                    Quaternionf palm = new Quaternionf()
                            .rotationX(-3.12F + aimX * strike + (state.attack == 2 ? 0.38F * strike : (state.attack == 8 ? -0.87F : 0.0F)))
                            .rotateZ(state.attack == 2 ? 0.75F * strike : 0.0F);
                    foreRot.slerp(palm, open);
                }
                hand.getChild("charge").visible = open > 0.78F && (state.attack == 3 || state.attack == 8 || state.attack == 5);
                hand.getChild("reality").visible = open > 0.78F && state.attack == 2;
                for (int i = 0; i < 4; i++) {
                    ModelPart finger = hand.getChild("finger" + i);
                    finger.zRot = (i - 1.5F) * 0.12F * open;
                    finger.xRot = 0.045F * (1.0F - open);
                }
            }
            joint(hand, wrist, foreRot);
        }

        static final class Boxes {
            final CubeListBuilder builder = CubeListBuilder.create();

            Boxes box(int tile, float x, float y, float z, float w, float h, float d) {
                this.builder.texOffs((tile % 8) * 64, (tile / 8) * 48).addBox(x, y, z, w, h, d);
                return this;
            }

            Boxes bar(int tile, float cx, float y, float z, float w, float h, float d) {
                return this.box(tile, cx - w / 2.0F, y, z, w, h, d);
            }

            PartDefinition part(PartDefinition parent, String name, float x, float y, float z) {
                return parent.addOrReplaceChild(name, this.builder, PartPose.offset(x, y, z));
            }
        }
    }
}
