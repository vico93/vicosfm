package io.github.vico93.vicosfm;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

import java.util.regex.Pattern;

/** Untrusted ICY update reported by a listening client. */
public record IcyReportPayload(BlockPos pos, int frequency, String title) implements CustomPacketPayload {
	public static final Type<IcyReportPayload> TYPE = new Type<>(VicoSFM.id("icy_report"));
	public static final int INTERVAL_TICKS = 100;
	static final int MAX_TITLE = 160;
	private static final Pattern FORMATTING = Pattern.compile("(?i)§[0-9a-fk-orx]?|[\\p{Cc}\\p{Cf}\\p{Cs}\\p{Zl}\\p{Zp}]");
	private static final Pattern SPACES = Pattern.compile("\\s+");
	static final StreamCodec<RegistryFriendlyByteBuf, IcyReportPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, IcyReportPayload::pos,
			ByteBufCodecs.VAR_INT, IcyReportPayload::frequency,
			ByteBufCodecs.stringUtf8(1024), IcyReportPayload::title, IcyReportPayload::new);

	@Override
	public Type<IcyReportPayload> type() {
		return TYPE;
	}

	public static String sanitize(String value) {
		String clean = SPACES.matcher(FORMATTING.matcher(value).replaceAll("")).replaceAll(" ").strip();
		if (clean.length() <= MAX_TITLE) return clean;
		int end = Character.isHighSurrogate(clean.charAt(MAX_TITLE - 1)) ? MAX_TITLE - 1 : MAX_TITLE;
		return clean.substring(0, end).stripTrailing();
	}

	static void handle(IcyReportPayload report, ServerPlayNetworking.Context context) {
		ServerPlayer player = context.player();
		var level = player.level();
		if (player.isSpectator() || !report.pos.closerToCenterThan(player.position(), RadioBlockEntity.RANGE)
				|| !level.isLoaded(report.pos) || !(level.getBlockEntity(report.pos) instanceof RadioBlockEntity radio)
				|| StationCatalog.get().stream().noneMatch(station -> station.frequency() == report.frequency)) return;
		String title = sanitize(report.title);
		if (!radio.acceptTitle(player, report.frequency, title)) return;
		IcyNowPlayingPayload payload = new IcyNowPlayingPayload(report.pos, title);
		for (ServerPlayer nearby : level.players()) {
			if (report.pos.closerToCenterThan(nearby.position(), RadioBlockEntity.RANGE)
					&& ServerPlayNetworking.canSend(nearby, IcyNowPlayingPayload.TYPE)) {
				ServerPlayNetworking.send(nearby, payload);
			}
		}
	}
}
