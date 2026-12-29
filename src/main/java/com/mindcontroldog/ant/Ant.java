package com.mindcontroldog.ant;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class Ant extends PathfinderMob {
    private int decision;
    public Ant(EntityType<? extends Ant> type,Level w){super(type,w);}
    public static AttributeSupplier.Builder attributes(){
        return createMobAttributes().add(Attributes.MAX_HEALTH,80).add(Attributes.ATTACK_DAMAGE,10)
            // MoveControl scales both forward input and ground acceleration.
            .add(Attributes.FOLLOW_RANGE,32).add(Attributes.MOVEMENT_SPEED,Math.sqrt(.13*.98*.8));
    }
    static boolean undead(LivingEntity e){return e.is(EntityTypeTags.UNDEAD);}
    @Override protected void registerGoals(){
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(1,new MeleeAttackGoal(this,1,true));
        goalSelector.addGoal(4,new WaterAvoidingRandomStrollGoal(this,1));
        goalSelector.addGoal(5,new LookAtPlayerGoal(this,Player.class,10));
        goalSelector.addGoal(6,new RandomLookAroundGoal(this));
        targetSelector.addGoal(1,new HurtByTargetGoal(this));
        targetSelector.addGoal(2,new NearestAttackableTargetGoal<>(this,LivingEntity.class,true,(e,w)->undead(e)));
    }
    @Override public boolean canAttack(LivingEntity e){return getHealth()>10&&super.canAttack(e);}
    @Override public boolean hurtServer(ServerLevel w,DamageSource s,float f){
        boolean hurt=super.hurtServer(w,s,f);
        if(hurt&&isAlive()){
            if(getHealth()<=10){Sizes.set(this,0,true);setTarget(null);getNavigation().stop();}
            decision=0;
        }
        return hurt;
    }
    @Override protected void customServerAiStep(ServerLevel w){
        super.customServerAiStep(w);
        Sizes.maintain(this);
        if(getHealth()<=10){
            if(Sizes.current(this)!=0)Sizes.set(this,0,true);
            setTarget(null);
            if(tickCount>=decision||getNavigation().isDone()){
                decision=tickCount+20;
                var foe=getLastHurtByMob();
                var pos=foe==null?DefaultRandomPos.getPos(this,12,4):DefaultRandomPos.getPosAway(this,15,5,foe.position());
                if(pos!=null)getNavigation().moveTo(pos.x,pos.y,pos.z,1);
            }
            return;
        }
        if(tickCount<decision)return;
        decision=tickCount+55+random.nextInt(46);
        LivingEntity t=getTarget();
        int n;
        if(t==null)n=random.nextInt(5)==0?1:2;
        else if(distanceToSqr(t)>100)n=random.nextBoolean()?1:2;
        else if(getHealth()<30&&random.nextBoolean())n=0;
        else n=random.nextBoolean()?4:3;
        while(n>0&&!Sizes.set(this,n,false))n--;
        if(n==0)Sizes.set(this,0,true);
    }
    @Override protected void dropCustomDeathLoot(ServerLevel w,DamageSource src,boolean byPlayer){
        super.dropCustomDeathLoot(w,src,byPlayer);
        spawnAtLocation(w,new ItemStack(AntPack.HELMET));
    }
}
