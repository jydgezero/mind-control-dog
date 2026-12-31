package com.mindcontroldog.mj;

import java.io.*;
import java.nio.charset.StandardCharsets;
import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import static com.mindcontroldog.MindControlDogMod.id;

public final class MJClient implements ClientModInitializer {
    @Override public void onInitializeClient() {
        MJAerialComboManager.registerClientComboEntityCheck(MJClientCombo::isEntityInCombo);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, MJPack.TYPE, Renderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, MJPack.HOOK, GrappleHookRenderer::new);
        ClientPlayNetworking.registerGlobalReceiver(
            MJGrapplePayload.Sync.TYPE,
            (payload, context) -> context.client().execute(() ->
                MJClientGrapple.onServerSync(payload.active(), payload.cooldownTicks())
            )
        );
        ClientPlayNetworking.registerGlobalReceiver(
            MJGrapplePayload.ComboSync.TYPE,
            (payload, context) -> context.client().execute(() ->
                MJClientCombo.onComboSync(payload)
            )
        );
        ClientTickEvents.START_CLIENT_TICK.register(MJClientGrapple::clientPreTick);
        ClientTickEvents.END_CLIENT_TICK.register(MJClientGrapple::clientPostTick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            MJClientGrapple.clear();
            MJClientCombo.clear(client);
        });
        HudElementRegistry.addLast(id("mj_grapple_hud"), MJClientGrapple::renderHud);
    }

    static final class HookState extends EntityRenderState {
        Vec3 handOffset = Vec3.ZERO;
        boolean hasOwner;
    }

    static final class SilkStrandModel extends EntityModel<HookState> {
        SilkStrandModel() {
            super(createMesh());
        }

        private static ModelPart createMesh() {
            MeshDefinition mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild(
                "rod",
                CubeListBuilder.create().texOffs(0, 0).addBox(-0.38F, 0.0F, -0.38F, 0.76F, 16.0F, 0.76F),
                PartPose.ZERO
            );
            return LayerDefinition.create(mesh, 512, 512).bakeRoot();
        }
    }

    static final class SilkKnotModel extends EntityModel<HookState> {
        SilkKnotModel() {
            super(createMesh());
        }

        private static ModelPart createMesh() {
            MeshDefinition mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild(
                "knot",
                CubeListBuilder.create().texOffs(0, 0).addBox(-1.4F, -1.4F, -1.4F, 2.8F, 2.8F, 2.8F),
                PartPose.ZERO
            );
            return LayerDefinition.create(mesh, 512, 512).bakeRoot();
        }
    }

    static final class GrappleHookRenderer extends EntityRenderer<MJGrappleHookEntity, HookState> {
        private static final Identifier SILK_TEXTURE = id("textures/entity/mj.png");
        private final SilkStrandModel strandModel = new SilkStrandModel();
        private final SilkKnotModel knotModel = new SilkKnotModel();

        GrappleHookRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
        }

        @Override
        public HookState createRenderState() {
            return new HookState();
        }

        @Override
        public boolean shouldRender(MJGrappleHookEntity entity, Frustum frustum, double x, double y, double z, float partialTick) {
            return true;
        }

        @Override
        protected boolean affectedByCulling(MJGrappleHookEntity entity) {
            return false;
        }

        @Override
        public void extractRenderState(MJGrappleHookEntity entity, HookState state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            Entity owner = entity.level().getEntity(entity.getOwnerEntityId());
            if (!(owner instanceof Player player)) {
                state.hasOwner = false;
                state.handOffset = Vec3.ZERO;
                return;
            }
            state.hasOwner = true;
            Vec3 hookPos = entity.getPosition(partialTick);
            Vec3 handPos = computePlayerHandWorldPos(player, partialTick);
            state.handOffset = handPos.subtract(hookPos);
        }

        private static Vec3 computePlayerHandWorldPos(Player player, float partialTick) {
            Minecraft mc = Minecraft.getInstance();
            int side = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
            if (player == mc.player && mc.options.getCameraType().isFirstPerson()) {
                Vec3 eye = player.getEyePosition(partialTick);
                Vec3 forward = player.getViewVector(partialTick);
                Vec3 right = forward.cross(new Vec3(0.0D, 1.0D, 0.0D));
                if (right.lengthSqr() < 1.0E-4D) {
                    right = new Vec3(1.0D, 0.0D, 0.0D);
                } else {
                    right = right.normalize();
                }
                Vec3 up = right.cross(forward).normalize();
                return eye
                    .add(forward.scale(0.55D))
                    .add(right.scale(side * 0.34D))
                    .add(up.scale(-0.14D));
            }
            // Third-person raised MJ swing arm tip position
            float bodyYaw = Mth.lerp(partialTick, player.yBodyRotO, player.yBodyRot) * ((float) Math.PI / 180.0F);
            double sin = Math.sin(bodyYaw);
            double cos = Math.cos(bodyYaw);
            double px = Mth.lerp(partialTick, player.xo, player.getX());
            double py = Mth.lerp(partialTick, player.yo, player.getY());
            double pz = Mth.lerp(partialTick, player.zo, player.getZ());
            double sideOff = side * 0.38D;
            double fwdOff = 0.42D;
            return new Vec3(
                px - cos * sideOff - sin * fwdOff,
                py + player.getBbHeight() * 1.05D,
                pz - sin * sideOff + cos * fwdOff
            );
        }

        @Override
        public void submit(
            HookState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState camera
        ) {
            if (!state.hasOwner) {
                return;
            }
            // Draw small white spider-web anchor knot at the grapple point
            poseStack.pushPose();
            collector.submitModel(
                this.knotModel,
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

            // Draw taut 3D white spider-silk strand from anchor (0,0,0) straight to the player's glove
            double dx = state.handOffset.x;
            double dy = state.handOffset.y;
            double dz = state.handOffset.z;
            float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (len > 0.05F) {
                poseStack.pushPose();
                Quaternionf rot = new Quaternionf().rotationTo(
                    new Vector3f(0.0F, 1.0F, 0.0F),
                    new Vector3f((float) dx / len, (float) dy / len, (float) dz / len)
                );
                poseStack.rotate(rot);
                poseStack.scale(1.0F, len, 1.0F);
                collector.submitModel(
                    this.strandModel,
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
            super.submit(state, poseStack, collector, camera);
        }
    }

    static final class State extends LivingEntityRenderState {
        int action, meals;
        float time;
        boolean happy;
        Vec3 hook;
    }
    static final class Renderer extends MobRenderer<MJ,State,Model> {
        Renderer(EntityRendererProvider.Context c) { super(c, new Model(), .65f); }
        @Override public State createRenderState() { return new State(); }
        @Override public Identifier getTextureLocation(State s) { return id("textures/entity/mj.png"); }
        @Override public void extractRenderState(MJ e, State s, float tick) {
            super.extractRenderState(e,s,tick);
            s.action = e.action();
            s.meals = e.meals();
            s.time = e.elapsed(tick);
            s.happy = e.happy();
            s.hook = Vec3.atCenterOf(e.hook()).subtract(e.getPosition(tick));
        }
    }
    // Each box is [u,v,centreX,bottomY,centreZ,width,height,depth], in 1/16 block units.
    record Part(String name, float x, float y, float[][] boxes) {}
    public static ModelPart mesh() {
        var mesh = new MeshDefinition();
        try (var reader = new InputStreamReader(MJClient.class.getResourceAsStream("/assets/mindcontroldog/mj.json"), StandardCharsets.UTF_8)) {
            for (Part part : new Gson().fromJson(reader, Part[].class)) {
                var builder = CubeListBuilder.create();
                for (float[] b : part.boxes)
                    builder.texOffs((int)b[0],(int)b[1]).addBox(b[2]-b[5]/2-part.x, part.y-b[3]-b[6], -b[4]-b[7]/2, b[5],b[6],b[7]);
                mesh.getRoot().addOrReplaceChild(part.name, builder, PartPose.offset(part.x,24-part.y,0));
            }
        } catch (IOException ex) { throw new UncheckedIOException(ex); }
        mesh.getRoot().addOrReplaceChild("line", CubeListBuilder.create().texOffs(0,0).addBox(-.13f,0,-.13f,.26f,1,.26f), PartPose.ZERO);
        return LayerDefinition.create(mesh,512,512).bakeRoot();
    }
    static final class Model extends EntityModel<State> {
        Model() { super(mesh()); }
        private static float sin(double x) { return (float)Math.sin(x); }
        private static float cos(double x) { return (float)Math.cos(x); }
        @Override public void setupAnim(State s) {
            super.setupAnim(s);
            var head = root.getChild("head");
            var trunk = root.getChild("chest");
            var gut = root.getChild("belly");
            var line = root.getChild("line");
            boolean chew = s.action==MJ.CHEW, punch = s.action==MJ.PUNCH, swing = s.action==MJ.SWING;
            float speed = Math.min(1,s.walkAnimationSpeed);
            float stride = cos(s.walkAnimationPos*.66)*speed;
            float breath = sin(s.ageInTicks*.105);
            float bounce = s.happy ? Math.abs(sin(s.ageInTicks*.28))*1.4f : 0;
            float bite = chew ? .5f-.5f*cos(s.time*1.257) : 0;
            float twist = punch ? sin((s.time+1)*Math.PI/4) : 0;
            head.yRot = (float)Math.toRadians(s.yRot)*.86f;
            head.xRot = (float)Math.toRadians(s.xRot)*.8f+.21f*bite-(s.happy?.13f:0);
            head.y += .13f*breath+.5f*bite-bounce;
            head.z -= .55f*bite;
            trunk.yRot = -.29f*twist;
            trunk.y -= bounce+.11f*breath;
            trunk.zRot = stride*.046f;
            gut.y += .24f*breath+.3f*Math.abs(stride)-bounce*.78f+.3f*bite;
            gut.zRot = -.05f*stride;
            gut.yRot = -.085f*twist;
            gut.xScale = 1+s.meals*.015f;
            gut.zScale = 1+.023f*breath+s.meals*.046f+.042f*bite;
            gut.yScale = 1+.012f*breath+s.meals*.016f;
            for (int i : new int[]{-1,1}) {
                var arm = root.getChild("arm"+i);
                var leg = root.getChild("leg"+i);
                arm.y -= bounce;
                leg.y -= bounce;
                leg.xRot = i*stride*.98f;
                leg.zRot = -i*.062f;
                arm.xRot = -i*.81f*stride-.08f;
                arm.zRot = -i*(.16f+.036f*breath+.04f*s.meals);
                if (punch) {
                    float reach = Math.max(0,-i*twist);
                    arm.xRot = -.57f-1.08f*reach;
                    arm.zRot = -i*.085f;
                    arm.yRot = i*(.04f+.39f*reach);
                    arm.z -= reach*3.5f;
                    arm.y += .48f*reach;
                    leg.xRot = i*.29f;
                } else if (swing) {
                    arm.xRot = i<0 ? -2.56f : .86f;
                    arm.zRot = i<0 ? .12f : -.54f;
                    leg.xRot = i<0 ? .95f : -.77f;
                    trunk.xRot = .22f;
                    gut.xRot = .13f;
                } else if (s.action==MJ.SHOT) {
                    arm.xRot = i<0 ? -1.55f-.11f*sin(s.time*.46) : .47f;
                    arm.yRot = i<0 ? -.28f : .13f;
                    trunk.yRot = -.28f;
                } else if (chew) {
                    arm.xRot = -1.24f-.60f*bite;
                    arm.yRot = i*(.28f+.26f*bite);
                    arm.zRot = 0;
                    arm.y += .45f*bite;
                } else if (s.happy) {
                    arm.zRot = -i*(1.99f+.39f*sin(s.ageInTicks*.55));
                    leg.xRot += i*.34f*sin(s.ageInTicks*.28);
                }
            }
            line.visible = swing;
            if (swing) {
                // Transform world-space hook to the moving model's local axes.
                var arm = root.getChild("arm-1");
                line.x = arm.x+1.1f;
                line.y = arm.y-10.35f;
                line.z = -6.9f;
                float yaw = (float)Math.toRadians(s.bodyRot);
                float x = 16*(float)(cos(yaw)*s.hook.x+sin(yaw)*s.hook.z)-line.x;
                float y = 24-16*(float)s.hook.y-line.y;
                float z = 16*(float)(sin(yaw)*s.hook.x-cos(yaw)*s.hook.z)-line.z;
                line.yScale = (float)Math.sqrt(x*x+y*y+z*z);
                line.zRot = (float)Math.atan2(-x,y);
                line.xRot = (float)Math.atan2(z,Math.hypot(x,y));
            }
        }
    }
}
