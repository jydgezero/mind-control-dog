package com.mindcontroldog.mj;

import com.mindcontroldog.MindControlDogMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Network payloads for MJ's Dominant Hand (`mj_hand`) Spider-Man web swinging and aerial slam combo.
 */
public final class MJGrapplePayload {
	private MJGrapplePayload() {
	}

	/** C2S: client notifies server when left-click silk starts (true) or releases (false). */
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

	/** S2C: server syncs active silk tether state and remaining cooldown back to owning client. */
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

	/**
	 * S2C: broadcasts Spider-Man aerial slam combo choreography state to nearby/participating clients
	 * so the local player switches smoothly to 3rd person and all players render acrobatic flips, kicks,
	 * and dual overhead spider-silk yank strands.
	 */
	public record ComboSync(
		int playerId,
		int targetId,
		int phase,
		int phaseTick,
		double originX,
		double originY,
		double originZ,
		double currentTargetY,
		float facingYaw,
		float targetApex
	) implements CustomPacketPayload {
		public static final Type<ComboSync> TYPE =
			new Type<>(MindControlDogMod.id("mj_combo_sync"));

		public static final StreamCodec<RegistryFriendlyByteBuf, ComboSync> STREAM_CODEC =
			StreamCodec.of(
				(buf, msg) -> {
					buf.writeVarInt(msg.playerId);
					buf.writeVarInt(msg.targetId);
					buf.writeVarInt(msg.phase);
					buf.writeVarInt(msg.phaseTick);
					buf.writeDouble(msg.originX);
					buf.writeDouble(msg.originY);
					buf.writeDouble(msg.originZ);
					buf.writeDouble(msg.currentTargetY);
					buf.writeFloat(msg.facingYaw);
					buf.writeFloat(msg.targetApex);
				},
				buf -> new ComboSync(
					buf.readVarInt(),
					buf.readVarInt(),
					buf.readVarInt(),
					buf.readVarInt(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readFloat(),
					buf.readFloat()
				)
			);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}
}
