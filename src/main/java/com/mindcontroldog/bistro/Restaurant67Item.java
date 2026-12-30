package com.mindcontroldog.bistro;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;

/**
 * Structure placement item: "67餐厅" (`mindcontroldog:restaurant_67`).
 * Right-clicking on the ground generates the complete 59x33x59 "67餐厅" structure facing the player.
 */
public class Restaurant67Item extends Item {
	public Restaurant67Item(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		Player player = context.getPlayer();
		if (level instanceof ServerLevel serverLevel) {
			Direction entranceFacing = context.getHorizontalDirection().getOpposite();
			Rotation rotation = Restaurant67Placer.rotationForEntrance(entranceFacing);

			// Center placed 32 blocks ahead so the 59x59 entrance stairs land ~3 blocks in front of clicked ground.
			BlockPos desiredCenter = context.getClickedPos().relative(context.getHorizontalDirection(), 32);
			Restaurant67Placer.PlacedRestaurant placed =
				Restaurant67Placer.placeRestaurantCentered(serverLevel, desiredCenter, rotation);

			if (placed == null) {
				if (player != null) {
					player.sendOverlayMessage(
						Component.translatable("message.mindcontroldog.restaurant_67.failed")
							.withStyle(ChatFormatting.RED)
					);
				}
				return InteractionResult.FAIL;
			}

			serverLevel.playSound(
				null,
				context.getClickedPos(),
				SoundEvents.BEACON_ACTIVATE,
				SoundSource.BLOCKS,
				1.2F,
				1.05F
			);
			serverLevel.sendParticles(
				ParticleTypes.CLOUD,
				context.getClickedPos().getX() + 0.5D,
				context.getClickedPos().getY() + 1.5D,
				context.getClickedPos().getZ() + 0.5D,
				24,
				2.0D,
				1.0D,
				2.0D,
				0.04D
			);

			if (player != null) {
				if (!player.getAbilities().instabuild) {
					context.getItemInHand().shrink(1);
				}
				player.sendOverlayMessage(
					Component.translatable("message.mindcontroldog.restaurant_67.placed")
						.withStyle(ChatFormatting.GOLD)
				);
			}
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
			Component.translatable("tooltip.mindcontroldog.restaurant_67.use")
				.withStyle(ChatFormatting.GRAY)
		);
	}
}
