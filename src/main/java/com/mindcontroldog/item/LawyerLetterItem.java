package com.mindcontroldog.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * 律师函 (`mindcontroldog:lawyer_letter`):
 * Dropped by Lingguang AI Robot (`mindcontroldog:lingguang_robot`) on death.
 */
public class LawyerLetterItem extends Item {
	public LawyerLetterItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!level.isClientSide() && player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
			serverPlayer.sendSystemMessage(
				Component.translatable("message.mindcontroldog.lawyer_letter.read")
					.withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
				true
			);
			level.playSound(
				null,
				player.getX(),
				player.getY(),
				player.getZ(),
				SoundEvents.BOOK_PAGE_TURN,
				SoundSource.PLAYERS,
				0.9F,
				1.0F
			);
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
			Component.translatable("tooltip.mindcontroldog.lawyer_letter.desc")
				.withStyle(ChatFormatting.RED)
		);
	}
}
