package com.mindcontroldog.ant;
import java.util.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.server.level.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.particles.ParticleTypes;
import static com.mindcontroldog.MindControlDogMod.id;

public final class Sizes {
    static final double[] HEIGHT={.25,.75,1.8,EntityTypes.GIANT.getHeight(),EntityTypes.GIANT.getHeight()*1.5};
    static final String PREFIX="mcd_ant_size_";
    static int current(LivingEntity e){
        for(int i:new int[]{0,1,3,4})if(e.entityTags().contains(PREFIX+i))return i;
        return 2;
    }
    static boolean wearing(Player p){return p.getItemBySlot(EquipmentSlot.HEAD).is(AntPack.HELMET);}
    static boolean tiny(Player p){return wearing(p)&&current(p)==0&&p.getScale()<.15;}
    static void modifier(AttributeInstance a,double value,AttributeModifier.Operation op){
        if(a==null)return;
        var key=id("ant_size");
        if(value==0)a.removeModifier(key);
        else a.addOrUpdateTransientModifier(new AttributeModifier(key,value,op));
    }
    static boolean set(LivingEntity e,int n,boolean force){
        double scale=HEIGHT[n]/1.8;
        if(!force&&scale>e.getScale()+1e-4){
            var bb=new AABB(-.3*scale,0,-.3*scale,.3*scale,HEIGHT[n],.3*scale).move(e.position()).deflate(.0001);
            if(bb.maxY>e.level().getMaxY()+1||!e.level().noCollision(e,bb))return false;
        }
        int prev=current(e);
        if(prev==n&&(n==2||e.getAttribute(Attributes.SCALE).getModifier(id("ant_size"))!=null))return true;
        if(prev!=2)e.removeTag(PREFIX+prev);
        if(n!=2)e.addTag(PREFIX+n);
        modifier(e.getAttribute(Attributes.SCALE),scale-1,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        double rate=n==2?1:(n==0||n==4?.86:.92);
        modifier(e.getAttribute(Attributes.MOVEMENT_SPEED),(e instanceof Mob?Math.sqrt(rate):rate)-1,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        if(e instanceof Player){
            double reach=Math.max(0,(scale-1)*1.65);
            for(var a:List.of(Attributes.ENTITY_INTERACTION_RANGE,Attributes.BLOCK_INTERACTION_RANGE))
                modifier(e.getAttribute(a),reach,AttributeModifier.Operation.ADD_VALUE);
        }
        e.refreshDimensions();
        e.fallDistance=0;
        if(prev!=n && e.level() instanceof ServerLevel w)
            w.sendParticles(ParticleTypes.ELECTRIC_SPARK,e.getX(),e.getY()+e.getBbHeight()*.48,e.getZ(),22,e.getBbWidth()*.45,e.getBbHeight()*.38,e.getBbWidth()*.45,.025);
        return true;
    }
    public static int change(ServerPlayer p,String key){
        if(!wearing(p)||!p.isAlive()||p.isSpectator()){p.sendSystemMessage(Component.translatable("ant.wear"),true);return 0;}
        int n=switch(key){case "up"->Math.min(4,current(p)+1); case "down"->Math.max(0,current(p)-1);
            case "tiny"->0;case "small"->1;case "large"->3;case "giant"->4;default->2;};
        if(!set(p,n,false)){p.sendSystemMessage(Component.translatable("ant.space"),true);return 0;}
        p.sendSystemMessage(Component.translatable("ant.size."+n),true);
        return 1;
    }
    static void maintain(LivingEntity e){
        int n=current(e);
        if(n==2)return;
        if(e instanceof Player p&&!wearing(p))set(e,2,true);
        else if(e.getAttribute(Attributes.SCALE).getModifier(id("ant_size"))==null&&!set(e,n,false))set(e,2,true);
    }
}
