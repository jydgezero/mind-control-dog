package com.mindcontroldog.bistro;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 东北之杖 (`mindcontroldog:northeast_staff`):
 * Modeled after Terraria's Sapphire Staff and dropped by Ming Mao (`Bistro.BOSS`).
 * Right-click unleashes "流小珍珠": swirls water particles, summons 8 hovering water pearls
 * rising from the ground that pause 1 second and launch at Ghast-fireball speed, homing onto
 * attacking players and nearby enemies for 6 damage + 2 seconds of Freezing each.
 */
public class NortheastStaffItem extends Item {
	public static final int PLAYER_COOLDOWN_TICKS = 10 * 20; // 10s practical combat cooldown

	public NortheastStaffItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(stack)) {
			return InteractionResult.FAIL;
		}
		if (level instanceof ServerLevel serverLevel) {
			LivingEntity aimed = findAimedPriorityTarget(serverLevel, player);
			WaterPearlEntity.castPearlBarrage(serverLevel, player, aimed, true);
			player.getCooldowns().addCooldown(stack, PLAYER_COOLDOWN_TICKS);
		}
		return InteractionResult.SUCCESS;
	}

	/**
	 * If the player is actively looking near an attacking player or enemy mob, lock onto it immediately.
	 */
	@Nullable
	private static LivingEntity findAimedPriorityTarget(ServerLevel level, Player player) {
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle().normalize();
		AABB box = player.getBoundingBox().inflate(WaterPearlEntity.HOMING_SEARCH_RADIUS);
		LivingEntity best = null;
		double bestScore = Double.MAX_VALUE;
		for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, box, e ->
			e != player
				&& e.isAlive()
				&& !e.isSpectator()
				&& !(e instanceof ArmorStand)
				&& !e.isAlliedTo(player)
				&& (!(e instanceof Player other) || (!other.isCreative() && WaterPearlEntity.isAttackingPlayer(level, player, other)))
		)) {
			Vec3 to = candidate.getBoundingBox().getCenter().subtract(eye);
			double dist = to.length();
			if (dist < 0.1D || dist > WaterPearlEntity.HOMING_SEARCH_RADIUS) {
				continue;
			}
			double dot = look.dot(to.scale(1.0D / dist));
			if (dot < 0.88D) {
				continue;
			}
			double score = dist * (1.15D - dot);
			if (candidate instanceof Player) {
				score *= 0.25D;
			}
			if (score < bestScore) {
				bestScore = score;
				best = candidate;
			}
		}
		return best;
	}

	@Override
	public void appendHoverText(
		ItemStack stack,
		TooltipContext context,
		TooltipDisplay tooltipDisplay,
		Consumer<Component> tooltipAdder,
		TooltipFlag flag
	) {
		tooltipAdder.accept(
			Component.translatable("tooltip.mindcontroldog.northeast_staff.use")
				.withStyle(ChatFormatting.AQUA)
		);
	}
}
