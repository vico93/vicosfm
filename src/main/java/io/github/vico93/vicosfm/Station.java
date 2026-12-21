package io.github.vico93.vicosfm;

import org.jspecify.annotations.Nullable;

import java.net.URI;

public record Station(int frequency, String name, String url) {
	static final int MAX_NAME = 128;
	static final int MAX_URL = 1024;

	public @Nullable String validationError() {
		if (frequency < RadioBlockEntity.MIN_FREQUENCY || frequency > RadioBlockEntity.MAX_FREQUENCY) {
			return "frequency must be between " + RadioBlockEntity.MIN_FREQUENCY / 10.0
					+ " and " + RadioBlockEntity.MAX_FREQUENCY / 10.0 + " MHz";
		}
		if (name.isBlank() || name.length() > MAX_NAME) return "name must be nonblank and at most " + MAX_NAME + " characters";
		if (url.length() > MAX_URL) return "url exceeds " + MAX_URL + " characters";
		try {
			URI uri = URI.create(url);
			if (uri.getHost() != null && uri.getPort() <= 65535
					&& ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))) return null;
		} catch (IllegalArgumentException exception) {
			// Do not put potentially private URL contents in the validation log.
		}
		return "url must be an HTTP(S) URL with a valid host and port";
	}
}
