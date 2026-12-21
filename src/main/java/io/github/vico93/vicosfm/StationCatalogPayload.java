package io.github.vico93.vicosfm;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

public record StationCatalogPayload(List<Station> stations) implements CustomPacketPayload {
	public static final Type<StationCatalogPayload> TYPE = new Type<>(VicoSFM.id("station_catalog"));
	private static final int CAPACITY = RadioBlockEntity.MAX_FREQUENCY - RadioBlockEntity.MIN_FREQUENCY + 1;
	// 321 stations with long UTF-8 text can exceed 1 MiB. Bound the list count, frequency and both length prefixes.
	static final int MAX_BYTES = VarInt.MAX_VARINT_SIZE + CAPACITY * (3 * VarInt.MAX_VARINT_SIZE
			+ 3 * (Station.MAX_NAME + Station.MAX_URL));
	private static final StreamCodec<RegistryFriendlyByteBuf, Station> STATION = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Station::frequency,
			ByteBufCodecs.stringUtf8(Station.MAX_NAME), Station::name,
			ByteBufCodecs.stringUtf8(Station.MAX_URL), Station::url, Station::new);
	static final StreamCodec<RegistryFriendlyByteBuf, StationCatalogPayload> CODEC = STATION
			.apply(ByteBufCodecs.list(CAPACITY)).map(StationCatalogPayload::new, StationCatalogPayload::stations);

	@Override
	public Type<StationCatalogPayload> type() {
		return TYPE;
	}

	static void send(ServerPlayer player) {
		if (ServerPlayNetworking.canSend(player, TYPE)) {
			ServerPlayNetworking.send(player, new StationCatalogPayload(StationCatalog.get()));
		}
	}
}
