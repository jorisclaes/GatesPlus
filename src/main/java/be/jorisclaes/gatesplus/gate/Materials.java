package be.jorisclaes.gatesplus.gate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import be.jorisclaes.gatesplus.GatesPlus;
import be.jorisclaes.gatesplus.config.GatesPlusConfig;
import be.jorisclaes.gatesplus.wand.Wand;

/** Paying for gate blocks from the inventory and handing them back. */
public final class Materials {
	private Materials() {}

	/** Result of investing blocks: how many were placed and how many of those were paid. */
	public record Investment(int placed, int paid) {}

	/**
	 * Takes up to {@code wanted} blocks. Creative players (with creative-free) and servers without
	 * require-blocks get them for free but unpaid, so nothing is refunded later.
	 */
	public static Investment invest(ServerPlayer player, Block block, int wanted) {
		return invest(player, block, wanted, false);
	}

	/**
	 * @param alwaysPay also take blocks when require-blocks is off: blocks of a gate of existing blocks
	 *                  stay in the world on removal, so free ones could be farmed (creative stays free)
	 */
	public static Investment invest(ServerPlayer player, Block block, int wanted, boolean alwaysPay) {
		GatesPlusConfig.Materials cfg = GatesPlus.get().config().materials();
		if (wanted <= 0) return new Investment(0, 0);
		if ((!cfg.requireBlocks() && !alwaysPay) || (player.isCreative() && cfg.creativeFree())) {
			return new Investment(wanted, 0);
		}
		int taken = take(player, block.asItem(), wanted);
		return new Investment(taken, taken);
	}

	public static int count(ServerPlayer player, Item item) {
		Inventory inv = player.getInventory();
		int n = 0;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (s.getItem() == item && s.getComponentsPatch().isEmpty()) n += s.getCount();
		}
		return n;
	}

	public static int take(ServerPlayer player, Item item, int max) {
		Inventory inv = player.getInventory();
		int taken = 0;
		for (int i = 0; i < inv.getContainerSize() && taken < max; i++) {
			ItemStack s = inv.getItem(i);
			if (s.getItem() != item || Wand.isWand(s) || !s.getComponentsPatch().isEmpty()) continue;
			int n = Math.min(s.getCount(), max - taken);
			s.shrink(n);
			taken += n;
		}
		if (taken > 0) inv.setChanged();
		return taken;
	}

	/**
	 * Who gets blocks back, and where.
	 * @param player    null when offline: the blocks are kept for /gp claim
	 * @param level     where return chests appear (around {@code center}), or null = keep everything
	 * @param dimension where kept blocks can be claimed
	 * @param inventory small amounts go straight to the player's inventory
	 */
	public record Recipient(UUID uuid, ServerPlayer player, ServerLevel level, BlockPos center, String dimension,
			boolean inventory) {
		/** The player, where they are now. */
		public static Recipient of(ServerPlayer p) {
			return new Recipient(p.getUUID(), p, p.level(), p.blockPosition(), GateManager.dimensionId(p.level()), true);
		}

		/** In chests at the trigger of the gate, for a player who isn't near it. */
		public static Recipient atGate(ServerPlayer p, ServerLevel level, Gate gate) {
			return new Recipient(p.getUUID(), p, level, new BlockPos(gate.triggerX(), gate.triggerY(), gate.triggerZ()),
					gate.dimension(), false);
		}

		/** The offline owner of the gate: kept until they run /gp claim in the gate's dimension. */
		public static Recipient offlineOwner(Gate gate) {
			return new Recipient(gate.ownerUuid(), null, null, null, gate.dimension(), false);
		}
	}

	/**
	 * Gives back {@code count} blocks: into the inventory (rest dropped), or into return chests
	 * when more than chest-threshold items come back.
	 * @return number of blocks given (0 with return-on-remove off)
	 */
	public static int refund(Recipient to, Block block, int count) {
		return GatesPlus.get().config().materials().returnOnRemove() ? giveBack(to, block, count) : 0;
	}

	/** Like {@link #refund}, but also when return-on-remove is off. */
	public static int giveBack(Recipient to, Block block, int count) {
		if (count <= 0) return 0;
		Item item = block.asItem();
		List<ItemStack> stacks = new ArrayList<>();
		int max = new ItemStack(item).getMaxStackSize();
		for (int left = count; left > 0; left -= max) stacks.add(new ItemStack(item, Math.min(max, left)));

		if (!to.inventory() || count > GatesPlus.get().config().materials().chestThreshold()) {
			GatesPlus.get().gates().returnChests().give(to, stacks);
			return count;
		}
		for (ItemStack s : stacks) {
			if (!to.player().getInventory().add(s) || !s.isEmpty()) ReturnChestTracker.drop(to.level(), to.player(), s);
		}
		return count;
	}
}
