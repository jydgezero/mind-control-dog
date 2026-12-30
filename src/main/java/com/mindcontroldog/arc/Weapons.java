package com.mindcontroldog.arc;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import static com.mindcontroldog.MindControlDogMod.id;

public final class Weapons {
    private static final ResourceKey<DamageType> CANNON = ResourceKey.create(Registries.DAMAGE_TYPE,id("arc_pulse"));
    private static final Map<ServerLevel,List<Missile>> FLIGHTS=new WeakHashMap<>();
    private static final DustParticleOptions CYAN=new DustParticleOptions(0x36daff,1.28f);
    private static final DustParticleOptions WHITE=new DustParticleOptions(0xf9feff,1.45f);
    private static final DustParticleOptions GOLD=new DustParticleOptions(0xffb344,1.42f);
    private static final DustParticleOptions RED=new DustParticleOptions(0xbe101b,1.32f);
    private static final DustParticleOptions CORE=new DustParticleOptions(0xffffff,3.8f);
    private static void fx(ServerLevel w,ParticleOptions type,Vec3 v,int count,double spread,double speed) {
        w.sendParticles(type,v.x,v.y,v.z,count,spread,spread,spread,speed);
    }
    private static Vec3 right(LivingEntity e){
        double a=Math.toRadians(e.getYRot());
        return new Vec3(-Math.cos(a),0,-Math.sin(a));
    }
    private static Vec3 hand(LivingEntity e){
        return e.getEyePosition().add(0,-.28,0).add(e.getLookAngle().scale(.84)).add(right(e).scale(.35));
    }
    static void jets(LivingEntity e){
        ServerLevel w=(ServerLevel)e.level();
        var side=right(e);
        for(int i:new int[]{-1,1}){
            Vec3 foot=e.position().add(side.scale(.19*i)).subtract(e.getLookAngle().scale(.25));
            fx(w,ParticleTypes.SOUL_FIRE_FLAME,foot,2,.04,.014);
            fx(w,CYAN,foot.add(0,-.13,0),2,.06,.012);
            fx(w,ParticleTypes.END_ROD,foot.subtract(e.getDeltaMovement().scale(.5)).add(0,-.21,0),1,.04,.022);
            fx(w,WHITE,e.position().add(side.scale(.49*i)).add(0,.82,0),1,.025,0);
        }
        if(e.tickCount%20==0)e.playSound(SoundEvents.FIREWORK_ROCKET_LAUNCH,.19f,.66f);
    }
    static void assemble(ServerPlayer p,boolean on){
        p.playSound(on?SoundEvents.BEACON_ACTIVATE:SoundEvents.BEACON_DEACTIVATE,.95f,1.5f);
        for(int i=0;i<45;i++){
            double a=i*.35;
            fx(p.level(),i%3==0?CYAN:GOLD,p.position().add(Math.cos(a)*.6,i*.044,Math.sin(a)*.6),1,.025,.01);
        }
    }
    static void offline(LivingEntity e){
        e.playSound(SoundEvents.BEACON_DEACTIVATE,1,.56f);
        fx((ServerLevel)e.level(),ParticleTypes.SMOKE,e.getEyePosition(),20,.27,.024);
    }
    static void redBurst(LivingEntity e){
        e.playSound(SoundEvents.PLAYER_HURT,1,.82f);
        var w=(ServerLevel)e.level();
        var pos=e.getBoundingBox().getCenter();
        fx(w,RED,pos,45,.27,.18);
        fx(w,new BlockParticleOption(ParticleTypes.BLOCK,Blocks.REDSTONE_BLOCK.defaultBlockState()),pos,46,.24,.25);
    }
    static void charge(LivingEntity e,float progress,boolean special){
        ServerLevel w=(ServerLevel)e.level();
        Vec3 c=special?e.getEyePosition().add(0,-.46,0).add(e.getLookAngle().scale(.64)):hand(e);
        if(progress<=.026f)e.playSound(SoundEvents.RESPAWN_ANCHOR_CHARGE,1,.65f);
        double r=(special?1.32:.72)*(1-progress)+.09;
        for(int i=0;i<6;i++){
            double a=progress*23+i*Math.PI/3;
            Vec3 offset=right(e).scale(Math.cos(a)*r).add(0,Math.sin(a)*r,0);
            fx(w,i%2==0?WHITE:CYAN,c.add(offset),1,.015,.002);
        }
        fx(w,ParticleTypes.ELECTRIC_SPARK,c,3,.12,.02);
    }
    private static void damage(ServerLevel w,LivingEntity src,LivingEntity target,int power){
        var type=w.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(CANNON);
        target.hurtServer(w,new DamageSource(type,src),power);
    }
    private static boolean valid(LivingEntity owner,LivingEntity e){
        return e!=owner && e.isAlive() && !owner.isAlliedTo(e) && !e.isSpectator() && !(e instanceof DisplaySuit)
            && !(e instanceof Player player && player.isCreative()) && !(e instanceof TamableAnimal t && t.getOwner()==owner);
    }
    private static Vec3 clip(ServerLevel w,LivingEntity source,Vec3 a,Vec3 b){
        return w.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,source)).getLocation();
    }
    public static void beam(LivingEntity source,Vec3 direction,int power){
        ServerLevel w=(ServerLevel)source.level();
        boolean special=power==35,heavy=power==40;
        Vec3 eye=source.getEyePosition(),dir=direction.normalize();
        Vec3 end=clip(w,source,eye,eye.add(dir.scale(special?56:64)));
        double radius=special?1.15:heavy?.52:.12;
        LivingEntity hit=null;
        for(var e:w.getEntitiesOfClass(LivingEntity.class,new AABB(eye,end).inflate(radius+1),e->valid(source,e))){
            var box=e.getBoundingBox().inflate(radius);
            Vec3 point=box.contains(eye)?eye:box.clip(eye,end).orElse(null);
            if(point==null || !source.hasLineOfSight(e))continue;
            if(special){damage(w,source,e,power);continue;}
            if(eye.distanceToSqr(point)<=eye.distanceToSqr(end)){end=point;hit=e;}
        }
        if(hit!=null)damage(w,source,hit,power);
        Vec3 start=special?eye.add(0,-.4,0).add(dir.scale(.4)):hand(source);
        int steps=Math.max(1,(int)Math.ceil(start.distanceTo(end)*3.1));
        Vec3 axis=right(source),up=dir.cross(axis).normalize();
        for(int i=0;i<=steps;i++){
            Vec3 at=start.lerp(end,(double)i/steps);
            fx(w,special||heavy?CORE:CYAN,at,special?7:heavy?3:1,special?.34:heavy?.13:.012,0);
            if(i%2==0)fx(w,special?CORE:WHITE,at,2,.046,0);
            if((special||heavy)&&i%2==0) {
                double a=i*.38;
                Vec3 spiral=axis.scale(Math.cos(a)).add(up.scale(Math.sin(a))).scale(special?.92:.43);
                fx(w,special?WHITE:GOLD,at.add(spiral),2,.07,0);
                fx(w,CYAN,at.subtract(spiral),2,.06,0);
            }
        }
        source.playSound(special?SoundEvents.TRIDENT_THUNDER.value():SoundEvents.FIREWORK_ROCKET_BLAST,1.35f,heavy?.54f:1.33f);
        fx(w,ParticleTypes.ELECTRIC_SPARK,end,16,.18,.12);
        if(heavy){
            for(var e:w.getEntitiesOfClass(LivingEntity.class,new AABB(end,end).inflate(3.6),e->valid(source,e))){
                if(e!=hit && e.getBoundingBox().getCenter().distanceTo(end)<3.6 && source.hasLineOfSight(e))
                    damage(w,source,e,power);
            }
            explode(w,end,true);
        }
        if(special) snowPath(w,start,end);
    }
    private static void explode(ServerLevel w,Vec3 point,boolean large){
        fx(w,large?ParticleTypes.EXPLOSION_EMITTER:ParticleTypes.EXPLOSION,point,1,0,0);
        fx(w,ParticleTypes.FLAME,point,large?33:11,.3,.12);
        w.playSound(null,BlockPos.containing(point),SoundEvents.GENERIC_EXPLODE.value(),SoundSource.HOSTILE,large?1.5f:.6f,large?.79f:1.57f);
    }
    private static void snowPath(ServerLevel w,Vec3 start,Vec3 end){
        int n=Math.max(1,(int)Math.ceil(start.distanceTo(end)));
        Set<Long> visited=new HashSet<>();
        for(int i=0;i<=n;i++){
            BlockPos c=BlockPos.containing(start.lerp(end,(double)i/n));
            for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
                if(x*x+z*z>6)continue;
                BlockPos pos=c.offset(x,0,z);
                if(!w.hasChunkAt(pos)|| !w.getWorldBorder().isWithinBounds(pos))continue;
                if(!visited.add(new BlockPos(pos.getX(),0,pos.getZ()).asLong()))continue;
                for(int j=0;j<16 && w.isInWorldBounds(pos);j++,pos=pos.below()){
                    if(w.getBlockState(pos).isSolid()){
                        if(w.getBlockState(pos.above()).isAir())w.setBlockAndUpdate(pos.above(),Blocks.POWDER_SNOW.defaultBlockState());
                        break;
                    }
                }
            }
        }
    }
    static void auto(ServerPlayer p){
        var candidates=p.level().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(28),e->
            valid(p,e) && (e instanceof Enemy || e instanceof Commander || e.getTarget()==p ||
                e.getType().getCategory()==MobCategory.MONSTER) && p.distanceToSqr(e)<=28*28 && p.hasLineOfSight(e));
        candidates.stream().min(Comparator.comparingDouble(p::distanceToSqr)).ifPresent(t->launch(p,t));
    }
    static void launch(LivingEntity e,LivingEntity target){
        var w=(ServerLevel)e.level();
        var origin=e.getEyePosition().add(right(e).scale(-.36)).add(0,.14,0);
        FLIGHTS.computeIfAbsent(w,k->new ArrayList<>()).add(new Missile(e.getUUID(),target.getUUID(),origin,e.getLookAngle().add(0,.55,0)));
        e.playSound(SoundEvents.FIREWORK_ROCKET_LAUNCH,.85f,1.53f);
    }
    public static void tick(ServerLevel w) {
        var list=FLIGHTS.get(w);
        if(list!=null)list.removeIf(m->m.advance(w));
    }
    private static final class Missile {
        final UUID owner,target;
        Vec3 pos,velocity;
        int age;
        Missile(UUID owner,UUID target,Vec3 pos,Vec3 velocity){this.owner=owner;this.target=target;this.pos=pos;this.velocity=velocity;}
        boolean advance(ServerLevel w){
            if(++age>65 || !(w.getEntity(owner) instanceof LivingEntity src) || !src.isAlive()
                || !(w.getEntity(target) instanceof LivingEntity to) || !valid(src,to))return true;
            if(src instanceof Player p && ((Suit.view(p)&3)==0 || (Suit.view(p)&3)==Suit.OFFLINE))return true;
            if(src instanceof Commander boss && boss.offline())return true;
            Vec3 center=to.getBoundingBox().getCenter();
            Vec3 delta=center.subtract(pos);
            velocity=velocity.normalize().scale(age<4?.42:.16).add(delta.normalize()).normalize().scale(Math.min(delta.length(),1.23));
            Vec3 next=pos.add(velocity);
            if(!w.hasChunkAt(BlockPos.containing(next)))return true;
            Vec3 stop=clip(w,src,pos,next);
            fx(w,ParticleTypes.SMOKE,pos,3,.044,.01);
            fx(w,ParticleTypes.FLAME,pos.lerp(stop,.35),2,.023,.025);
            fx(w,GOLD,stop,4,.063,0);
            var box=to.getBoundingBox().inflate(.17);
            if(box.contains(pos)||box.contains(stop)||box.clip(pos,stop).isPresent()){
                damage(w,src,to,8);explode(w,stop,false);return true;
            }
            if(stop.distanceToSqr(next)>.0001){explode(w,stop,false);return true;}
            pos=stop;
            return false;
        }
    }
}
