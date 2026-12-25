package be.jorisclaes.gatesplus.marker;

import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

import be.jorisclaes.gatesplus.GatesPlus;
import be.jorisclaes.gatesplus.session.CreateSession;
import be.jorisclaes.gatesplus.util.Messages;

/**
 * The two corner markers: top-left (corner 1, gold) and bottom-right (corner 2, red). Two modes,
 * chosen with config {@code session.custom-marker-blocks} at startup:
 * <ul>
 * <li>custom: own registered blocks with a texture. Registered content makes the client mod
 * mandatory for every player (Fabric registry sync refuses vanilla clients).</li>
 * <li>vanilla (default): yellow / red concrete items tagged with custom data. A placed vanilla
 * marker is only recognised by its position (the session tracks it) and gets a floating label.</li>
 * </ul>
 * Only obtainable with /gp get markerblock; breaking them drops nothing.
 *
 * The third marker (trigger, light blue) is never placed: right-clicking a block with it makes that
 * block the trigger. In both modes it is a tagged vanilla item, so it needs no registration.
 */
public final class MarkerBlocks {
	private static final String TAG = "gatesplus_marker";

	private static boolean custom;
	private static Block topLeft;
	private static Block bottomRight;
	private static Item topLeftItem;
	private static Item bottomRightItem;

	private MarkerBlocks() {}

	/**
	 * Registers the custom blocks when the config asks for them. A physical client always registers
	 * them: in singleplayer the integrated server may use them, and a modded client joining a server
	 * that has them needs the same registry entries.
	 */
	public static void register() {
		custom = GatesPlus.get().config().session().customMarkerBlocks();
		if (!custom && FabricLoader.getInstance().getEnvironmentType() != EnvType.CLIENT) return;
		topLeft = block("marker_top_left", MapColor.GOLD);
		bottomRight = block("marker_bottom_right", MapColor.COLOR_RED);
		topLeftItem = item("marker_top_left", topLeft);
		bottomRightItem = item("marker_bottom_right", bottomRight);
	}

	private static Block block(String name, MapColor color) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, GatesPlus.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, new MarkerBlock(BlockBehaviour.Properties.of()
				.setId(key)
				.mapColor(color)
				.lightLevel(state -> 10)
				.instabreak()
				.sound(SoundType.GLASS)
				.noLootTable()));
	}

	private static Item item(String name, Block block) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, GatesPlus.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key,
				new BlockItem(block, new Item.Properties().setId(key).useBlockDescriptionPrefix()));
	}

	/** True when the own (textured) marker blocks are used; false = vanilla blocks + label. */
	public static boolean custom() {
		return custom;
	}

	/** The block a marker for this corner is in the world. */
	public static Block blockFor(CreateSession.Point corner) {
		return custom ? customBlockFor(corner) : vanillaBlockFor(corner);
	}

	/** The vanilla marker block (yellow / red concrete). */
	public static Block vanillaBlockFor(CreateSession.Point corner) {
		return switch (corner) {
			case CORNER1 -> Blocks.CONCRETE.yellow();
			case CORNER2 -> Blocks.CONCRETE.red();
			case TRIGGER -> Blocks.CONCRETE.lightBlue();
		};
	}

	/** The own textured marker block, or null when it is not registered (dedicated server, vanilla mode). */
	public static Block customBlockFor(CreateSession.Point corner) {
		return corner == CreateSession.Point.CORNER1 ? topLeft : bottomRight;
	}

	/** A fresh marker item for this corner. */
	public static ItemStack create(ServerPlayer player, CreateSession.Point corner) {
		if (custom && corner != CreateSession.Point.TRIGGER) {
			return new ItemStack(corner == CreateSession.Point.CORNER1 ? topLeftItem : bottomRightItem);
		}
		ItemStack stack = new ItemStack(vanillaBlockFor(corner).asItem());
		int number = corner.ordinal() + 1; // "1", "2" or "3"
		String name = switch (corner) {
			case CORNER1 -> "get.marker.item1";
			case CORNER2 -> "get.marker.item2";
			case TRIGGER -> "get.marker.item3";
		};
		CompoundTag tag = new CompoundTag();
		tag.putInt(TAG, number);
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		stack.set(DataComponents.CUSTOM_NAME,
				Component.literal(Messages.raw(player, name)));
		stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		return stack;
	}

	/** Which corner a marker item stands for, or null when it is no marker item. */
	public static CreateSession.Point cornerOfItem(ItemStack stack) {
		if (stack == null || stack.isEmpty()) return null;
		if (topLeftItem != null && stack.getItem() == topLeftItem) return CreateSession.Point.CORNER1;
		if (bottomRightItem != null && stack.getItem() == bottomRightItem) return CreateSession.Point.CORNER2;
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data == null) return null;
		return switch (data.copyTag().getIntOr(TAG, 0)) {
			case 1 -> CreateSession.Point.CORNER1;
			case 2 -> CreateSession.Point.CORNER2;
			case 3 -> CreateSession.Point.TRIGGER;
			default -> null;
		};
	}

	/** Corner of a vanilla marker item (tagged concrete), or null. Cheap for every other item. */
	public static CreateSession.Point vanillaMarkerCorner(ItemStack stack) {
		if (stack.isEmpty() || !stack.has(DataComponents.CUSTOM_DATA)) return null;
		Item item = stack.getItem();
		if (item != Blocks.CONCRETE.yellow().asItem() && item != Blocks.CONCRETE.red().asItem()
				&& item != Blocks.CONCRETE.lightBlue().asItem()) return null;
		return cornerOfItem(stack);
	}

	public static boolean isMarkerItem(ItemStack stack) {
		return cornerOfItem(stack) != null;
	}

	/** True when the player has a marker item for this corner in the inventory or on the cursor. */
	public static boolean hasItem(ServerPlayer player, CreateSession.Point corner) {
		var inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			if (cornerOfItem(inv.getItem(i)) == corner) return true;
		}
		return cornerOfItem(player.containerMenu.getCarried()) == corner;
	}

	/**
	 * A placed marker was broken: its item returns to the inventory (never as a drop), unless the
	 * player still has one for that corner (creative does not use up placed blocks).
	 */
	public static void giveBack(ServerPlayer player, CreateSession.Point corner) {
		if (corner == null || hasItem(player, corner)) return;
		if (player.getInventory().add(create(player, corner))) player.containerMenu.broadcastChanges();
	}

	/** Gives one top-left (1), one bottom-right (2) and one trigger (3) marker; a full inventory drops them at the player. */
	public static void giveSet(ServerPlayer player) {
		for (CreateSession.Point corner : CreateSession.Point.values()) {
			if (hasItem(player, corner)) continue;
			ItemStack stack = create(player, corner);
			if (!player.getInventory().add(stack) || !stack.isEmpty()) {
				be.jorisclaes.gatesplus.gate.ReturnChestTracker.drop(player.level(), player, stack);
			}
		}
		player.containerMenu.broadcastChanges();
	}

	/** Removes every marker item from the inventory and the cursor (end of a session). */
	public static void removeItems(ServerPlayer player) {
		var inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			if (isMarkerItem(inv.getItem(i))) inv.setItem(i, ItemStack.EMPTY);
		}
		if (isMarkerItem(player.containerMenu.getCarried())) {
			player.containerMenu.setCarried(ItemStack.EMPTY);
		}
		player.containerMenu.broadcastChanges();
	}

	/** True for an own (custom) marker block; vanilla markers can only be found by position. */
	public static boolean isCustomMarker(BlockState state) {
		return topLeft != null && (state.is(topLeft) || state.is(bottomRight));
	}

	/** Corner of an own (custom) marker block, or null. */
	public static CreateSession.Point cornerOfCustom(BlockState state) {
		if (topLeft == null) return null;
		if (state.is(topLeft)) return CreateSession.Point.CORNER1;
		if (state.is(bottomRight)) return CreateSession.Point.CORNER2;
		return null;
	}
}
