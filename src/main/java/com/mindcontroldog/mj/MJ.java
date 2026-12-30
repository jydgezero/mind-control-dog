package com.mindcontroldog.mj;

import com.mindcontroldog.PandaPack;
import com.mindcontroldog.bistro.*;
import com.mindcontroldog.registry.ModEntities;
import net.minecraft.core.*;
import net.minecraft.core.particles.*;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.*;

public final class MJ extends PathfinderMob {
    static final int IDLE=0, PUNCH=1, SHOT=2, SWING=3, CHEW=4;
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(MJ.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(MJ.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<BlockPos> HOOK = SynchedEntityData.defineId(MJ.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Long> HAPPY = SynchedEntityData.defineId(MJ.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> MEALS = SynchedEntityData.defineId(MJ.class, EntityDataSerializers.INT);
    private int nextShot, nextPunch, nextVoice, nextSwing, swingStart, swingLength, protectUntil;
    private int chewing, pathAt, nextMealCheck;
    private Marker restaurant;
    private BlockPos plate;
    private boolean helping;
    private Vec3 anchor;
    public MJ(EntityType<? extends MJ> type, Level world) { super(type, world); }
    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 100).add(Attributes.ATTACK_DAMAGE, 4)
            .add(Attributes.FOLLOW_RANGE, 32).add(Attributes.MOVEMENT_SPEED, .31).add(Attributes.STEP_HEIGHT, 1);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(ACTION, IDLE);
        b.define(START, 0L);
        b.define(HOOK, BlockPos.ZERO);
        b.define(HAPPY, 0L);
        b.define(MEALS, 0);
    }
    @Override protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putLong("MJHappyUntil", entityData.get(HAPPY));
        out.putInt("MJMeals", meals());
        out.putBoolean("MJHelping", helping);
        out.putInt("MJVoice", Math.max(0, nextVoice-tickCount));
    }
    @Override protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        entityData.set(HAPPY, in.getLongOr("MJHappyUntil", 0L));
        entityData.set(MEALS, Math.clamp(in.getIntOr("MJMeals", 0), 0, 4));
        helping = in.getBooleanOr("MJHelping", false);
        nextVoice = tickCount + in.getIntOr("MJVoice", 0);
    }
    public int meals() { return entityData.get(MEALS); }
    public boolean happy() { return level().getGameTime() < entityData.get(HAPPY); }
    public int action() { return entityData.get(ACTION); }
    float elapsed(float partial) { return level().getGameTime()-entityData.get(START)+partial; }
    BlockPos hook() { return entityData.get(HOOK); }
    private void pose(int action) {
        if (action != action()) {
            entityData.set(START, level().getGameTime());
            entityData.set(ACTION, action);
        }
    }
    public static boolean hunts(LivingEntity e) {
        var t = e.getType();
        return t == ModEntities.TAN_ZHAN || t == ModEntities.ZHANG_CHENYU || t == ModEntities.GUO_JIANING
            || t == Bistro.YANG || t == PandaPack.CAT || e instanceof Enemy || t.getCategory() == MobCategory.MONSTER;
    }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 9));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, true, (e,w) -> hunts(e)));
    }
    @Override public void makeStuckInBlock(BlockState state, Vec3 speed) {
        if (!state.is(Blocks.COBWEB) && !state.is(Blocks.POWDER_SNOW)) super.makeStuckInBlock(state, speed);
    }
    @Override public boolean canFreeze() { return false; }
    @Override protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean byPlayer) {
        super.dropCustomDeathLoot(level, source, byPlayer);
        spawnAtLocation(level, new ItemStack(MJPack.HAND));
    }
    @Override protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        // A hit between spawn and the first tick has the same timestamp as an unused HurtByTargetGoal.
        if (tickCount == 1 && getLastHurtByMobTimestamp() == 0 && getLastHurtByMob() != null)
            setLastHurtByMob(getLastHurtByMob());
        if (happy()) {
            if (tickCount%4 == 0) snow(level);
        } else if (entityData.get(HAPPY) != 0L) {
            entityData.set(HAPPY, 0L);
            entityData.set(MEALS, 0);
        }
        if (tickCount < protectUntil) resetFallDistance();
        var enemy = getTarget();
        if (enemy != null && enemy.isAlive() && canAttack(enemy)) {
            chewing = 0;
            fight(level, enemy);
        } else {
            if (anchor != null) release();
            if (action() != CHEW) pose(IDLE);
            dine(level);
        }
    }
    private void fight(ServerLevel level, LivingEntity enemy) {
        double range = distanceToSqr(enemy);
        boolean visible = hasLineOfSight(enemy);
        getLookControl().setLookAt(enemy, 55, 45);
        if (visible && range <= Math.pow(2.1 + enemy.getBbWidth()*.5, 2)) {
            if (anchor != null) release();
            getNavigation().stop();
            pose(PUNCH);
            if (tickCount >= nextPunch) {
                nextPunch = tickCount+4;
                if (tickCount >= nextVoice) {
                    playSound(MJPack.VOICE, 1.2f, 1);
                    nextVoice = tickCount+120;
                }
                enemy.hurtServer(level, WebShooter.damage(level, WebShooter.PUNCH, this), 4);
                Vec3 center = enemy.getBoundingBox().getCenter();
                level.sendParticles(ParticleTypes.CRIT, center.x,center.y,center.z, 6, .21,.2,.21, .08);
                playSound(SoundEvents.PLAYER_ATTACK_STRONG, .6f, .96f+random.nextFloat()*.2f);
            }
            return;
        }
        if (anchor != null) {
            if (travelOnSilk(enemy)) return;
            release();
        }
        if (visible && tickCount >= nextShot) {
            WebShooter.fire(level, this, enemy.getBoundingBox().getCenter().subtract(getEyePosition()));
            nextShot = tickCount+48;
            pose(SHOT);
        } else if (action() != SHOT || elapsed(0) >= 7) {
            if (visible && range > 36 && tickCount >= nextSwing) {
                hook(level, enemy);
                return;
            }
            pose(IDLE);
        }
        if (tickCount >= pathAt) {
            getNavigation().moveTo(enemy, 1.15);
            pathAt = tickCount+8;
        }
    }
    private void hook(ServerLevel level, LivingEntity enemy) {
        Vec3 eye = getEyePosition();
        Vec3 toward = enemy.position().subtract(position());
        double d = toward.horizontalDistance();
        // Prefer an overhead block. In open terrain pull on the target itself.
        var end = eye.add(toward.x*.62, Math.min(11, 4+d*.55), toward.z*.62);
        var hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        anchor = hit.getType() == HitResult.Type.BLOCK ? hit.getLocation() : enemy.getEyePosition();
        entityData.set(HOOK, BlockPos.containing(anchor));
        swingStart = tickCount;
        swingLength = Math.clamp((int)Math.ceil(d/1.04), 7, 23);
        nextSwing = tickCount+46;
        protectUntil = tickCount+swingLength+28;
        getNavigation().stop();
        playSound(SoundEvents.SNOWBALL_THROW, .8f, .68f);
        pose(SWING);
        travelOnSilk(enemy);
    }
    private boolean travelOnSilk(LivingEntity enemy) {
        int age = tickCount-swingStart;
        if (age >= swingLength || (age > 2 && horizontalCollision)) return false;
        Vec3 delta = enemy.position().subtract(position());
        double d = delta.horizontalDistance();
        if (d < 1) return false;
        double phase = (age+.5)/swingLength;
        double lift = Math.cos(phase*Math.PI)*Math.min(.64, .08*swingLength);
        double speed = Math.min(d*.52, .83+.49*Math.sin(phase*Math.PI));
        Vec3 pull = anchor.subtract(getEyePosition()).normalize().scale(.14);
        setDeltaMovement(delta.x/d*speed+pull.x, lift+pull.y+Math.clamp(delta.y*.09,-.26,.34), delta.z/d*speed+pull.z);
        return true;
    }
    private void release() {
        anchor = null;
        setDeltaMovement(getDeltaMovement().multiply(.16, .3, .16));
        pose(IDLE);
    }
    private void dine(ServerLevel level) {
        boolean scan = tickCount >= nextMealCheck;
        if (scan) {
            restaurant = MJMeals.restaurant(level, this);
            nextMealCheck = tickCount+15;
        }
        if (restaurant == null || !restaurant.isAlive()) {
            if (plate != null) getNavigation().stop();
            plate = null;
            chewing = 0;
            pose(IDLE);
            return;
        }
        if (plate == null || !level.getBlockState(plate).is(Bistro.CURRY)) {
            if (helping && MJMeals.complete(restaurant)) celebrate(level);
            if (plate == null && !scan) return;
            plate = MJMeals.nearest(level, restaurant, this);
            chewing = 0;
            pathAt = 0;
            pose(IDLE);
            if (plate == null) return;
        }
        Vec3 center = Vec3.atCenterOf(plate);
        getLookControl().setLookAt(center.x,center.y,center.z, 45, 40);
        if (getEyePosition().distanceToSqr(center) > 3.9*3.9) {
            if (tickCount >= pathAt) {
                // The dish sits on furniture. Navigate to the aisle, not onto the dish.
                var path = getNavigation().createPath(plate, 3);
                if (path != null) getNavigation().moveTo(path, 1.08);
                pathAt = tickCount+18;
            }
            pose(IDLE);
            chewing = 0;
            return;
        }
        getNavigation().stop();
        pose(CHEW);
        if (++chewing%5 == 0) {
            playSound(SoundEvents.GENERIC_EAT.value(), .8f, .91f+random.nextFloat()*.2f);
            Vec3 v = getEyePosition().lerp(center, .25);
            level.sendParticles(new DustParticleOptions(0xc66e25, 1), v.x,v.y-.2,v.z, 7, .14,.09,.14, .04);
        }
        if (chewing >= 20) {
            if (MJMeals.eat(level, plate)) {
                helping = true;
                entityData.set(MEALS, Math.min(4, meals()+1));
                if (MJMeals.complete(restaurant)) celebrate(level);
            }
            chewing = 0;
            nextMealCheck = 0;
            plate = null;
            pose(IDLE);
        }
    }
    private void celebrate(ServerLevel level) {
        helping = false;
        entityData.set(HAPPY, level.getGameTime()+1200);
        level.sendParticles(ParticleTypes.HEART, getX(), getY()+2.2, getZ(), 8, .6,.23,.6, .05);
        playSound(SoundEvents.PLAYER_BURP, 1, 1.08f);
        snow(level);
    }
    private void snow(ServerLevel level) {
        for (int i=0; i<8; i++) {
            double a = random.nextDouble()*Math.PI*2, r = 1.25+random.nextDouble()*2.1;
            BlockPos pos = BlockPos.containing(getX()+r*Math.cos(a), getY()+.05, getZ()+r*Math.sin(a));
            if (!level.hasChunkAt(pos) || !level.getBlockState(pos).isAir() || !level.getBlockState(pos.below()).isSolid()) continue;
            FleetingBlocks.place(level, pos, true);
            level.sendParticles(ParticleTypes.SNOWFLAKE, pos.getX()+.5,pos.getY()+1.2,pos.getZ()+.5, 5, .38,.32,.38, .018);
            break;
        }
    }
}
