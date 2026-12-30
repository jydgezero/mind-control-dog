package com.mindcontroldog.arc;

import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.Vec3;

public final class Commander extends PathfinderMob {
    private static final EntityDataAccessor<Integer> FLAGS=SynchedEntityData.defineId(Commander.class,EntityDataSerializers.INT);
    public static final int ULTIMATE=64;
    private final ServerBossEvent bar=new ServerBossEvent(UUID.randomUUID(),getDisplayName(),BossEvent.BossBarColor.RED,BossEvent.BossBarOverlay.NOTCHED_10);
    private int cannon=12, missile=100, nova=100, ultimate=180, cast, remaining, flash, punch;
    private boolean broken,penalty;
    public Commander(EntityType<? extends Commander> type,Level w){
        super(type,w);
        setPersistenceRequired();
        if(!w.isClientSide())Suit.shell(this,true);
    }
    public static AttributeSupplier.Builder attributes(){
        return createMobAttributes().add(Attributes.MAX_HEALTH,100).add(Attributes.ATTACK_DAMAGE,6)
            .add(Attributes.FOLLOW_RANGE,44).add(Attributes.MOVEMENT_SPEED,.3).add(Attributes.KNOCKBACK_RESISTANCE,.45);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){
        super.defineSynchedData(b);b.define(FLAGS,Suit.PRIME);
    }
    @Override protected void registerGoals(){
        goalSelector.addGoal(4,new LookAtPlayerGoal(this,Player.class,24));
        goalSelector.addGoal(5,new RandomLookAroundGoal(this));
        targetSelector.addGoal(1,new HurtByTargetGoal(this));
        targetSelector.addGoal(2,new NearestAttackableTargetGoal<>(this,Player.class,true));
    }
    @Override public void startSeenByPlayer(ServerPlayer p){super.startSeenByPlayer(p);bar.addPlayer(p);}
    @Override public void stopSeenByPlayer(ServerPlayer p){super.stopSeenByPlayer(p);bar.removePlayer(p);}
    @Override public boolean canBreatheUnderwater(){return true;}
    @Override public boolean canFreeze(){return false;}
    @Override public void makeStuckInBlock(net.minecraft.world.level.block.state.BlockState s,Vec3 v){
        if(!s.is(net.minecraft.world.level.block.Blocks.POWDER_SNOW))super.makeStuckInBlock(s,v);
    }
    public boolean offline(){return broken;}
    public int flags(){return entityData.get(FLAGS);}
    private void say(String text){
        for(var p:((ServerLevel)level()).players()) if(p.distanceToSqr(this)<72*72)
            p.sendSystemMessage(Component.literal("<钢建军> "+text));
    }
    private void breakdown(){
        broken=true;cast=remaining=flash=0;
        entityData.set(FLAGS,Suit.OFFLINE);
        say("检测到额度耗尽，自动切换为豆包模式");
        setNoGravity(false);
        resetFallDistance();
        Weapons.offline(this);
        Suit.shell(this,false);
        // His AI attempts to fire back immediately, triggering the same failed shot as the player.
        say("自动切除红肠");
        Weapons.redBurst(this);
        setHealth(getHealth()*.4f);
        Suit.weak(this,true);
        penalty=true;
    }
    @Override public boolean hurtServer(ServerLevel level,DamageSource source,float amount){
        float old=getHealth();
        boolean hurt=super.hurtServer(level,source,amount);
        if(hurt && !broken && isAlive() && old>getHealth() && source.getEntity() instanceof Player && random.nextInt(100)==0)breakdown();
        return hurt;
    }
    @Override protected void dropCustomDeathLoot(ServerLevel w,DamageSource s,boolean byPlayer){
        super.dropCustomDeathLoot(w,s,byPlayer);
        spawnAtLocation(w,new ItemStack(ArcPack.PRIME));
    }
    private void fly(LivingEntity target,double dist){
        setNoGravity(true);
        resetFallDistance();
        Vec3 d=target.position().subtract(position());
        Vec3 forward=new Vec3(d.x,0,d.z).normalize();
        Vec3 sideways=new Vec3(-forward.z,0,forward.x);
        double turn=Math.sin(tickCount*.045)*.22;
        double approach=dist>15?.37:dist<6?-.28:.018;
        double lift=Math.clamp((d.y+2.15+Math.sin(tickCount*.063)*.45)*.14,-.25,.25);
        var move=forward.scale(approach).add(sideways.scale(turn)).add(0,lift,0);
        setDeltaMovement(getDeltaMovement().scale(.35).add(move.scale(cast==0?.75:.18)));
        if(tickCount%2==0)Weapons.jets(this);
    }
    @Override protected void customServerAiStep(ServerLevel w){
        super.customServerAiStep(w);
        bar.setName(getDisplayName());
        bar.setProgress(Math.clamp(getHealth()/100f,0,1));
        if(cannon>0)cannon--;
        if(ultimate>0)ultimate--;
        if(nova>0)nova--;
        if(missile>0)missile--;
        if(flash>0)flash--;
        if(punch>0)punch--;
        if(broken){
            if(penalty)Suit.weak(this,true);
        }else Suit.shell(this,true);
        LivingEntity target=getTarget();
        if(target==null || !target.isAlive() || !canAttack(target)){
            cast=remaining=0;
            if(isNoGravity()){setNoGravity(false);resetFallDistance();}
            entityData.set(FLAGS,broken?Suit.OFFLINE:Suit.PRIME);
            return;
        }
        getLookControl().setLookAt(target,75,70);
        if(broken){
            if(tickCount%10==0)getNavigation().moveTo(target,1);
            if(distanceToSqr(target)<5 && punch==0 && hasLineOfSight(target)){
                punch=24;swing(net.minecraft.world.InteractionHand.MAIN_HAND,net.minecraft.world.item.component.SwingAnimation.DEFAULT);
                doHurtTarget(w,target);
            }
            return;
        }
        if(!hasLineOfSight(target)){
            if(isNoGravity())setNoGravity(false);
            if(tickCount%10==0)getNavigation().moveTo(target,1);
            cast=remaining=0;
            entityData.set(FLAGS,Suit.PRIME);
            return;
        }
        getNavigation().stop();
        fly(target,distanceTo(target));
        if(missile==0){Weapons.launch(this,target);missile=100;}
        int flags=Suit.PRIME|Suit.FLIGHT;
        if(cast==0 && cannon==0) {
            if(ultimate==0){
                say("贾维斯，帮我鲁");
                cast=35;remaining=40;
            }else if(nova==0){cast=40;remaining=60;}
            else {fire(target,10);cannon=40;}
        }
        if(cast!=0){
            flags|=Suit.CHARGING;
            if(cast==35)flags|=ULTIMATE;
            Weapons.charge(this,1-(float)remaining/(cast==35?40:60),cast==35);
            if(--remaining<=0){
                int damage=cast;
                fire(target,damage);
                if(damage==35)ultimate=800;
                if(damage==40)nova=320;
                cannon=damage==40?200:40;
                cast=0;
            }
        }
        if(flash>0) flags|=Suit.FIRING;
        if(cannon>40) flags|=Suit.HOT;
        entityData.set(FLAGS,flags);
    }
    private void fire(LivingEntity target,int power){
        Weapons.beam(this,target.getBoundingBox().getCenter().subtract(getEyePosition()),power);
        flash=power==10?6:12;
    }
    @Override protected void addAdditionalSaveData(ValueOutput out){
        super.addAdditionalSaveData(out);
        out.putBoolean("ArcFault",broken);
        out.putInt("ArcCannon",cannon);out.putInt("ArcMissile",missile);
        out.putInt("ArcNova",nova);out.putInt("ArcWhite",ultimate);
    }
    @Override protected void readAdditionalSaveData(ValueInput in){
        super.readAdditionalSaveData(in);
        penalty=broken=in.getBooleanOr("ArcFault",false);
        cannon=in.getIntOr("ArcCannon",12);missile=in.getIntOr("ArcMissile",100);
        nova=in.getIntOr("ArcNova",100);ultimate=in.getIntOr("ArcWhite",180);
        entityData.set(FLAGS,broken?Suit.OFFLINE:Suit.PRIME);
        setNoGravity(false);
        if(!level().isClientSide())Suit.shell(this,!broken);
    }
}
