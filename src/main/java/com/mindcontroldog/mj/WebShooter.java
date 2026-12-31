package com.mindcontroldog.mj;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import static com.mindcontroldog.MindControlDogMod.id;

public final class WebShooter extends Item {
    private static final ResourceKey<DamageType> WEB = ResourceKey.create(Registries.DAMAGE_TYPE, id("mj_web"));
    static final ResourceKey<DamageType> PUNCH = ResourceKey.create(Registries.DAMAGE_TYPE, id("mj_punch"));
    private static final Map<ServerLevel,List<Shot>> SHOTS = new WeakHashMap<>();
    public static final DustParticleOptions THREAD = new DustParticleOptions(0xf1faff, .75f);
    WebShooter(Properties props) { super(props); }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<net.minecraft.network.chat.Component> adder, TooltipFlag flag) {
        adder.accept(net.minecraft.network.chat.Component.translatable("tooltip.mindcontroldog.mj_hand.right").withStyle(net.minecraft.ChatFormatting.AQUA));
        adder.accept(net.minecraft.network.chat.Component.translatable("tooltip.mindcontroldog.mj_hand.left").withStyle(net.minecraft.ChatFormatting.YELLOW));
    }
    @Override public InteractionResult use(Level world, Player player, InteractionHand hand) {
        ItemStack glove = player.getItemInHand(hand);
        if (player.isSpectator() || player.getCooldowns().isOnCooldown(glove)) return InteractionResult.FAIL;
        if (world instanceof ServerLevel level) {
            fire(level, player, player.getLookAngle());
            player.getCooldowns().addCooldown(glove, 16);
        }
        return InteractionResult.SUCCESS;
    }
    @Override public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        return player == null ? InteractionResult.PASS : use(context.getLevel(), player, context.getHand());
    }
    @Override public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity entity, InteractionHand hand) {
        return use(player.level(), player, hand);
    }
    public static void fire(ServerLevel level, LivingEntity owner, Vec3 direction) {
        SHOTS.computeIfAbsent(level, w -> new ArrayList<>()).add(new Shot(owner.getUUID(), owner.getEyePosition(), direction.normalize().scale(2)));
        level.playSound(null, owner.blockPosition(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 1, 1.42f);
    }
    public static void tick(ServerLevel level) {
        var shots = SHOTS.get(level);
        if (shots != null) shots.removeIf(shot -> shot.advance(level));
    }
    static DamageSource damage(ServerLevel level, ResourceKey<DamageType> key, LivingEntity attacker) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(key), attacker);
    }
    private static final class Shot {
        private final UUID shooter;
        private Vec3 pos;
        private final Vec3 velocity;
        private int remaining = 22;
        Shot(UUID shooter, Vec3 pos, Vec3 velocity) {
            this.shooter = shooter;
            this.pos = pos;
            this.velocity = velocity;
        }
        boolean advance(ServerLevel level) {
            if (!(level.getEntity(shooter) instanceof LivingEntity source) || !level.hasChunkAt(BlockPos.containing(pos.add(velocity)))) return true;
            var block = level.clip(new ClipContext(pos, pos.add(velocity), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, source));
            Vec3 end = block.getLocation();
            LivingEntity victim = null;
            for (var mob : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos,end).inflate(.5),
                    e -> e != source && e.isAlive() && !e.isSpectator() && e.isPickable() && !source.isAlliedTo(e))) {
                var bounds = mob.getBoundingBox().inflate(.16);
                Vec3 hit = bounds.contains(pos) ? pos : bounds.clip(pos,end).orElse(null);
                if (hit != null && pos.distanceToSqr(hit) <= pos.distanceToSqr(end)) {
                    end = hit;
                    victim = mob;
                }
            }
            for (int i=0; i<6; i++) {
                Vec3 v = pos.lerp(end, i/6.0);
                level.sendParticles(THREAD, v.x,v.y,v.z, 1, .03,.03,.03, 0);
            }
            pos = end;
            level.sendParticles(ParticleTypes.END_ROD, pos.x,pos.y,pos.z, 2, .06,.06,.06, .006);
            if (victim != null) {
                victim.hurtServer(level, damage(level, WEB, source), 5);
                if (source instanceof Player) {
                    // Direct hit from MJ's Dominant Hand right-click wraps target in 3s Web Bound ("蛛丝围困")
                    // AND still spawns temporary 2x2x2 cobwebs around the target.
                    WebBoundHelper.apply(level, victim, com.mindcontroldog.effect.WebBoundMobEffect.RIGHT_CLICK_DURATION_TICKS);
                    level.playSound(null, victim.blockPosition(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 1.0f, 1.35f);
                } else {
                    // Avoid MobEffects.WEAVING because vanilla WeavingMobEffect spawns permanent untracked cobwebs on mob death!
                    victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 1), source);
                }
                BlockPos base = BlockPos.containing(victim.getX()-.5, victim.getY()+.01, victim.getZ()-.5);
                for (int x=0; x<2; x++) for (int y=0; y<2; y++) for (int z=0; z<2; z++)
                    FleetingBlocks.place(level, base.offset(x,y,z), false);
                level.playSound(null, base, SoundEvents.SPIDER_STEP, SoundSource.BLOCKS, 1.4f, .72f);
                level.sendParticles(ParticleTypes.CLOUD, pos.x,pos.y,pos.z, 16, .5,.48,.5, .035);
                return true;
            }
            if (block.getType() == HitResult.Type.BLOCK) {
                // Centre the two layers in free space on the hit side, including ceilings.
                var n = block.getDirection().getUnitVec3();
                BlockPos base = BlockPos.containing(end.add(n).add(-.5,-.5,-.5));
                for (int x=0; x<2; x++) for (int y=0; y<2; y++) for (int z=0; z<2; z++)
                    FleetingBlocks.place(level, base.offset(x,y,z), false);
                level.playSound(null, base, SoundEvents.SPIDER_STEP, SoundSource.BLOCKS, 1.4f, .72f);
                level.sendParticles(ParticleTypes.CLOUD, pos.x,pos.y,pos.z, 16, .5,.48,.5, .035);
                return true;
            }
            return --remaining <= 0;
        }
    }
}
