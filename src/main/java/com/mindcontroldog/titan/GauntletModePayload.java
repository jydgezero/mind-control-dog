package com.mindcontroldog.titan;

import com.mindcontroldog.MindControlDogMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Network payloads synchronizing Infinity Gauntlet Alt-menu skill selection between client & server.
 */
public final class GauntletModePayload {
	private GauntletModePayload() {
	}

	/** C2S: player picked a skill from the Alt menu. */
	public record Select(int skillId) implements CustomPacketPayload {
		public static final Type<Select> TYPE =
			new Type<>(MindControlDogMod.id("gauntlet_skill_select"));

		public static final StreamCodec<RegistryFriendlyByteBuf, Select> STREAM_CODEC =
			StreamCodec.composite(
				ByteBufCodecs.VAR_INT,
				Select::skillId,
				Select::new
			);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** S2C: server confirms/syncs active skill mode back to the client HUD. */
	public record Sync(int skillId) implements CustomPacketPayload {
		public static final Type<Sync> TYPE =
			new Type<>(MindControlDogMod.id("gauntlet_skill_sync"));

		public static final StreamCodec<RegistryFriendlyByteBuf, Sync> STREAM_CODEC =
			StreamCodec.composite(
				ByteBufCodecs.VAR_INT,
				Sync::skillId,
				Sync::new
			);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}
}
