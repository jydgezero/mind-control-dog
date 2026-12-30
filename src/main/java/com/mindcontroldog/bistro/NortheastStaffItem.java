package com.mindcontroldog.bistro;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * 东北之杖 (`mindcontroldog:northeast_staff`):
 * Modeled after Terraria's Sapphire Staff and dropped by Ming Mao (`Bistro.BOSS`).
 * Right-click unleashes "流小珍珠": swirls water particles, summons 8 hovering water pearls
 * rising from the ground that pause 1 second and launch at Ghast-fireball speed, homing onto
 * nearby enemies for 6 damage + 2 seconds of Freezing each.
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
			WaterPearlEntity.castPearlBarrage(serverLevel, player, null, true);
			player.getCooldowns().addCooldown(stack, PLAYER_COOLDOWN_TICKS);
		}
		return InteractionResult.SUCCESS;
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
