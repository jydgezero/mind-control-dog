package com.mindcontroldog.ant;
import java.io.*;
import java.nio.charset.StandardCharsets;
import com.google.gson.Gson;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import static com.mindcontroldog.MindControlDogMod.id;

public final class AntClient implements ClientModInitializer {
    private static KeyMapping key(String name,int code){
        return KeyMappingHelper.registerKeyMapping(new KeyMapping("key.ant."+name,code,KeyMapping.Category.GAMEPLAY));
    }
    public void onInitializeClient(){
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER,AntPack.ANT,Renderer::new);
        String[] names={"up","down","reset"};
        KeyMapping[] keys={key("up",71),key("down",72),key("reset",74)};
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            for(int i=0;i<keys.length;i++)while(keys[i].consumeClick()){
                if(mc.player!=null&&Sizes.wearing(mc.player))mc.player.connection.sendCommand("ant_size "+names[i]);
            }
        });
    }
    static class State extends LivingEntityRenderState {float punch; boolean flee;}
    static final class Renderer extends MobRenderer<Ant,State,Model> {
        Renderer(EntityRendererProvider.Context c){super(c,new Model(),.41f);}
        public State createRenderState(){return new State();}
        public Identifier getTextureLocation(State s){return id("textures/entity/ant_suit.png");}
        @Override public void extractRenderState(Ant e,State s,float t){
            super.extractRenderState(e,s,t);
            s.punch=e.getSwingAnimation(t);s.flee=e.getHealth()<=10;
        }
    }
    record Part(String name,float x,float y,float[][] boxes){}
    public static ModelPart mesh(){
        var m=new MeshDefinition();
        try(var in=new InputStreamReader(AntClient.class.getResourceAsStream("/assets/mindcontroldog/ant_suit.json"),StandardCharsets.UTF_8)){
            for(Part part:new Gson().fromJson(in,Part[].class)){
                var cube=CubeListBuilder.create();
                for(float[] box:part.boxes()){
                    int tile=(int)box[0];
                    cube.texOffs(tile%4*48,tile/4*48).addBox(box[1]-box[4]/2-part.x,part.y-box[2]-box[5],
                        -box[3]-box[6]/2,box[4],box[5],box[6]);
                }
                m.getRoot().addOrReplaceChild(part.name,cube,PartPose.offset(part.x,24-part.y,0));
            }
        }catch(IOException e){throw new UncheckedIOException(e);}
        return LayerDefinition.create(m,192,192).bakeRoot();
    }
    static class Model extends EntityModel<State>{
        Model(){super(mesh());}
        @Override public void setupAnim(State s){
            super.setupAnim(s);
            var head=root.getChild("head");
            head.yRot=(float)Math.toRadians(s.yRot);
            head.xRot=(float)Math.toRadians(s.xRot)+(s.flee?.21f:0);
            float gait=(float)Math.cos(s.walkAnimationPos*.6662f)*Math.min(1,s.walkAnimationSpeed)*1.38f;
            float punch=(float)Math.sin(s.punch*Math.PI);
            for(int i:new int[]{-1,1}){
                var arm=root.getChild("arm"+i);
                arm.xRot=-i*gait-(i<0?1.95f:.35f)*punch-(s.flee?.35f:0);
                arm.zRot=i*(-.08f-.04f*(float)Math.sin(s.ageInTicks*.09));
                root.getChild("leg"+i).xRot=i*gait;
            }
            var body=root.getChild("body");
            body.yRot=-punch*.28f;
            body.xRot=s.flee?.16f:0;
        }
    }
}
