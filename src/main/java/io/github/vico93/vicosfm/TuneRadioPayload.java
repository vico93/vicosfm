package io.github.vico93.vicosfm;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public record TuneRadioPayload(BlockPos pos, int frequency, boolean powered) implements CustomPacketPayload {
	public static final Type<TuneRadioPayload> TYPE = new Type<>(VicoSFM.id("tune_radio"));
	static final StreamCodec<RegistryFriendlyByteBuf, TuneRadioPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, TuneRadioPayload::pos,
			ByteBufCodecs.VAR_INT, TuneRadioPayload::frequency,
			ByteBufCodecs.BOOL, TuneRadioPayload::powered, TuneRadioPayload::new);

	@Override
	public Type<TuneRadioPayload> type() {
		return TYPE;
	}

	static void handle(TuneRadioPayload request, ServerPlayNetworking.Context context) {
		ServerPlayer player = context.player();
		ServerLevel level = player.level();
		if (request.frequency < RadioBlockEntity.MIN_FREQUENCY || request.frequency > RadioBlockEntity.MAX_FREQUENCY) return;
		if (player.isSpectator() || !player.isWithinBlockInteractionRange(request.pos, 1.0)
				|| !level.isLoaded(request.pos) || !player.mayInteract(level, request.pos)) return;
		if (level.getBlockEntity(request.pos) instanceof RadioBlockEntity radio) {
			if (context.server().isSingleplayer() && !context.server().isPublished()) {
				if (context.server().isSingleplayerOwner(player.nameAndId())) radio.tune(request.frequency, request.powered);
			} else {
				// Validate future ICY reports without changing or broadcasting the radio's state.
				radio.noteListener(player, request.frequency, request.powered);
			}
		}
	}
}
