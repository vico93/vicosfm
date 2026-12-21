package io.github.vico93.vicosfm.client;

import io.github.vico93.vicosfm.RadioBlockEntity;
import io.github.vico93.vicosfm.VicoSFM;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;

import java.util.concurrent.CompletableFuture;

final class RadioSound extends AbstractSoundInstance {
	final RadioStream stream = new RadioStream();

	RadioSound(BlockPos pos) {
		super(VicoSFM.RADIO_SOUND, SoundSource.RECORDS, SoundInstance.createUnseededRandom());
		x = pos.getX() + 0.5;
		y = pos.getY() + 0.5;
		z = pos.getZ() + 0.5;
		volume = RadioBlockEntity.RANGE / 16.0F; // Same linear range as SimpleSoundInstance.forJukeboxSong.
	}

	@Override
	public boolean canStartSilent() {
		return true;
	}

	@Override
	public CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary library, Identifier id, boolean repeatInstantly) {
		return CompletableFuture.completedFuture(stream);
	}
}
