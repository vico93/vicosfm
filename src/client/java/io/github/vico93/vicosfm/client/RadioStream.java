package io.github.vico93.vicosfm.client;

import net.minecraft.client.sounds.AudioStream;
import org.jspecify.annotations.Nullable;

import javax.sound.sampled.AudioFormat;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.ThreadLocalRandom;

import static io.github.vico93.vicosfm.client.RadioDecoder.SAMPLES;

/** A single positional channel for the powered radio, including gaps between stations. */
final class RadioStream implements AudioStream {
	private static final AudioFormat MONO = new AudioFormat(RadioDecoder.RATE, 16, 1, true, false);
	private volatile @Nullable RadioConnection connection;
	private volatile @Nullable RadioConnection playing;
	private volatile boolean closed;
	private short @Nullable [] tail; // Owned by the sound thread; reserve 100 ms for fading out.

	synchronized void connect(String url) {
		disconnect();
		if (!closed) connection = new RadioConnection(url);
	}

	synchronized void disconnect() {
		RadioConnection old = connection;
		connection = null;
		if (old != null) old.close();
	}

	@Override
	public AudioFormat getFormat() {
		return MONO;
	}

	@Override
	public ByteBuffer read(int expectedSize) {
		// Channel queues four reads. Poll only; never wait on HTTP or decoding here.
		ByteBuffer result = ByteBuffer.allocateDirect(SAMPLES * Short.BYTES).order(ByteOrder.LITTLE_ENDIAN);
		if (closed) return result;
		RadioConnection source = connection;
		if (source != null && source.failure != null) source = null;
		short[] music = tail;
		boolean fadeIn = false;
		if (music != null) {
			tail = source != null && playing == source ? source.buffers.poll() : null;
			if (tail != null) {
				result.asShortBuffer().put(music);
				return result;
			}
			playing = null;
		} else if (source != null && source.buffers.size() >= 5) {
			// Refill a full batch plus the fade-out buffer after an underrun.
			music = source.buffers.poll();
			tail = source.buffers.poll();
			playing = source;
			fadeIn = true;
		}
		ThreadLocalRandom random = ThreadLocalRandom.current();
		for (int i = 0; i < SAMPLES; i++) {
			int sample = random.nextInt(-720, 721);
			if (music != null) {
				int gain = fadeIn ? i : SAMPLES - 1 - i;
				sample += (music[i] - sample) * gain / (SAMPLES - 1);
			}
			result.putShort((short) sample);
		}
		return result.flip();
	}

	boolean buffering() {
		return connection == null || playing != connection;
	}

	boolean closed() {
		return closed;
	}

	@Nullable Throwable failure() {
		RadioConnection source = connection;
		return source == null ? null : source.failure;
	}

	String title() {
		RadioConnection source = connection;
		return source == null ? "" : source.title;
	}

	@Override
	public synchronized void close() {
		closed = true;
		disconnect();
	}
}
