package com.mindcontroldog.titan;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class Gauntlet extends Item {
    private static final int RANGE = 40;
    private static final Map<ServerPlayer, Timers> TIMERS = new WeakHashMap<>();
    private static final Map<UUID, GauntletSkill> SELECTED_SKILLS = new HashMap<>();

    Gauntlet(Item.Properties props) {
        super(props);
    }

    public static GauntletSkill getSelectedSkill(UUID playerUuid) {
        return SELECTED_SKILLS.getOrDefault(playerUuid, GauntletSkill.MAIN_DEFAULT);
    }

    public static void setSelectedSkill(ServerPlayer player, int skillId) {
        GauntletSkill skill = GauntletSkill.byId(skillId);
        SELECTED_SKILLS.put(player.getUUID(), skill);
        ServerPlayNetworking.send(player, new GauntletModePayload.Sync(skill.id()));
        player.sendSystemMessage(
                Component.translatable("titan.menu.selected", Component.translatable(skill.nameKey())),
                true
        );
    }

    public static void clearPlayer(UUID uuid) {
        SELECTED_SKILLS.remove(uuid);
    }

    public static void clearAll() {
        SELECTED_SKILLS.clear();
        TIMERS.clear();
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.hurtEnemy(stack, target, attacker);
        if (target.level() instanceof ServerLevel level) {
            Stones.launch(level, attacker, target);
        }
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        return cast(player, null, hand);
    }

    private static boolean valid(ServerPlayer player, LivingEntity entity) {
        return entity != player
                && entity.isAlive()
                && entity.level() == player.level()
                && entity.isPickable()
                && entity.isAttackable()
                && !entity.isSpectator()
                && !player.isAlliedTo(entity)
                && (!(entity instanceof Player other) || (!other.isCreative() && player.canHarmPlayer(other)))
                && !entity.isPassengerOfSameVehicle(player)
                && player.distanceToSqr(entity) <= RANGE * RANGE;
    }

    private static LivingEntity aimed(ServerPlayer player, ServerLevel level) {
        Vec3 eye = player.getEyePosition();
        Vec3 reach = player.getLookAngle().scale(RANGE);
        Vec3 hitPos = level.clip(new ClipContext(eye, eye.add(reach), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getLocation();
        double bestDist = eye.distanceToSqr(hitPos);
        LivingEntity best = null;
        for (LivingEntity entity : level.getEntitiesOfClass(
                LivingEntity.class,
                new AABB(eye, hitPos).inflate(0.6D),
                candidate -> valid(player, candidate)
        )) {
            AABB box = entity.getBoundingBox().inflate(0.08D);
            Vec3 clip = box.contains(eye) ? eye : box.clip(eye, hitPos).orElse(null);
            if (clip == null) {
                continue;
            }
            double dist = eye.distanceToSqr(clip);
            if (dist < bestDist) {
                bestDist = dist;
                best = entity;
            }
        }
        return best;
    }

    static InteractionResult cast(Player player, LivingEntity target, InteractionHand hand) {
        if (player.isSpectator() || hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (!(player instanceof ServerPlayer serverPlayer) || !(player.level() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        boolean sneaking = player.isShiftKeyDown();
        Timers timers = TIMERS.computeIfAbsent(serverPlayer, p -> new Timers());
        long now = level.getGameTime();
        GauntletSkill skill = getSelectedSkill(serverPlayer.getUUID());

        return switch (skill) {
            case MIND -> castMind(serverPlayer, level, target, timers, now);
            case SOUL -> castSoul(serverPlayer, level, timers, now);
            case SPACE -> castSpace(serverPlayer, level, target, timers, now);
            case MAIN_DEFAULT -> sneaking
                    ? castSpace(serverPlayer, level, target, timers, now)
                    : castReality(serverPlayer, level, target, timers, now);
        };
    }

    private static InteractionResult castMind(
            ServerPlayer serverPlayer,
            ServerLevel level,
            LivingEntity target,
            Timers timers,
            long now
    ) {
        long wait = timers.mind - now;
        if (wait > 0L) {
            serverPlayer.sendSystemMessage(Component.translatable("titan.wait", (wait + 19L) / 20L), true);
            return InteractionResult.FAIL;
        }
        if (target == null) {
            target = aimed(serverPlayer, level);
        }
        if (!(target instanceof Mob mob)
                || !target.isAlive()
                || mob.isNoAi()
                || serverPlayer.distanceToSqr(mob) > RANGE * RANGE
                || !serverPlayer.hasLineOfSight(mob)) {
            serverPlayer.sendSystemMessage(Component.translatable("titan.pick"), true);
            return InteractionResult.FAIL;
        }
        Minds.change(level, serverPlayer, mob, null);
        timers.mind = now + 240L;
        serverPlayer.sendSystemMessage(Component.translatable("titan.friendly", mob.getDisplayName()), true);
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult castSoul(
            ServerPlayer serverPlayer,
            ServerLevel level,
            Timers timers,
            long now
    ) {
        long wait = timers.soul - now;
        if (wait > 0L) {
            serverPlayer.sendSystemMessage(Component.translatable("titan.wait", (wait + 19L) / 20L), true);
            return InteractionResult.FAIL;
        }
        GunMu.summon(level, serverPlayer);
        timers.soul = now + 600L;
        serverPlayer.sendSystemMessage(Component.translatable("titan.squad"), true);
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult castSpace(
            ServerPlayer serverPlayer,
            ServerLevel level,
            LivingEntity target,
            Timers timers,
            long now
    ) {
        if (now < timers.blink) {
            serverPlayer.sendSystemMessage(
                    Component.translatable("titan.space_cool", (timers.blink - now + 19L) / 20L),
                    true
            );
            return InteractionResult.FAIL;
        }
        if (target == null) {
            target = aimed(serverPlayer, level);
        }
        if (target == null || !valid(serverPlayer, target) || !serverPlayer.hasLineOfSight(target)) {
            serverPlayer.sendSystemMessage(Component.translatable("titan.aim"), true);
            return InteractionResult.FAIL;
        }
        if (!Stones.blink(level, serverPlayer, target)) {
            serverPlayer.sendSystemMessage(Component.translatable("titan.unsafe"), true);
            return InteractionResult.FAIL;
        }
        timers.blink = now + 120L;
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult castReality(
            ServerPlayer serverPlayer,
            ServerLevel level,
            LivingEntity target,
            Timers timers,
            long now
    ) {
        if (now < timers.laser) {
            serverPlayer.sendSystemMessage(
                    Component.translatable("titan.ray_cool", (timers.laser - now + 19L) / 20L),
                    true
            );
            return InteractionResult.FAIL;
        }
        if (target == null) {
            target = aimed(serverPlayer, level);
        }
        if (target == null || !valid(serverPlayer, target) || !serverPlayer.hasLineOfSight(target)) {
            serverPlayer.sendSystemMessage(Component.translatable("titan.aim"), true);
            return InteractionResult.FAIL;
        }
        boolean bindReady = timers.bind <= now;
        if (bindReady) {
            RealityCage.bind(level, target);
            timers.bind = now + 240L;
        }
        Stones.beam(level, serverPlayer, target);
        timers.laser = now + 40L;
        serverPlayer.sendSystemMessage(
                bindReady
                        ? Component.translatable("titan.bound")
                        : Component.translatable("titan.bind_cool", (timers.bind - now + 19L) / 20L),
                true
        );
        return InteractionResult.SUCCESS;
    }

    static final class Timers {
        long laser;
        long bind;
        long blink;
        long mind;
        long soul;

        private Timers() {
        }
    }
}
