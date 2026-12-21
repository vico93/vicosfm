package io.github.vico93.vicosfm.client;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Removes ICY metadata blocks from the byte stream before handing it to a decoder. */
final class IcyInputStream extends InputStream {
	private static final Pattern TITLE = Pattern.compile("(?i)(?:^|;)\\s*StreamTitle='(.*?)'(?:;|\\x00|$)", Pattern.DOTALL);
	private final InputStream input;
	private final int interval;
	private final Consumer<String> titles;
	private int audioLeft;

	IcyInputStream(InputStream input, int interval, Consumer<String> titles) {
		this.input = input;
		this.interval = interval;
		this.audioLeft = interval;
		this.titles = titles;
	}

	private void metadata() throws IOException {
		// Length is one unsigned byte in units of 16, so at most 4,080 bytes.
		int length = input.read();
		if (length < 0) throw new EOFException("Missing ICY length");
		audioLeft = interval;
		if (length == 0) return;
		byte[] bytes = input.readNBytes(length * 16);
		if (bytes.length != length * 16) throw new EOFException("Truncated ICY block");
		String block = new String(bytes, StandardCharsets.UTF_8);
		if (block.indexOf('\uFFFD') >= 0) block = new String(bytes, StandardCharsets.ISO_8859_1);
		Matcher match = TITLE.matcher(block);
		if (match.find() && !match.group(1).isBlank()) titles.accept(match.group(1));
	}

	@Override
	public int read() throws IOException {
		if (audioLeft == 0) metadata();
		int value = input.read();
		if (value >= 0) audioLeft--;
		return value;
	}

	@Override
	public int read(byte[] target, int offset, int length) throws IOException {
		if (length == 0) return 0;
		if (audioLeft == 0) metadata();
		int count = input.read(target, offset, Math.min(length, audioLeft));
		if (count > 0) audioLeft -= count;
		return count;
	}

	@Override
	public void close() throws IOException {
		input.close();
	}
}
