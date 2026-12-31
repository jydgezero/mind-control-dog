package com.mindcontroldog.arc;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.*;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import static com.mindcontroldog.MindControlDogMod.id;

public final class ArcClient implements ClientModInitializer {
    private static final Identifier METAL=id("textures/entity/arc.png"), DARK=id("textures/entity/arc_dark.png");
    private static final Identifier GLOW=id("textures/entity/arc_glow.png");
    public static final Identifier HIDDEN=id("textures/entity/arc_hidden.png");
    public static final Identifier UNDER=id("textures/entity/arc_liner.png");
    private static final RenderStateDataKey<Integer> FLAGS=RenderStateDataKey.create();
    private boolean pressed;
    @Override public void onInitializeClient(){
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER,ArcPack.BOSS,c->new Machine<Commander>(c,.51f));
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER,ArcPack.DISPLAY,c->new Machine<DisplaySuit>(c,.34f));
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type,renderer,helper,context)->{
            if(renderer instanceof AvatarRenderer<?> avatar)helper.register(new Shell(avatar));
        });
        KeyMapping key=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.arc.cannon",82,KeyMapping.Category.GAMEPLAY));
        net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(id("arc_panel"),g->panel(g,key));
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            var player=mc.player;
            boolean valid=player!=null && !player.isSpectator() && Suit.view(player)!=0;
            boolean screen=mc.gui.screen()!=null;
            boolean tapped=false;
            while(key.consumeClick())tapped=true;
            if(valid && !screen && (key.isDown()||tapped) && !pressed){
                player.connection.sendCommand("jarvis start");
                pressed=true;
            }
            if(pressed && (!key.isDown()||screen||!valid)){
                if(valid)player.connection.sendCommand(screen?"jarvis cancel":"jarvis release");
                pressed=false;
            }
        });
    }
    private static void panel(net.minecraft.client.gui.GuiGraphicsExtractor g,KeyMapping key) {
        var mc=net.minecraft.client.Minecraft.getInstance();
        var p=mc.player;
        if(p==null||p.isSpectator()||mc.font==null)return;
        int bits=Suit.view(p), mode=bits&3;
        if(mode==0)return;
        int data=Suit.panel(p),seconds=data&63, cooldown=data>>6&15, charge=(data>>10)-1;
        boolean offline=mode==Suit.OFFLINE, hot=(bits&Suit.HOT)!=0;
        int color=offline?0xffff5558:hot?0xffffb046:0xff72edff;
        String title=offline?"arc.fallback":mode==Suit.PRIME?"arc.infinite":"arc.remaining";
        String text=net.minecraft.network.chat.Component.translatable(title,seconds).getString();
        String control=offline?"arc.lock":hot?"arc.hot":cooldown>0?"arc.wait":charge>=0?"arc.charge":"arc.fire";
        Object value=cooldown>0?cooldown:charge>=0?charge*100/60:key.getTranslatedKeyMessage().getString();
        String label=net.minecraft.network.chat.Component.translatable(control,value).getString();
        int width=Math.max(96,Math.max(mc.font.width(text),mc.font.width(label))+15);
        g.fill(6,6,width+6,36,0xbc071523);
        g.fill(6,6,8,36,color);
        g.text(mc.font,text,13,11,color);
        g.text(mc.font,label,13,23,0xffe0edf5);
        float fraction=offline?0:charge>=0?charge/60f:cooldown>0?1-cooldown/(hot?10f:2f):1;
        g.fill(9,34,9+(int)((width-3)*fraction),36,color);
    }
    public static void extract(AvatarRenderState s,int flags){
        ((FabricRenderState)s).setData(FLAGS,flags);
        if(flags==0)return;
        s.showCape=s.showHat=s.showJacket=s.showLeftPants=s.showRightPants=s.showLeftSleeve=s.showRightSleeve=false;
        s.headEquipment=s.chestEquipment=s.legsEquipment=s.feetEquipment=ItemStack.EMPTY;
        s.headItem.clear();s.heldOnHead.clear();s.wornHeadType=null;
    }
    public static int flags(HumanoidRenderState s){
        return s instanceof MetalState metal ? metal.flags : ((FabricRenderState)s).getDataOrDefault(FLAGS,0);
    }
    private static Identifier texture(int flags){return (flags&3)==Suit.OFFLINE?DARK:METAL;}
    static final class Shell extends RenderLayer<AvatarRenderState,PlayerModel> {
        private final Armor model=new Armor();
        Shell(AvatarRenderer<?> renderer){super(renderer);}
        @Override public void submit(PoseStack pose,SubmitNodeCollector nodes,int light,AvatarRenderState s,float yaw,float pitch){
            int bits=flags(s);
            if(bits==0 || s.isInvisible || s.isSpectator)return;
            int overlay=LivingEntityRenderer.getOverlayCoords(s,0);
            nodes.submitModel(model,s,pose,texture(bits),light,overlay,s.outlineColor);
            if((bits&3)!=Suit.OFFLINE){
                nodes.order(1).submitModel(model,s,pose,RenderTypes.entityTranslucentEmissive(GLOW),
                    LightCoordsUtil.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,-1,null,s.outlineColor);
            }
        }
    }
    static final class GlowLayer extends RenderLayer<MetalState,Armor> {
        GlowLayer(RenderLayerParent<MetalState,Armor> parent){super(parent);}
        @Override public void submit(PoseStack pose,SubmitNodeCollector nodes,int light,MetalState s,float yaw,float pitch){
            if(s.isInvisible || (s.flags&3)==Suit.OFFLINE)return;
            nodes.order(1).submitModel(getParentModel(),s,pose,RenderTypes.entityTranslucentEmissive(GLOW),
                LightCoordsUtil.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,-1,null,s.outlineColor);
        }
    }
    static final class MetalState extends HumanoidRenderState {
        int flags;
        boolean exhibit;
    }
    static final class Machine<T extends Mob> extends MobRenderer<T,MetalState,Armor> {
        Machine(EntityRendererProvider.Context c,float radius){
            super(c,new Armor(),radius);
            addLayer(new GlowLayer(this));
        }
        @Override public MetalState createRenderState(){return new MetalState();}
        @Override public Identifier getTextureLocation(MetalState s){return texture(s.flags);}
        @Override protected void scale(MetalState s,PoseStack pose){if(!s.exhibit)pose.scale(1.055f,1.055f,1.055f);}
        @Override public void extractRenderState(T e,MetalState s,float partial){
            super.extractRenderState(e,s,partial);
            s.flags=e instanceof Commander boss?boss.flags():Suit.PRIME;
            s.exhibit=e instanceof DisplaySuit;
            s.isCrouching=e.isCrouching();
            s.isPassenger=e.isPassenger();
            s.mainArm=HumanoidArm.RIGHT;
            s.leftArmPose=s.rightArmPose=HumanoidModel.ArmPose.EMPTY;
            s.swingAnimation=e.getSwingAnimation(partial);
            s.speedValue=1;
        }
    }
    public static ModelPart mesh(){return ArcGeometry.bake();}
    static final class Armor extends HumanoidModel<HumanoidRenderState> {
        Armor(){super(ArcGeometry.bake());}
        @Override public void setupAnim(HumanoidRenderState s){
            super.setupAnim(s);
            int f=flags(s);
            float wave=(float)Math.sin(s.ageInTicks*.14);
            boolean display=s instanceof MetalState metal && metal.exhibit;
            boolean flying=(f&Suit.FLIGHT)!=0, charge=(f&Suit.CHARGING)!=0, shoot=(f&Suit.FIRING)!=0;
            if(display){
                head.xRot=.13f;
                rightArm.zRot=.16f;leftArm.zRot=-.16f;
                rightArm.xRot=leftArm.xRot=-.07f;
            }else if((f&3)==Suit.OFFLINE){
                if(s instanceof MetalState)head.xRot+=.3f;
                body.xRot+=.035f;
            }else if(flying){
                body.xRot=.18f+.04f*wave;
                rightLeg.xRot=.31f;leftLeg.xRot=.1f+.08f*wave;
                rightArm.xRot=leftArm.xRot=.26f;
                rightArm.zRot=.29f+.06f*wave;leftArm.zRot=-rightArm.zRot;
                rightLeg.zRot=.075f;leftLeg.zRot=-.075f;
                head.xRot-=.15f;
            }else if(!charge && !shoot){
                // Keep the gauntlets clear of the hip panels in the relaxed stance.
                if(s.rightArmPose==HumanoidModel.ArmPose.EMPTY)rightArm.zRot+=.095f;
                if(s.leftArmPose==HumanoidModel.ArmPose.EMPTY)leftArm.zRot-=.095f;
            }
            if(charge||shoot){
                float tilt=(float)Math.toRadians(s.xRot);
                rightArm.xRot=-1.56f+tilt-(shoot?.12f:0);
                rightArm.yRot=-.18f;rightArm.zRot=.04f;
                body.yRot=-.1f;
                if(charge){
                    leftArm.xRot=-1.42f+tilt;
                    leftArm.yRot=.32f;leftArm.zRot=-.07f;
                    rightArm.yRot=-.32f;
                }
                if((f&Commander.ULTIMATE)!=0){
                    rightArm.xRot=leftArm.xRot=-.38f;
                    rightArm.zRot=1.06f;leftArm.zRot=-1.06f;
                    head.xRot-=.21f;
                    body.xRot=-.17f;
                }
            }
            for(int i:new int[]{-1,1}){
                var fin=root.getChild("fin"+i);
                fin.zRot=body.zRot+i*(flying?.55f+.06f*wave:0);
                fin.xRot=body.xRot-(charge?.26f:0);
                fin.y+=body.y;fin.z=body.z;
                fin.yRot=body.yRot;
                var flame=root.getChild("jet"+i);
                var leg=i<0?rightLeg:leftLeg;
                flame.visible=flying;
                flame.xRot=leg.xRot;flame.yRot=leg.yRot;flame.zRot=leg.zRot;
                flame.y=leg.y;flame.x=leg.x;flame.z=leg.z;
                flame.yScale=1+.037f*(float)Math.sin(s.ageInTicks*1.7+i);
            }
        }
    }
}
