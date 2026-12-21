package io.github.vico93.vicosfm;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record IcyNowPlayingPayload(BlockPos pos, String title) implements CustomPacketPayload {
	public static final Type<IcyNowPlayingPayload> TYPE = new Type<>(VicoSFM.id("icy_now_playing"));
	static final StreamCodec<RegistryFriendlyByteBuf, IcyNowPlayingPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, IcyNowPlayingPayload::pos,
			ByteBufCodecs.stringUtf8(IcyReportPayload.MAX_TITLE), IcyNowPlayingPayload::title, IcyNowPlayingPayload::new);

	@Override
	public Type<IcyNowPlayingPayload> type() {
		return TYPE;
	}
}
