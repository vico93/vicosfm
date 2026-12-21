package io.github.vico93.vicosfm.client;

import io.github.vico93.vicosfm.Station;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** The current connection's copy, kept separate even on the integrated server. */
final class ClientStations {
	private static List<Station> stations = List.of();

	private ClientStations() {}

	static void update(List<Station> catalog) {
		stations = catalog.stream().filter(station -> station.validationError() == null).toList();
	}

	static List<Station> all() {
		return stations;
	}

	static @Nullable Station at(int frequency) {
		for (Station station : stations) {
			if (station.frequency() == frequency) return station;
		}
		return null;
	}

	static int snap(double frequency) {
		int result = (int) Math.round(frequency);
		double nearest = 2;
		for (Station station : stations) {
			double distance = Math.abs(station.frequency() - frequency);
			if (distance <= nearest) {
				nearest = distance;
				result = station.frequency();
			}
		}
		return result;
	}
}
