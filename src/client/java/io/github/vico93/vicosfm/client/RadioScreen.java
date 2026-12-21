package io.github.vico93.vicosfm.client;

import io.github.vico93.vicosfm.RadioBlockEntity;
import io.github.vico93.vicosfm.Station;
import io.github.vico93.vicosfm.TuneRadioPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.stream.IntStream;

import static io.github.vico93.vicosfm.RadioBlockEntity.MAX_FREQUENCY;
import static io.github.vico93.vicosfm.RadioBlockEntity.MIN_FREQUENCY;

final class RadioScreen extends Screen {
	private static final int WIDTH = 266;
	private static final int HEIGHT = 154;
	private static final int SCALE_WIDTH = 220;
	private static final int LABEL_STEP = 40; // 4 MHz leaves room for three-digit labels on the full band.
	private static final int AMBER = 0xFFFFC366;
	private static final String[] LABELS = IntStream.iterate(MIN_FREQUENCY, f -> f <= MAX_FREQUENCY, f -> f + LABEL_STEP)
			.mapToObj(f -> Integer.toString(f / 10)).toArray(String[]::new);
	private static final Component POWER = Component.translatable("screen.vicosfm.radio.power");
	private static final Component NO_STATION = Component.translatable("screen.vicosfm.radio.no_station");
	private static final Component HINT = Component.translatable("screen.vicosfm.radio.hint");
	private static final Component BUFFERING = Component.translatable("screen.vicosfm.radio.buffering");
	private static final Component FAILED = Component.translatable("screen.vicosfm.radio.retry");

	private final RadioBlockEntity radio;
	private final RadioPlayback playback;
	private double dial;
	private double needle;
	private List<Station> catalog;
	private Component stationName;
	private Component frequencyText;
	private boolean tuned;
	private boolean dirty;

	RadioScreen(RadioBlockEntity radio, RadioPlayback playback) {
		super(Component.translatable("screen.vicosfm.radio.title"));
		this.radio = radio;
		this.playback = playback;
		dial = needle = radio.frequency();
	}

	@Override
	protected void init() {
		updateReadout();
		int y = (height - HEIGHT) / 2 + 122;
		addRenderableWidget(Button.builder(CommonComponents.optionStatus(POWER, radio.powered()), button -> {
			radio.tune(radio.frequency(), !radio.powered());
			button.setMessage(CommonComponents.optionStatus(POWER, radio.powered()));
			dirty = true;
		}).bounds(width / 2 - 119, y, 115, 20).build());
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
				.bounds(width / 2 + 4, y, 115, 20).build());
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		// Keep the unsnapped input so small wheel deltas can move out of a station's capture range.
		double step = Math.clamp(scrollY * 3, -4.0, 4.0); // High wheel sensitivity must not skip the capture window.
		dial = Math.clamp(dial + step, MIN_FREQUENCY, MAX_FREQUENCY);
		int frequency = ClientStations.snap(dial);
		if (frequency != radio.frequency()) {
			radio.tune(frequency, radio.powered());
			updateReadout();
			dirty = true;
		}
		return true;
	}

	private void updateReadout() {
		int frequency = radio.frequency();
		catalog = ClientStations.all();
		Station station = ClientStations.at(frequency);
		tuned = station != null;
		stationName = station == null ? NO_STATION : Component.literal(font.plainSubstrByWidth(station.name(), SCALE_WIDTH));
		frequencyText = Component.translatable("screen.vicosfm.radio.frequency", frequency / 10, frequency % 10);
	}

	@Override
	public void tick() {
		if (radio.isRemoved() || radio.getLevel() != minecraft.level || minecraft.player == null
				|| !minecraft.player.isWithinBlockInteractionRange(radio.getBlockPos(), 1.0)) {
			onClose();
			return;
		}
		if (catalog != ClientStations.all()) updateReadout();
		saveChanges();
	}

	@Override
	public void removed() {
		saveChanges();
	}

	private void saveChanges() {
		if (!dirty) return;
		dirty = false;
		if (!radio.isRemoved() && radio.getLevel() == minecraft.level
				&& minecraft.getConnection() != null && ClientPlayNetworking.canSend(TuneRadioPayload.TYPE)) {
			ClientPlayNetworking.send(new TuneRadioPayload(radio.getBlockPos(), radio.frequency(), radio.powered()));
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public boolean isInGameUi() {
		return true;
	}

	@Override
	public void update(DeltaTracker delta) {
		super.update(delta);
		needle += (radio.frequency() - needle) * (1 - Math.exp(-delta.getRealtimeDeltaTicks()));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		int cx = width / 2;
		int left = cx - WIDTH / 2;
		int top = (height - HEIGHT) / 2;
		int right = left + WIDTH;
		int bottom = top + HEIGHT;
		g.fill(left, top, right, bottom, 0xFF101011);
		g.fill(left + 2, top + 2, right - 2, bottom - 2, 0xFF77777A);
		g.fill(left + 4, top + 4, right - 2, bottom - 2, 0xFF28282B);
		g.fill(left + 4, top + 4, right - 4, bottom - 4, 0xFF424245);
		g.fill(left + 14, top + 14, left + 20, top + 20, radio.powered() ? AMBER : 0xFF242426);
		g.text(font, title, left + 26, top + 13, 0xFFECE9DF);
		g.text(font, frequencyText, right - 14 - font.width(frequencyText), top + 13, AMBER);

		g.fill(left + 12, top + 29, right - 12, top + 100, 0xFF17130F);
		g.fill(left + 14, top + 31, right - 14, top + 98, 0xFF352310);
		g.centeredText(font, stationName, cx, top + 37, AMBER);
		drawScale(g, cx - SCALE_WIDTH / 2, top + 53);
		boolean listening = radio.powered() && tuned;
		boolean error = listening && playback.failed();
		Component hint = error ? FAILED : listening && playback.buffering() ? BUFFERING : HINT;
		g.centeredText(font, hint, cx, top + 106, error ? 0xFFFF9988 : 0xFFE4DFD6);
		super.extractRenderState(g);
	}

	private void drawScale(GuiGraphicsExtractor g, int left, int y) {
		g.fill(left, y + 15, left + SCALE_WIDTH + 1, y + 16, 0xFFCA8F47);
		for (int f = MIN_FREQUENCY; f <= MAX_FREQUENCY; f += 5) {
			int x = left + scaleOffset(f);
			boolean labeled = (f - MIN_FREQUENCY) % LABEL_STEP == 0;
			int length = labeled ? 12 : f % 10 == 0 ? 8 : 4;
			g.fill(x, y + 15 - length, x + 1, y + 15, AMBER);
			if (labeled) g.centeredText(font, LABELS[(f - MIN_FREQUENCY) / LABEL_STEP], x, y + 20, AMBER);
		}
		for (Station station : catalog) {
			int x = left + scaleOffset(station.frequency());
			g.fill(x - 2, y + 33, x + 3, y + 37, 0xFFFFEBB5);
		}
		int x = left + scaleOffset(needle);
		g.fill(x - 3, y - 2, x + 4, y + 2, 0xFFFF6040);
		g.fill(x - 1, y + 2, x + 2, y + 18, 0xFFFF6040);
	}

	private static int scaleOffset(double frequency) {
		return (int) Math.round((frequency - MIN_FREQUENCY) * SCALE_WIDTH / (MAX_FREQUENCY - MIN_FREQUENCY));
	}
}
