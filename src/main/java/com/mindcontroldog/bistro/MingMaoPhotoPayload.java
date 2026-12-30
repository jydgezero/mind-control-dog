package com.mindcontroldog.bistro;

import com.mindcontroldog.MindControlDogMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * S2C payload instructing the client to display Ming Mao's uploaded cross-dressing photo
 * right in front of the player's HUD for {@code durationTicks} (140 ticks = 7 seconds; 0 = hide).
 */
public record MingMaoPhotoPayload(int durationTicks) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<MingMaoPhotoPayload> TYPE =
		new CustomPacketPayload.Type<>(MindControlDogMod.id("ming_mao_photo"));

	public static final StreamCodec<RegistryFriendlyByteBuf, MingMaoPhotoPayload> STREAM_CODEC =
		StreamCodec.composite(
			ByteBufCodecs.VAR_INT,
			MingMaoPhotoPayload::durationTicks,
			MingMaoPhotoPayload::new
		);

	@Override
	public CustomPacketPayload.Type<MingMaoPhotoPayload> type() {
		return TYPE;
	}
}
