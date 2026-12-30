package com.mindcontroldog.arc;

import com.mojang.serialization.Codec;
import java.util.*;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import static com.mindcontroldog.MindControlDogMod.id;

public final class Suit {
    public static final int BASIC=1, PRIME=2, OFFLINE=3, FLIGHT=4, CHARGING=8, FIRING=16, HOT=32;
    private static final AttachmentType<Integer> VIEW = AttachmentRegistry.create(id("suit_view"),
        b -> b.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));
    private static final AttachmentType<Integer> PANEL=AttachmentRegistry.create(id("suit_panel"),
        b->b.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));
    static int panel(Player p){return data(p).getAttachedOrElse(PANEL,0);}
    // Only changes of stance travel to other clients. Quota and cooldowns stay authoritative on the server.
    private record Session(int type,int ticks,int nextMissile,int charge,int flash,boolean punished,
                           boolean ownedFlight,float previousSpeed) {
        List<Long> encode(){
            return List.of((long)type,(long)ticks,(long)nextMissile,(long)charge,(long)flash,
                punished?1L:0L,ownedFlight?1L:0L,(long)Float.floatToIntBits(previousSpeed));
        }
        static Session decode(List<Long> a){
            // A held key cannot survive a reconnect.
            return new Session(a.get(0).intValue(),a.get(1).intValue(),a.get(2).intValue(),-1,0,
                a.get(5)!=0,a.get(6)!=0,Float.intBitsToFloat(a.get(7).intValue()));
        }
        Session aim(int t,int f){return new Session(type,ticks,nextMissile,t,f,punished,ownedFlight,previousSpeed);}
    }
    private static final AttachmentType<Session> STATE=AttachmentRegistry.createPersistent(id("suit"),
        Codec.LONG.listOf().xmap(Session::decode,Session::encode));
    // The heat lock survives removal, so changing controllers cannot skip a cooldown.
    private static final AttachmentType<Long> READY=AttachmentRegistry.createPersistent(id("cannon_ready"), Codec.LONG);
    private static final AttachmentType<Long> HEAT=AttachmentRegistry.createPersistent(id("cannon_heat"), Codec.LONG);
    private static AttachmentTarget data(Player p){return (AttachmentTarget)p;}
    public static void init() {}
    public static int view(Player p){return data(p).getAttachedOrElse(VIEW,0);}
    private static Session state(ServerPlayer p){return data(p).getAttached(STATE);}
    private static void store(ServerPlayer p,Session s){
        data(p).setAttached(STATE,s);
        int flags=s.type;
        if(s.type!=OFFLINE) {
            if(p.getAbilities().flying) flags|=FLIGHT;
            if(s.charge>=0) flags|=CHARGING;
            if(s.flash>0) flags|=FIRING;
            if(data(p).getAttachedOrElse(HEAT,0L)>p.level().getGameTime()) flags|=HOT;
        }
        if(flags!=view(p))data(p).setAttached(VIEW,flags);
        int seconds=s.type==BASIC?Math.max(0,(1219-s.ticks)/20):0;
        int cooldown=(int)Math.clamp((data(p).getAttachedOrElse(READY,0L)-p.level().getGameTime()+19)/20,0,10);
        int panel=seconds | (cooldown<<6) | ((s.charge+1)<<10);
        if(panel!=panel(p))data(p).setAttached(PANEL,panel);
    }
    private static void boost(LivingEntity e,Holder<Attribute> attribute,double target) {
        var a=e.getAttribute(attribute);
        if(a==null)return;
        var key=id("arc_shell");
        if(target==0){a.removeModifier(key);return;}
        // Account for armour already worn beneath the shell, even when the vanilla attribute is capped.
        double without=a.getBaseValue();
        for(var m:a.getModifiers()) if(!m.id().equals(key) && m.operation()==AttributeModifier.Operation.ADD_VALUE) without+=m.amount();
        double delta=Math.max(0,target-without);
        var old=a.getModifier(key);
        if(old==null||old.amount()!=delta)
            a.addOrUpdateTransientModifier(new AttributeModifier(key,delta,AttributeModifier.Operation.ADD_VALUE));
    }
    private static void buff(LivingEntity e, Holder<MobEffect> effect,int amplifier,boolean on) {
        var old=e.getEffect(effect);
        if(on) {
            if(old==null || old.getAmplifier()<amplifier || (old.getAmplifier()==amplifier && old.getDuration()<8 && !old.isInfiniteDuration()))
                e.addEffect(new MobEffectInstance(effect,32,amplifier,true,false,true));
        } else if(old!=null && old.getAmplifier()==amplifier && old.isAmbient() && !old.isVisible()
                    && !old.isInfiniteDuration() && old.getDuration()<=32) e.removeEffect(effect);
    }
    static void shell(LivingEntity e, boolean on) {
        boost(e,Attributes.ARMOR,on?30:0);
        boost(e,Attributes.ARMOR_TOUGHNESS,on?12:0);
        buff(e,MobEffects.RESISTANCE,0,on);
        buff(e,MobEffects.STRENGTH,0,on);
    }
    static void weak(LivingEntity e, boolean on){buff(e,MobEffects.WEAKNESS,2,on);}
    private static void enable(ServerPlayer p){
        shell(p,true);
        var a=p.getAbilities();
        if(!a.mayfly || a.getFlyingSpeed()!=.093f){
            a.mayfly=true;
            a.setFlyingSpeed(.093f);
            p.onUpdateAbilities();
        }
        if(a.flying){
            p.resetFallDistance();
            if(p.tickCount%2==0)Weapons.jets(p);
        }
    }
    private static void disable(ServerPlayer p,Session s) {
        shell(p,false);
        var a=p.getAbilities();
        if(s.ownedFlight && !p.isCreative() && !p.isSpectator()){
            a.flying=false;
            a.mayfly=false;
            p.resetFallDistance();
        }
        a.setFlyingSpeed(s.previousSpeed);
        p.onUpdateAbilities();
    }
    public static void toggle(ServerPlayer p,boolean prime){
        if(!p.isAlive() || p.isSpectator())return;
        if(state(p)!=null){shutdown(p);return;}
        var a=p.getAbilities();
        var s=new Session(prime?PRIME:BASIC,0,100,-1,0,false,!a.mayfly || p.isCreative(),a.getFlyingSpeed());
        store(p,s);
        Weapons.assemble(p,true);
        if(!prime && p.getRandom().nextInt(5)==0) fail(p,s);
        else {
            enable(p);
            p.sendSystemMessage(Component.translatable("arc.online"),true);
        }
    }
    public static void shutdown(ServerPlayer p) {
        var s=state(p);
        if(s==null)return;
        if(s.type!=OFFLINE)disable(p,s);
        if(s.punished)weak(p,false);
        data(p).removeAttached(STATE);
        data(p).removeAttached(VIEW);
        data(p).removeAttached(PANEL);
        if(p.isAlive()) Weapons.assemble(p,false);
    }
    private static void fail(ServerPlayer p,Session s) {
        disable(p,s);
        store(p,new Session(OFFLINE,s.ticks,0,-1,0,false,s.ownedFlight,s.previousSpeed));
        p.sendSystemMessage(Component.literal("检测到额度耗尽，自动切换为豆包模式"));
        Weapons.offline(p);
    }
    private static void penalty(ServerPlayer p,Session s) {
        p.sendSystemMessage(Component.literal("自动切除红肠"));
        Weapons.redBurst(p);
        p.setHealth(Math.min(2,p.getHealth()));
        weak(p,true);
        store(p,new Session(OFFLINE,s.ticks,0,-1,0,true,s.ownedFlight,s.previousSpeed));
    }
    public static int control(ServerPlayer p,String key){
        var s=state(p);
        if(s==null||!p.isAlive()||p.isSpectator())return 0;
        if(s.type==OFFLINE){
            if(key.equals("start"))penalty(p,s);
            return 0;
        }
        if(key.equals("cancel")){store(p,s.aim(-1,0));return 0;}
        long wait=data(p).getAttachedOrElse(READY,0L)-p.level().getGameTime();
        if(wait>0){
            if(key.equals("start"))p.sendSystemMessage(Component.translatable((view(p)&HOT)!=0?"arc.hot":"arc.wait",(wait+19)/20),true);
            return 0;
        }
        if(key.equals("start") && s.charge<0){
            store(p,s.aim(0,0));
            return 1;
        }
        if(key.equals("release") && s.charge>=0) {fire(p,s,s.charge>=60);return 1;}
        return 0;
    }
    private static void fire(ServerPlayer p,Session s,boolean heavy){
        long now=p.level().getGameTime();
        data(p).setAttached(READY,now+(heavy?200:40));
        if(heavy){
            data(p).setAttached(HEAT,now+200);
            p.sendSystemMessage(Component.translatable("arc.hot",10),true);
        }
        Weapons.beam(p,p.getLookAngle(),heavy?40:10);
        if(p.isAlive())store(p,s.aim(-1,heavy?10:6));
    }
    public static void tick(ServerPlayer p){
        var s=state(p);
        if(s==null)return;
        if(!p.isAlive()){shutdown(p);return;}
        if(s.type==OFFLINE){
            if(view(p)!=OFFLINE)store(p,s);
            if(s.punished)weak(p,true);
            return;
        }
        if(s.type==BASIC && s.ticks>=1200){fail(p,s);return;}
        if(p.isSpectator())return;
        enable(p);
        int next=s.nextMissile-1;
        if(next<=0) {
            Weapons.auto(p);
            next=100;
        }
        int charge=s.charge<0?-1:s.charge+1;
        var updated=new Session(s.type,s.ticks+1,next,charge,Math.max(0,s.flash-1),false,s.ownedFlight,s.previousSpeed);
        if(charge>=60){fire(p,updated,true);return;}
        if(charge>0){
            Weapons.charge(p,charge/60f,false);
            if(charge%4==0)p.sendSystemMessage(Component.translatable("arc.charge",charge*100/60),true);
        }
        store(p,updated);
    }
}
