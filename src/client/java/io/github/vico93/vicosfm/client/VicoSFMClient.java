package io.github.vico93.vicosfm.client;

import io.github.vico93.vicosfm.IcyNowPlayingPayload;
import io.github.vico93.vicosfm.RadioBlockEntity;
import io.github.vico93.vicosfm.StationCatalogPayload;
import io.github.vico93.vicosfm.VicoSFM;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class VicoSFMClient implements ClientModInitializer {
	private final Map<RadioBlockEntity, RadioPlayback> radios = new HashMap<>();

	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(StationCatalogPayload.TYPE, (payload, context) ->
				ClientStations.update(payload.stations()));
		ClientPlayNetworking.registerGlobalReceiver(IcyNowPlayingPayload.TYPE, (payload, context) -> {
			Minecraft client = context.client();
			if (client.player != null && client.level != null
					&& payload.pos().closerToCenterThan(client.player.position(), RadioBlockEntity.RANGE)) {
				client.gui.hud.setNowPlaying(Component.literal(payload.title()));
			}
		});
		VicoSFM.RADIO.setDialOpener(radio -> Minecraft.getInstance().gui.setScreen(
				new RadioScreen(radio, radios.computeIfAbsent(radio, RadioPlayback::new))));

		// Chunk data is applied after the load callback. Read the final state on the client tick.
		ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof RadioBlockEntity radio) radios.computeIfAbsent(radio, RadioPlayback::new);
		});
		ClientBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((entity, level) -> {
			if (entity instanceof RadioBlockEntity radio) {
				RadioPlayback playback = radios.remove(radio);
				if (playback != null) playback.stop(Minecraft.getInstance());
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(client -> radios.entrySet().removeIf(entry -> {
			RadioBlockEntity radio = entry.getKey();
			if (radio.isRemoved() || radio.getLevel() != client.level) {
				entry.getValue().stop(client);
				return true;
			}
			entry.getValue().tick(client);
			return false;
		}));
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> stopAll(client));
		ClientLifecycleEvents.CLIENT_STOPPING.register(this::stopAll);
	}

	private void stopAll(Minecraft client) {
		ClientStations.update(List.of());
		radios.values().forEach(playback -> playback.stop(client));
		radios.clear();
	}
}
