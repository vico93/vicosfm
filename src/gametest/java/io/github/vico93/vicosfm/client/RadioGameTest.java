package io.github.vico93.vicosfm.client;

import io.github.vico93.vicosfm.IcyReportPayload;
import io.github.vico93.vicosfm.RadioBlockEntity;
import io.github.vico93.vicosfm.VicoSFM;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Blocks;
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
			server.runOnServer(s -> s.overworld().setBlockAndUpdate(pos, VicoSFM.RADIO.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.WEST)));
			context.waitFor(client -> client.level.getBlockEntity(pos) instanceof RadioBlockEntity);
			context.runOnClient(client -> {
				checkMaterial(client.level, pos);
				var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false);
				client.level.getBlockState(pos).useWithoutItem(client.level, client.player, hit);
				scroll((RadioScreen) client.gui.screen(), 73); // 76.0 → 97.9, captured by 98.0.
			});
			var dial = context.computeOnClient(client -> (RadioScreen) client.gui.screen());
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
			});

			reload(server, resource("data/efm/vicosfm/stations.json"));
			context.waitFor(client -> ClientStations.all().size() == 4 && ClientStations.at(791) != null);
			context.runOnClient(client -> {
				var radio = (RadioBlockEntity) client.level.getBlockEntity(pos);
				scroll(dial, 40);
				if (radio.frequency() != 1080) throw new AssertionError("Upper dial limit");
				scroll(dial, -110);
				if (radio.frequency() != 760) throw new AssertionError("Lower dial limit");
				scroll(dial, 10);
				if (radio.frequency() != 791 || radio.powered()) throw new AssertionError("Expected 79.1 MHz lock");
			});
			context.waitTicks(15);
			context.takeScreenshot("extended");
			// README screenshots: powered dial, then the wooden radio with a dancing parrot.
			context.runOnClient(client -> ((RadioBlockEntity) client.level.getBlockEntity(pos)).tune(791, true));
			context.waitTicks(80);
			context.runOnClient(client -> { dial.onClose(); var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.WEST, pos, false); client.level.getBlockState(pos).useWithoutItem(client.level, client.player, hit); });
			context.waitTicks(15);
			context.takeScreenshot("readme-dial");
			context.runOnClient(client -> dial.onClose());
			server.runOnServer(s -> {
				var level = s.overworld();
				for (int dx = -3; dx <= 3; dx++) {
					for (int dz = -3; dz <= 3; dz++) {
						level.setBlockAndUpdate(pos.offset(dx, -1, dz), Blocks.OAK_PLANKS.defaultBlockState());
					}
				}
				var parrot = EntityTypes.PARROT.spawn(level, pos.south(), EntitySpawnReason.COMMAND);
				if (parrot != null) parrot.setNoAi(true);
			});
			context.waitTicks(60);
			context.runOnClient(client -> {
				client.player.setPos(pos.getX() - 3.2, pos.getY() - 1.0, pos.getZ() + 0.5);
				client.player.setYRot(-90);
				client.player.setXRot(18);
			});
			context.waitTicks(10);
			context.takeScreenshot("readme-radio");
			context.runOnClient(client -> {
				client.player.setPos(pos.getX() - 2.6, pos.getY() - 1.0, pos.getZ() + 1.6);
				client.player.setYRot(-115);
				client.player.setXRot(18);
			});
			context.waitTicks(10);
			context.takeScreenshot("readme-parrot");
		}
		context.waitFor(client -> ClientStations.all().isEmpty());
	}

	private static void scroll(RadioScreen dial, int steps) {
		for (int i = 0; i < Math.abs(steps); i++) dial.mouseScrolled(0, 0, 0, Integer.signum(steps));
	}

	private static void checkMaterial(Level level, BlockPos pos) {
		var radio = level.getBlockState(pos);
		var jukebox = Blocks.JUKEBOX.defaultBlockState();
		if (!radio.getSounds().equals(jukebox.getSounds()) || radio.instrument() != jukebox.instrument()
				|| radio.getMapColor(level, pos) != jukebox.getMapColor(level, pos)
				|| radio.getDestroySpeed(level, pos) != 2 || radio.getBlock().getExplosionResistance() != 6
				|| !radio.ignitedByLava() || !jukebox.ignitedByLava()) {
			throw new AssertionError("Radio material differs from jukebox");
		}
		if (!radio.is(BlockTags.MINEABLE_WITH_AXE) || !jukebox.is(BlockTags.MINEABLE_WITH_AXE)
				|| new ItemStack(Items.IRON_AXE).getDestroySpeed(radio) <= ItemStack.EMPTY.getDestroySpeed(radio)) {
			throw new AssertionError("Expected faster axe mining");
		}
		if (!new ItemStack(Items.JUKEBOX).has(DataComponents.COOKING_FUEL)
				|| new ItemStack(VicoSFM.RADIO).has(DataComponents.COOKING_FUEL)) {
			throw new AssertionError("Only the jukebox item should be fuel");
		}
		var fire = FlammableBlockRegistry.getDefaultInstance();
		for (var block : List.of(Blocks.JUKEBOX, VicoSFM.RADIO)) {
			var entry = fire.get(block);
			if (entry.getIgniteOdds() != 0 || entry.getBurnOdds() != 0) throw new AssertionError("Unexpected fire spread");
		}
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
