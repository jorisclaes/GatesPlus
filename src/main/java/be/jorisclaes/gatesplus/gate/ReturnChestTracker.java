package be.jorisclaes.gatesplus.gate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;

import be.jorisclaes.gatesplus.GatesPlus;
import be.jorisclaes.gatesplus.storage.PendingItem;
import be.jorisclaes.gatesplus.storage.ReturnChestRecord;
import be.jorisclaes.gatesplus.util.Messages;

/**
 * Hands back many gate blocks in ordinary vanilla chests. A chest is removed automatically once it
 * is empty; breaking it simply follows the normal game rules (contents and chest drop).
 */
public final class ReturnChestTracker {
	private static final int SEARCH_RADIUS = 3;
	private final List<ReturnChestRecord> chests = new ArrayList<>();
	/** Blocks that found no room in a chest, waiting for /gp claim: owner -> (dimension + item -> amount). */
	private final Map<UUID, Map<PendingItem, Integer>> pending = new HashMap<>();

	public void load(List<ReturnChestRecord> records, Map<UUID, Map<PendingItem, Integer>> pendingReturns) {
		chests.clear();
		chests.addAll(records);
		pending.clear();
		pendingReturns.forEach((owner, items) -> pending.put(owner, new LinkedHashMap<>(items)));
	}

	/** Total number of blocks waiting for this player, in every dimension. */
	public int pendingCount(UUID owner) {
		int n = 0;
		for (int amount : pending.getOrDefault(owner, Map.of()).values()) n += amount;
		return n;
	}

	/** Dimensions where blocks wait for this player, e.g. "minecraft:overworld, minecraft:the_nether". */
	public String pendingDimensions(UUID owner) {
		return pending.getOrDefault(owner, Map.of()).keySet().stream().map(PendingItem::dimension).distinct()
				.collect(java.util.stream.Collectors.joining(", "));
	}

	/**
	 * Hands back blocks in chests; whatever finds no room (or everything, for an offline player) is kept
	 * (memory + database) until the player runs /gp claim in that dimension.
	 */
	public void give(Materials.Recipient to, List<ItemStack> stacks) {
		List<ItemStack> left = to.level() == null ? stacks : spawn(to.level(), to.center(), to.uuid(), to.player(), stacks);
		if (left.isEmpty()) return;
		int n = 0;
		for (ItemStack s : left) {
			addPending(to.uuid(), new PendingItem(to.dimension(), itemId(s)), s.getCount());
			n += s.getCount();
		}
		if (to.player() != null) Messages.send(to.player(), "chest.pending", n);
	}

	private static String itemId(ItemStack s) {
		return BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
	}

	private static ServerLevel levelOf(MinecraftServer server, String dimension) {
		Identifier id = Identifier.tryParse(dimension);
		return id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
	}

	/**
	 * /gp claim: places chests with the waiting blocks of this dimension, as many as fit here; the rest
	 * keeps waiting. Blocks never move to another dimension (unless theirs no longer exists).
	 * @return number of blocks handed out
	 */
	public int claim(ServerLevel level, ServerPlayer player) {
		UUID owner = player.getUUID();
		if (pendingCount(owner) == 0) {
			Messages.send(player, "claim.none");
			return 0;
		}
		String here = GateManager.dimensionId(level);
		List<ItemStack> stacks = new ArrayList<>();
		int total = 0;
		for (var e : List.copyOf(pending.get(owner).entrySet())) {
			PendingItem kept = e.getKey();
			if (!kept.dimension().equals(here) && levelOf(level.getServer(), kept.dimension()) != null) continue;
			Identifier id = Identifier.tryParse(kept.item());
			Item item = id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
			int amount = e.getValue();
			setPending(owner, kept, 0);
			if (item == null || item == Items.AIR) continue; // unknown item (mod removed?): nothing to give, forget it
			int max = new ItemStack(item).getMaxStackSize();
			for (int left = amount; left > 0; left -= max) stacks.add(new ItemStack(item, Math.min(max, left)));
			total += amount;
		}
		int rest = 0;
		for (ItemStack s : spawn(level, player.blockPosition(), owner, player, stacks)) {
			addPending(owner, new PendingItem(here, itemId(s)), s.getCount());
			rest += s.getCount();
		}
		if (total > 0) {
			if (rest == 0) Messages.send(player, "claim.done", total);
			else if (rest == total) Messages.send(player, "claim.no_room", rest);
			else Messages.send(player, "claim.partial", total - rest, rest);
		}
		int elsewhere = pendingCount(owner) - rest;
		if (elsewhere > 0) Messages.send(player, "claim.other_dimension", elsewhere, pendingDimensions(owner));
		return total - rest;
	}

	private void addPending(UUID owner, PendingItem item, int amount) {
		setPending(owner, item, pending.getOrDefault(owner, Map.of()).getOrDefault(item, 0) + amount);
	}

	private void setPending(UUID owner, PendingItem item, int amount) {
		if (amount > 0) {
			pending.computeIfAbsent(owner, k -> new LinkedHashMap<>()).put(item, amount);
		} else {
			Map<PendingItem, Integer> items = pending.get(owner);
			if (items != null) {
				items.remove(item);
				if (items.isEmpty()) pending.remove(owner);
			}
		}
		GatesPlus.get().storage().run(s -> s.setPendingReturn(owner, item, amount));
	}

	public int count() {
		return chests.size();
	}

	/**
	 * Puts {@code stacks} into new chests around {@code center}; {@code notify} (may be null) hears where.
	 * @return the stacks that found no room (no free spot left)
	 */
	private List<ItemStack> spawn(ServerLevel level, BlockPos center, UUID owner, ServerPlayer notify, List<ItemStack> stacks) {
		List<BlockPos> placed = new ArrayList<>();
		int index = 0;
		while (index < stacks.size()) {
			BlockPos pos = findFreeSpot(level, center, placed);
			if (pos == null) break;
			level.setBlock(pos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
			BlockEntity be = level.getBlockEntity(pos);
			if (!(be instanceof Container container)) break;
			for (int slot = 0; slot < container.getContainerSize() && index < stacks.size(); slot++) {
				container.setItem(slot, stacks.get(index++));
			}
			placed.add(pos);
			ReturnChestRecord rec = new ReturnChestRecord(GateManager.dimensionId(level), pos.getX(), pos.getY(),
					pos.getZ(), owner, System.currentTimeMillis());
			chests.add(rec);
			GatesPlus.get().storage().run(s -> s.insertReturnChest(rec));
			if (notify != null) Messages.send(notify, "chest.placed", pos.getX(), pos.getY(), pos.getZ());
		}
		return new ArrayList<>(stacks.subList(index, stacks.size()));
	}

	public static void drop(ServerLevel level, ServerPlayer player, ItemStack stack) {
		ItemEntity item = new ItemEntity(level, player.getX(), player.getY() + 0.5, player.getZ(), stack);
		level.addFreshEntity(item);
	}

	private static BlockPos findFreeSpot(ServerLevel level, BlockPos center, List<BlockPos> taken) {
		for (int r = 1; r <= SEARCH_RADIUS; r++) {
			for (int dy = 0; dy <= 1; dy++) {
				for (int dx = -r; dx <= r; dx++) {
					for (int dz = -r; dz <= r; dz++) {
						if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
						BlockPos p = center.offset(dx, dy, dz);
						if (taken.contains(p) || !level.getBlockState(p).isAir()) continue;
						if (GatesPlus.get().gates().manager().gateAt(level, p) != null) continue;
						if (isNextToChest(level, p)) continue;
						return p;
					}
				}
			}
		}
		return null;
	}

	/** Avoid touching other chests so vanilla never merges ours into a double chest. */
	private static boolean isNextToChest(Level level, BlockPos p) {
		for (BlockPos n : new BlockPos[] {p.north(), p.south(), p.east(), p.west()}) {
			if (level.getBlockState(n).is(Blocks.CHEST) || level.getBlockState(n).is(Blocks.TRAPPED_CHEST)) return true;
		}
		return false;
	}

	/** Every second: forget broken chests and remove empty ones. */
	public void tick(MinecraftServer server) {
		Iterator<ReturnChestRecord> it = chests.iterator();
		while (it.hasNext()) {
			ReturnChestRecord rec = it.next();
			Identifier dim = Identifier.tryParse(rec.dimension());
			if (dim == null) continue;
			ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, dim));
			if (level == null) continue;
			BlockPos pos = new BlockPos(rec.x(), rec.y(), rec.z());
			if (!level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) continue;
			boolean remove;
			if (!level.getBlockState(pos).is(Blocks.CHEST)) {
				remove = true; // broken or replaced: normal game logic already handled it
			} else if (level.getBlockEntity(pos) instanceof Container c && c.isEmpty()) {
				level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
				remove = true;
			} else {
				remove = false;
			}
			if (remove) {
				it.remove();
				GatesPlus.get().storage().run(s -> s.deleteReturnChest(rec.dimension(), rec.x(), rec.y(), rec.z()));
			}
		}
	}
}
