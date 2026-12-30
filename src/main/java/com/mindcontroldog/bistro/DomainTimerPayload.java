package com.mindcontroldog.bistro;

import com.mindcontroldog.MindControlDogMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * S2C payload synchronizing the right-side "领域展开 · 67餐厅" 120-second scoreboard countdown
 * directly to the challenged player's HUD so it is always visible regardless of server/team
 * scoreboard state.
 */
public record DomainTimerPayload(boolean active, int secondsLeft, int remainingCurry) implements CustomPacketPayload {
	public static final Type<DomainTimerPayload> TYPE =
		new Type<>(MindControlDogMod.id("domain_67_timer"));

	public static final StreamCodec<RegistryFriendlyByteBuf, DomainTimerPayload> STREAM_CODEC =
		StreamCodec.composite(
			ByteBufCodecs.BOOL,
			DomainTimerPayload::active,
			ByteBufCodecs.VAR_INT,
			DomainTimerPayload::secondsLeft,
			ByteBufCodecs.VAR_INT,
			DomainTimerPayload::remainingCurry,
			DomainTimerPayload::new
		);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
