package io.github.vico93.vicosfm.client;

import com.sedmelluq.discord.lavaplayer.container.flac.FlacMetadataReader;
import com.sedmelluq.discord.lavaplayer.container.flac.frame.FlacFrameReader;
import com.sedmelluq.discord.lavaplayer.container.mp3.Mp3FrameReader;
import com.sedmelluq.discord.lavaplayer.container.ogg.OggPacketInputStream;
import com.sedmelluq.discord.lavaplayer.tools.io.BitStreamReader;
import com.sedmelluq.discord.lavaplayer.tools.io.NonSeekableInputStream;
import fr.delthas.javamp3.Sound;
import net.sourceforge.jaad.SampleBuffer;
import net.sourceforge.jaad.aac.Decoder;
import net.sourceforge.jaad.adts.ADTSDemultiplexer;
import org.apache.commons.io.input.CloseShieldInputStream;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.SequenceInputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.BlockingQueue;

/** Worker-only decoder. Every format produces equally sized, positional mono PCM buffers. */
final class RadioDecoder {
	static final int RATE = 44_100;
	static final int SAMPLES = RATE / 10;
	private final BlockingQueue<short[]> output;
	private short[] samples = new short[SAMPLES];
	private int index;
	private int phase;
	private int previous;

	RadioDecoder(BlockingQueue<short[]> output) {
		this.output = output;
	}

	void decode(InputStream source, String contentType) throws IOException, InterruptedException {
		DataInputStream input = new DataInputStream(new BufferedInputStream(source));
		input.mark(4);
		int magic = input.readInt();
		input.reset();
		String type = contentType.toLowerCase(Locale.ROOT);
		if (magic == 0x4F676753) { // OggS
			oggFlac(input);
		} else if ((magic & 0xFFF60000) == 0xFFF00000 || type.startsWith("audio/aac")) {
			aac(input);
		} else if ((magic & 0xFFE00000) == 0xFFE00000 || (magic >>> 8) == 0x494433
				|| type.startsWith("audio/mpeg") || type.startsWith("audio/mp3")) {
			mp3(input);
		} else {
			throw new IOException("Unsupported stream: expected Ogg FLAC, MPEG-1 MP3 or ADTS AAC");
		}
	}

	private void mp3(InputStream input) throws IOException, InterruptedException {
		// The HTTP response owns the socket. Closing its content stream directly can try
		// to drain the entire live broadcast on a decoder error.
		try (Sound decoder = new Sound(primeMp3(CloseShieldInputStream.wrap(input)))) {
			int channels = decoder.isStereo() ? 2 : 1;
			byte[] frame = new byte[1152 * channels * Short.BYTES];
			while (!Thread.currentThread().isInterrupted()) {
				int count = decoder.read(frame);
				if (count < 0) return;
				pcm(ByteBuffer.wrap(frame, 0, count), channels, decoder.getSamplingFrequency());
			}
		}
	}

	private static InputStream primeMp3(InputStream input) throws IOException {
		// Live Layer III can begin with a 9-bit main_data_begin pointing before byte zero.
		// Mute just the undecodable frames' side information, retaining their actual main
		// data for JavaMP3's bit reservoir. Lavaplayer only parses Java frame headers here.
		byte[] frame = new byte[1441]; // 320 kbps at 32 kHz plus padding
		var reader = new Mp3FrameReader(new NonSeekableInputStream(input), frame);
		var prefix = new ByteArrayOutputStream();
		int history = 0;
		while (history < 511) {
			if (!reader.scanForFrame(history == 0 ? 16384 : 4, true) || !reader.fillFrameBuffer()) {
				throw new IOException("Incomplete MP3 stream");
			}
			if ((frame[1] & 0x18) != 0x18) throw new IOException("JavaMP3 supports MPEG-1 only; MPEG-2/2.5 is unsupported");
			if ((frame[1] & 1) == 0) throw new IOException("CRC-protected MP3 frames are unsupported");
			int dataStart = (frame[3] & 0xC0) == 0xC0 ? 21 : 36;
			int back = (frame[4] & 255) * 2 + ((frame[5] & 255) >>> 7);
			if (back > history) {
				Arrays.fill(frame, 4, dataStart, (byte) 0);
				frame[4] = (byte) (history >>> 1);
				frame[5] = (byte) (history << 7);
			}
			prefix.write(frame, 0, reader.getFrameSize());
			if (back <= history) break;
			history += reader.getFrameSize() - dataStart;
			reader.nextFrame();
		}
		return new SequenceInputStream(new ByteArrayInputStream(prefix.toByteArray()), input);
	}

	private void aac(InputStream input) throws IOException, InterruptedException {
		ADTSDemultiplexer adts = new ADTSDemultiplexer(input);
		Decoder decoder = Decoder.create(adts.getDecoderInfo());
		SampleBuffer frame = new SampleBuffer();
		frame.setBigEndian(false);
		while (!Thread.currentThread().isInterrupted()) {
			decoder.decodeFrame(adts.readNextFrame(), frame);
			pcm(ByteBuffer.wrap(frame.getData()), frame.getChannels(), frame.getSampleRate());
		}
	}

	private void pcm(ByteBuffer data, int channels, int rate) throws IOException, InterruptedException {
		checkFormat(channels, rate);
		data.order(ByteOrder.LITTLE_ENDIAN);
		while (data.hasRemaining()) {
			int left = data.getShort();
			write(channels == 1 ? left : (left + data.getShort()) / 2, rate);
		}
	}

	private void oggFlac(InputStream input) throws IOException, InterruptedException {
		// Use Lavaplayer's packet and Java frame readers directly so ICY never reaches the decoder.
		var packets = new OggPacketInputStream(new NonSeekableInputStream(input), false);
		var header = new DataInputStream(packets);
		while (packets.startNewTrack() && packets.startNewPacket()) {
			if (header.readInt() != 0x7F464C41 || header.readByte() != 'C') throw new IOException("Expected Ogg FLAC");
			header.skipNBytes(4); // Ogg mapping version and header packet count
			if (header.readInt() != 0x664C6143) throw new IOException("Missing fLaC marker");
			var info = FlacMetadataReader.readStreamInfoBlock(header);
			checkFormat(info.channelCount, info.sampleRate);
			boolean more = info.hasMetadataBlocks;
			while (more) {
				if (!packets.startNewPacket()) throw new IOException("Missing FLAC metadata packet");
				more = (header.readUnsignedByte() & 0x80) == 0;
				packets.transferTo(OutputStream.nullOutputStream());
			}
			var bits = new BitStreamReader(packets);
			int[][] raw = new int[info.channelCount][info.maximumBlockSize];
			short[][] pcm = new short[info.channelCount][info.maximumBlockSize];
			int[] scratch = new int[FlacFrameReader.TEMPORARY_BUFFER_SIZE];
			while (packets.startNewPacket()) {
				int count = FlacFrameReader.readFlacFrame(packets, bits, info, raw, pcm, scratch);
				if (count == 0) throw new IOException("Empty FLAC frame");
				for (int i = 0; i < count; i++) {
					write(info.channelCount == 1 ? pcm[0][i] : (pcm[0][i] + pcm[1][i]) / 2, info.sampleRate);
				}
			}
		}
	}

	private static void checkFormat(int channels, int rate) throws IOException {
		if (channels < 1 || channels > 2 || rate < 8000 || rate > 96000) {
			throw new IOException("Unsupported stream: " + channels + " channels at " + rate + " Hz");
		}
	}

	private void write(int sample, int rate) throws InterruptedException {
		// Linear interpolation keeps the same OpenAL format when a station uses e.g. 48 kHz.
		phase += RATE;
		while (phase >= rate) {
			phase -= rate;
			samples[index++] = (short) (sample + (previous - sample) * (phase / (float) RATE));
			if (index == samples.length) {
				output.put(samples);
				samples = new short[SAMPLES];
				index = 0;
			}
		}
		previous = sample;
	}
}
