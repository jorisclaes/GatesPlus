package be.jorisclaes.gatesplus.gate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;

import be.jorisclaes.gatesplus.GatesPlus;
import be.jorisclaes.gatesplus.config.GatesPlusConfig;

/**
 * Decides which configured blocks may be used for gates. Falling blocks are allowed (they are
 * locked in place by a mixin); anything that can't be kept stable is filtered out and logged.
 */
public final class BlockFilter {
	/** block id -> block, in config order */
	private static volatile Map<String, Block> allowed = Map.of();

	private BlockFilter() {}

	public static void rebuild(GatesPlusConfig cfg) {
		Map<String, Block> out = new LinkedHashMap<>();
		List<String> whitelist = cfg.nonFullBlockWhitelist().stream().map(BlockFilter::normalize).toList();
		// blocks in the whitelist are allowed as well, they don't have to be in both lists
		Set<String> ids = new LinkedHashSet<>();
		for (String raw : cfg.allowedBlocks()) ids.add(normalize(raw));
		ids.addAll(whitelist);
		for (String id : ids) {
			Identifier key = Identifier.tryParse(id);
			Block block = key == null ? null : BuiltInRegistries.BLOCK.getOptional(key).orElse(null);
			if (block == null) {
				GatesPlus.LOGGER.warn("allowed blocks: unknown block '{}' ignored", id);
				continue;
			}
			String reason = rejectReason(block, whitelist.contains(id));
			if (reason != null) {
				GatesPlus.LOGGER.warn("allowed blocks: '{}' is not usable for gates ({}), ignored", id, reason);
				continue;
			}
			out.put(id, block);
		}
		allowed = Collections.unmodifiableMap(out);
	}

	/** Accepts "stone" as well as "minecraft:stone". */
	public static String normalize(String id) {
		String s = id.trim().toLowerCase(java.util.Locale.ROOT);
		return s.contains(":") ? s : "minecraft:" + s;
	}

	/** @return null when the block is fine, otherwise a short English reason for the log */
	static String rejectReason(Block block, boolean nonFullWhitelisted) {
		BlockState state = block.defaultBlockState();
		if (state.isAir()) return "air";
		if (be.jorisclaes.gatesplus.marker.MarkerBlocks.isCustomMarker(state)) return "marker block";
		if (block instanceof LiquidBlock || !state.getFluidState().isEmpty()) return "liquid/waterlogged";
		if (state.hasBlockEntity()) return "has a block entity (dupe/data-loss risk)";
		if (block instanceof TntBlock) return "TNT";
		if (state.isSignalSource()) return "redstone component";
		if (state.isRandomlyTicking()) return "changes by itself (random ticks)";
		if (!nonFullWhitelisted && !(block instanceof FallingBlock)
				&& !state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) {
			return "not a full block and not in non-full-block-whitelist";
		}
		if (block == Blocks.BEDROCK || block == Blocks.BARRIER || block == Blocks.STRUCTURE_VOID) return "admin block";
		return null;
	}

	/**
	 * For a gate made of blocks that are already in the world: the state to put back when it closes,
	 * i.e. the default state in the same orientation. Null when the block isn't allowed or differs in
	 * another way (double slab, snow layers, waterlogged, ...): the gate would put back something else.
	 */
	public static BlockState adoptableState(BlockState state) {
		if (state.isAir() || !allowed.containsValue(state.getBlock())) return null;
		BlockState out = state.getBlock().defaultBlockState();
		out = copy(state, out, BlockStateProperties.AXIS);
		out = copy(state, out, BlockStateProperties.HORIZONTAL_AXIS);
		out = copy(state, out, BlockStateProperties.FACING);
		out = copy(state, out, BlockStateProperties.HORIZONTAL_FACING);
		// bars, panes, fences and walls: their connections are computed again when the gate closes
		if (connects(state)) return state.getFluidState().isEmpty() ? out : null;
		return out == state ? out : null;
	}

	private static <T extends Comparable<T>> BlockState copy(BlockState from, BlockState to, Property<T> p) {
		return from.hasProperty(p) ? to.setValue(p, from.getValue(p)) : to;
	}

	/** Bars, panes, fences and walls: their shape depends on the blocks next to them. */
	static boolean connects(BlockState state) {
		return state.getBlock() instanceof CrossCollisionBlock || state.getBlock() instanceof WallBlock;
	}

	public static Map<String, Block> allowed() {
		return allowed;
	}

	public static Block allowedBlock(String id) {
		return allowed.get(normalize(id));
	}

	public static List<String> allowedIds() {
		return new ArrayList<>(allowed.keySet());
	}
}
