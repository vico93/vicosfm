package io.github.vico93.vicosfm.client;

import io.github.vico93.vicosfm.IcyReportPayload;
import io.github.vico93.vicosfm.RadioBlockEntity;
import io.github.vico93.vicosfm.Station;
import io.github.vico93.vicosfm.VicoSFM;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/** Client tick state for one placed radio, independent of the dial's lifetime. */
final class RadioPlayback {
	private final RadioBlockEntity radio;
	private @Nullable Station station;
	private @Nullable RadioSound sound;
	private int settleTicks;
	private int retryTicks;
	private boolean failed;
	private boolean started;
	private String lastTitle = "";
	private int reportCooldown;

	RadioPlayback(RadioBlockEntity radio) {
		this.radio = radio;
	}

	void tick(Minecraft client) {
		if (reportCooldown > 0) reportCooldown--;
		// Records channels are paused by vanilla. Discard both OpenAL and decoder queues
		// on entry, so the first tick after resume always starts a fresh live connection.
		if (!radio.powered() || client.isPaused() || client.player == null
				|| !radio.getBlockPos().closerToCenterThan(client.player.position(), RadioBlockEntity.RANGE)) {
			stop(client);
			return;
		}
		if (sound != null && (sound.stream.closed() || !client.getSoundManager().isActive(sound))) stop(client);
		if (sound == null) {
			if (retryTicks > 0) {
				retryTicks--;
				return;
			}
			sound = new RadioSound(radio.getBlockPos());
			if (client.getSoundManager().play(sound) == SoundEngine.PlayResult.NOT_STARTED) {
				sound.stream.close();
				sound = null;
				retryTicks = 100;
				VicoSFM.LOGGER.warn("No streaming sound channel for radio at {}", radio.getBlockPos());
				return;
			}
		}
		Station target = ClientStations.at(radio.frequency());
		if (!Objects.equals(target, station)) {
			sound.stream.disconnect();
			station = target;
			failed = started = false;
			lastTitle = "";
			settleTicks = 4; // Avoid connecting to every station while sweeping the dial.
		}
		if (station == null || failed) return;
		if (settleTicks > 0) {
			if (--settleTicks == 0) {
				VicoSFM.LOGGER.info("Connecting to {} at {}", station.name(), radio.getBlockPos());
				sound.stream.connect(station.url());
			}
			return;
		}
		Throwable error = sound.stream.failure();
		if (error != null) {
			failed = true;
			sound.stream.disconnect();
			VicoSFM.LOGGER.warn("Radio error: {} at {}", station.name(), radio.getBlockPos(), error);
			client.player.sendSystemMessage(Component.translatable("screen.vicosfm.radio.error", station.name()));
			return;
		}
		if (sound.stream.buffering()) return;
		if (!started) {
			started = true;
			VicoSFM.LOGGER.info("Streaming {} at {}", station.name(), radio.getBlockPos());
		}
		// Keep networking on the client tick; a cancelled worker cannot send a stale report.
		String title = sound.stream.title();
		if (reportCooldown == 0 && !title.equals(lastTitle) && ClientPlayNetworking.canSend(IcyReportPayload.TYPE)) {
			lastTitle = title;
			String clean = IcyReportPayload.sanitize(title);
			if (!clean.isEmpty()) {
				ClientPlayNetworking.send(new IcyReportPayload(radio.getBlockPos(), station.frequency(), clean));
				// Coalesce rapid changes to the latest title instead of losing it during cooldown.
				reportCooldown = IcyReportPayload.INTERVAL_TICKS + 2;
			}
		}
	}

	void stop(Minecraft client) {
		retryTicks = 0;
		if (sound == null) return;
		client.getSoundManager().stop(sound);
		sound.stream.close();
		sound = null;
		station = null;
		failed = started = false;
		VicoSFM.LOGGER.info("Stopped radio at {}", radio.getBlockPos());
	}

	boolean failed() {
		return failed;
	}

	boolean buffering() {
		return sound == null || sound.stream.buffering();
	}
}
