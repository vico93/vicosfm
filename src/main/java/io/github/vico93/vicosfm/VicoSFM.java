package io.github.vico93.vicosfm;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Set;

public class VicoSFM implements ModInitializer {
	public static final String MOD_ID = "vicosfm";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
	private static final Identifier RADIO_ID = id("radio");
	public static final RadioBlock RADIO = Registry.register(BuiltInRegistries.BLOCK, RADIO_ID,
			new RadioBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, RADIO_ID))
					.mapColor(MapColor.COLOR_BLACK).sound(BlockSoundSets.METAL).strength(2.0F, 6.0F)));
	public static final BlockEntityType<RadioBlockEntity> RADIO_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			RADIO_ID, new BlockEntityType<>(RadioBlockEntity::new, Set.of(RADIO)));
	public static final SoundEvent RADIO_SOUND = Registry.register(BuiltInRegistries.SOUND_EVENT, RADIO_ID,
			SoundEvent.createVariableRangeEvent(RADIO_ID));

	@Override
	public void onInitialize() {
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, RADIO_ID);
		BlockItem item = Registry.register(BuiltInRegistries.ITEM, itemKey,
				new BlockItem(RADIO, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS)
				.register(output -> output.insertAfter(Items.JUKEBOX, item));

		PayloadTypeRegistry.serverboundPlay().register(TuneRadioPayload.TYPE, TuneRadioPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(TuneRadioPayload.TYPE, TuneRadioPayload::handle);
		PayloadTypeRegistry.clientboundPlay().register(StationCatalogPayload.TYPE, StationCatalogPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(IcyReportPayload.TYPE, IcyReportPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(IcyReportPayload.TYPE, IcyReportPayload::handle);
		PayloadTypeRegistry.clientboundPlay().register(IcyNowPlayingPayload.TYPE, IcyNowPlayingPayload.CODEC);
		ServerLifecycleEvents.SERVER_STARTED.register(server -> StationCatalog.reload(server.getResourceManager()));
		ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> {
			if (!success) return;
			StationCatalog.reload(resources);
			server.getPlayerList().getPlayers().forEach(StationCatalogPayload::send);
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> StationCatalogPayload.send(handler.player));
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
