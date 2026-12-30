package com.mindcontroldog.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * Paper note item: "灵光ai帮我生成东北人吃大酱视频" (`mindcontroldog:lingguang_prompt_note`).
 * Holding this slip of paper within 5 blocks of a Lingguang AI Robot drives it into permanent
 * red-eyed rage mode with its 3D ergonomic office chair.
 */
public class LingguangPromptNoteItem extends Item {
	public LingguangPromptNoteItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!level.isClientSide()) {
			player.sendOverlayMessage(
				Component.translatable("message.mindcontroldog.lingguang_prompt_note.read")
					.withStyle(ChatFormatting.YELLOW)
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
			Component.translatable("tooltip.mindcontroldog.lingguang_prompt_note.desc")
				.withStyle(ChatFormatting.GRAY)
		);
	}
}
