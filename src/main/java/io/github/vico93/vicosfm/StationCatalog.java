package io.github.vico93.vicosfm;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Only the server publishes a catalog, after startup or a successful datapack reload. */
final class StationCatalog {
	private static List<Station> stations = List.of();

	private StationCatalog() {}

	static List<Station> get() {
		return stations;
	}

	static void reload(ResourceManager manager) {
		// Resource stacks are grouped by ID. Preserve pack priority across namespaces as well.
		Map<PackResources, Integer> priority = new IdentityHashMap<>();
		manager.listPacks().forEachOrdered(pack -> priority.put(pack, priority.size()));
		record File(Identifier id, Resource resource) {}
		List<File> files = new ArrayList<>();
		manager.listResourceStacks("vicosfm", id -> id.getPath().equals("vicosfm/stations.json"))
				.forEach((id, stack) -> stack.forEach(resource -> files.add(new File(id, resource))));
		files.sort(Comparator.comparingInt((File file) -> priority.getOrDefault(file.resource.source(), Integer.MAX_VALUE))
				.thenComparing(File::id));

		Map<Integer, Station> result = new TreeMap<>();
		for (File file : files) {
			String source = file.resource.sourcePackId() + " / " + file.id;
			try (Reader reader = file.resource.openAsReader()) {
				merge(JsonParser.parseReader(reader).getAsJsonObject(), source, result);
			} catch (IOException | RuntimeException error) {
				VicoSFM.LOGGER.error("Skipping FM catalog {}: {}", source, error.getMessage());
			}
		}
		stations = List.copyOf(result.values());
		VicoSFM.LOGGER.info("Loaded {} FM stations", stations.size());
	}

	private static void merge(JsonObject root, String source, Map<Integer, Station> result) {
		if (!root.has("stations") || !root.get("stations").isJsonArray()) {
			throw new IllegalArgumentException("stations must be an array");
		}
		JsonElement replace = root.get("replace");
		if (replace != null) {
			if (!replace.isJsonPrimitive() || !replace.getAsJsonPrimitive().isBoolean()) {
				throw new IllegalArgumentException("replace must be a boolean");
			}
			if (replace.getAsBoolean()) result.clear();
		}
		int index = 0;
		for (JsonElement entry : root.getAsJsonArray("stations")) {
			try {
				Station station = parse(entry.getAsJsonObject());
				if (result.put(station.frequency(), station) != null) {
					VicoSFM.LOGGER.warn("Duplicate FM frequency {} MHz: {} stations[{}] wins",
							station.frequency() / 10.0, source, index);
				}
			} catch (RuntimeException error) {
				VicoSFM.LOGGER.error("Skipping {} stations[{}]: {}", source, index, error.getMessage());
			}
			index++;
		}
	}

	private static Station parse(JsonObject entry) {
		JsonElement mhz = entry.get("frequency");
		if (mhz == null || !mhz.isJsonPrimitive() || !mhz.getAsJsonPrimitive().isNumber()) {
			throw new IllegalArgumentException("frequency must be a number in MHz");
		}
		int frequency;
		try {
			frequency = mhz.getAsBigDecimal().scaleByPowerOfTen(1).intValueExact();
		} catch (ArithmeticException error) {
			throw new IllegalArgumentException("frequency must be in 0.1 MHz steps from 88.0 to 108.0");
		}
		Station station = new Station(frequency, text(entry, "name"), text(entry, "url"));
		String problem = station.validationError();
		if (problem != null) throw new IllegalArgumentException(problem);
		return station;
	}

	private static String text(JsonObject entry, String key) {
		JsonElement value = entry.get(key);
		if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
			throw new IllegalArgumentException(key + " must be a string");
		}
		return value.getAsString().strip();
	}
}
