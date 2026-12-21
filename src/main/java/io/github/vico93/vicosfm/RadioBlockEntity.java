package io.github.vico93.vicosfm;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.Map;
import java.util.WeakHashMap;

public final class RadioBlockEntity extends BlockEntity {
	// Tenths of a MHz, including positions between stations.
	public static final int MIN_FREQUENCY = 760;
	public static final int MAX_FREQUENCY = 1080;
	public static final int RANGE = 64;
	private int frequency = MIN_FREQUENCY;
	private boolean powered;
	// Server-only, transient ICY validation. Shared worlds have independent local dials.
	private final Map<ServerPlayer, Integer> listeners = new WeakHashMap<>();
	private String lastTitle = "";
	private long lastTitleTick;

	RadioBlockEntity(BlockPos pos, BlockState state) {
		super(VicoSFM.RADIO_ENTITY, pos, state);
	}

	public int frequency() {
		return frequency;
	}

	public boolean powered() {
		return powered;
	}

	public void tune(int frequency, boolean powered) {
		if (this.frequency == frequency && this.powered == powered) return;
		this.frequency = Math.clamp(frequency, MIN_FREQUENCY, MAX_FREQUENCY);
		this.powered = powered;
		if (level instanceof ServerLevel) setChanged();
	}

	void noteListener(ServerPlayer player, int frequency, boolean powered) {
		if (powered) listeners.put(player, frequency);
		else listeners.remove(player);
	}

	boolean acceptTitle(ServerPlayer player, int reportedFrequency, String title) {
		var server = player.level().getServer();
		if (server.isSingleplayer() && !server.isPublished()) {
			if (!powered || frequency != reportedFrequency) return false;
		} else if (listeners.getOrDefault(player, -1) != reportedFrequency) {
			return false;
		}
		long now = player.level().getGameTime();
		if (title.isBlank() || title.equals(lastTitle)
				|| (!lastTitle.isEmpty() && now - lastTitleTick < IcyReportPayload.INTERVAL_TICKS)) return false;
		lastTitle = title;
		lastTitleTick = now;
		return true;
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("Frequency", frequency);
		output.putBoolean("Powered", powered);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		frequency = Math.clamp(input.getIntOr("Frequency", MIN_FREQUENCY), MIN_FREQUENCY, MAX_FREQUENCY);
		powered = input.getBooleanOr("Powered", false);
	}

	@Override
	public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
		// Restore the local dial from the initial chunk after a reload. No live updates or shared state.
		if (level instanceof ServerLevel serverLevel && serverLevel.getServer().isSingleplayer()
				&& !serverLevel.getServer().isPublished()) {
			return saveWithoutMetadata(registries);
		}
		return super.getUpdateTag(registries);
	}
}
