package io.github.vico93.vicosfm.client;

import io.github.vico93.vicosfm.IcyReportPayload;
import io.github.vico93.vicosfm.RadioBlockEntity;
import io.github.vico93.vicosfm.VicoSFM;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;

/** Exercises real server reloads with the dial open and power off. No external stations are contacted. */
public final class RadioGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		checkMetadata();
		checkStatic();
		try (var world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksDownload();
			context.waitFor(client -> ClientStations.all().size() == 3 && ClientStations.at(980) != null);
			BlockPos pos = context.computeOnClient(client -> client.player.blockPosition().east(2));
			var server = world.getServer();
			server.runOnServer(s -> s.overworld().setBlockAndUpdate(pos, VicoSFM.RADIO.defaultBlockState()));
			context.waitFor(client -> client.level.getBlockEntity(pos) instanceof RadioBlockEntity);
			context.runOnClient(client -> {
				var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false);
				client.level.getBlockState(pos).useWithoutItem(client.level, client.player, hit);
				var screen = (RadioScreen) client.gui.screen();
				for (int i = 0; i < 33; i++) screen.mouseScrolled(0, 0, 0, 1);
			});
			var dial = context.computeOnClient(client -> client.gui.screen());
			String stations = resource("data/aircheck/vicosfm/stations.json");
			reload(server, stations);
			context.waitFor(client -> ClientStations.all().size() == 6 && ClientStations.at(940) != null
					&& ClientStations.at(1020) != null && ClientStations.at(980) != null);
			context.waitTicks(15); // Let the animated needle finish moving before capture.
			context.takeScreenshot("appended");
			reload(server, stations.replace("\"replace\": false", "\"replace\": true"));
			context.waitFor(client -> ClientStations.all().size() == 3 && ClientStations.at(980) == null);
			context.waitTicks(2);
			context.takeScreenshot("replaced");
			context.runOnClient(client -> {
				var radio = (RadioBlockEntity) client.level.getBlockEntity(pos);
				if (client.gui.screen() != dial || radio.frequency() != 980 || radio.powered()) {
					throw new AssertionError("Reload changed dial state");
				}
				dial.onClose();
			});
		}
		context.waitFor(client -> ClientStations.all().isEmpty());
	}

	private static void reload(TestServerContext server, String stations) {
		server.runOnServer(s -> {
			Path pack = s.getWorldPath(LevelResource.DATAPACK_DIR).resolve("radio-test");
			Path catalog = pack.resolve("data/aircheck/vicosfm/stations.json");
			try {
				Files.createDirectories(catalog.getParent());
				Files.writeString(pack.resolve("pack.mcmeta"), resource("pack.mcmeta"));
				Files.writeString(catalog, stations);
			} catch (IOException error) {
				throw new UncheckedIOException(error);
			}
			var repository = s.getPackRepository();
			repository.reload();
			var selected = new LinkedHashSet<>(repository.getSelectedIds());
			selected.add("file/radio-test");
			s.reloadResources(selected).join();
		});
	}

	private static String resource(String path) {
		try (var input = RadioGameTest.class.getResourceAsStream("/test-pack/" + path)) {
			return new String(Objects.requireNonNull(input).readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException error) {
			throw new UncheckedIOException(error);
		}
	}

	private static void checkMetadata() {
		var titles = new ArrayList<String>();
		// Three audio bytes, two 16-byte metadata units, three bytes, empty block, one byte.
		ByteBuffer packet = ByteBuffer.allocate(41);
		packet.put(new byte[]{'a', 'b', 'c', 2}).put("StreamTitle='It's Björk';".getBytes(StandardCharsets.UTF_8));
		packet.position(36).put(new byte[]{'d', 'e', 'f', 0, 'g'});
		try (var input = new IcyInputStream(new ByteArrayInputStream(packet.array()), 3, titles::add)) {
			if (input.read() != 'a' || !new String(input.readAllBytes(), StandardCharsets.UTF_8).equals("bcdefg")
					|| !titles.equals(List.of("It's Björk")) || !IcyReportPayload.sanitize("§eA\u202e\t  B").equals("A B")) {
				throw new AssertionError("ICY metadata or audio boundary mismatch");
			}
		} catch (IOException error) {
			throw new UncheckedIOException(error);
		}
	}

	private static void checkStatic() {
		RadioStream stream = new RadioStream();
		try (stream) {
			var samples = stream.read(88200).asShortBuffer();
			int peak = 0;
			while (samples.hasRemaining()) peak = Math.max(peak, Math.abs((int) samples.get()));
			if (peak == 0 || peak > 1000) throw new AssertionError("Unexpected static peak: " + peak);
		}
		ByteBuffer silence = stream.read(88200);
		while (silence.hasRemaining()) {
			if (silence.get() != 0) throw new AssertionError("Static continued after close");
		}
	}
}
