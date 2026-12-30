package com.mindcontroldog.mj;

import com.mindcontroldog.MindControlDogMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Network payloads for MJ's Dominant Hand (`mj_hand`) left-click spider-silk grapple.
 */
public final class MJGrapplePayload {
	private MJGrapplePayload() {
	}

	/** C2S: client notifies server when left-click grapple starts (true) or releases (false). */
	public record Action(boolean holding) implements CustomPacketPayload {
		public static final Type<Action> TYPE =
			new Type<>(MindControlDogMod.id("mj_grapple_action"));

		public static final StreamCodec<RegistryFriendlyByteBuf, Action> STREAM_CODEC =
			StreamCodec.composite(
				ByteBufCodecs.BOOL,
				Action::holding,
				Action::new
			);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** S2C: server syncs active grapple state and remaining 1-second cooldown back to client. */
	public record Sync(boolean active, int cooldownTicks) implements CustomPacketPayload {
		public static final Type<Sync> TYPE =
			new Type<>(MindControlDogMod.id("mj_grapple_sync"));

		public static final StreamCodec<RegistryFriendlyByteBuf, Sync> STREAM_CODEC =
			StreamCodec.composite(
				ByteBufCodecs.BOOL,
				Sync::active,
				ByteBufCodecs.VAR_INT,
				Sync::cooldownTicks,
				Sync::new
			);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}
}
