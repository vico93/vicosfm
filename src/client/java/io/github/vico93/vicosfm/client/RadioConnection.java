package io.github.vico93.vicosfm.client;

import org.apache.http.Header;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.impl.client.HttpClients;
import org.jspecify.annotations.Nullable;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.ArrayBlockingQueue;

/** One cancellable HTTP response and its own queue. Retunes never reuse either. */
final class RadioConnection implements AutoCloseable {
	final ArrayBlockingQueue<short[]> buffers = new ArrayBlockingQueue<>(12);
	volatile @Nullable Throwable failure;
	volatile String title = "";
	private volatile boolean closed;
	private volatile @Nullable HttpGet request;
	private final Thread worker;

	RadioConnection(String url) {
		worker = Thread.ofVirtual().name("vicosfm-stream").start(() -> receive(url));
	}

	private void receive(String url) {
		try {
			HttpGet get = new HttpGet(url);
			request = get;
			if (closed) return;
			get.setHeader("Icy-MetaData", "1");
			get.setConfig(RequestConfig.custom().setConnectTimeout(8000).setSocketTimeout(10000)
					.setMaxRedirects(5).build());
			// All codecs consume the same response, including the bytes used for format detection.
			try (var http = HttpClients.custom().disableAutomaticRetries().disableCookieManagement().build();
				 var response = http.execute(get)) {
				int status = response.getStatusLine().getStatusCode();
				if (status != 200 || response.getEntity() == null) throw new IOException("Station returned HTTP " + status);
				InputStream audio = response.getEntity().getContent();
				Header metadata = response.getFirstHeader("icy-metaint");
				if (metadata != null) {
					int interval = Integer.parseInt(metadata.getValue().strip());
					if (interval > 0) audio = new IcyInputStream(audio, interval, value -> title = value);
				}
				Header type = response.getFirstHeader("Content-Type");
				new RadioDecoder(buffers).decode(audio, type == null ? "" : type.getValue());
				throw new EOFException("Station stream ended");
			}
		} catch (Exception | LinkageError error) {
			if (!closed) failure = error;
		} finally {
			request = null;
		}
	}

	@Override
	public void close() {
		closed = true;
		worker.interrupt();
		HttpGet active = request;
		if (active != null) Thread.startVirtualThread(active::abort);
		buffers.clear();
	}
}
