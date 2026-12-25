package be.jorisclaes.gatesplus.gate;

import static org.junit.jupiter.api.Assertions.*;

import java.io.StringReader;
import java.util.ArrayList;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import net.minecraft.SharedConstants;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;

import be.jorisclaes.gatesplus.config.ConfigLoader;

/** Which blocks in the world may become a gate, and what is put back for them. */
class BlockFilterTest {
	@BeforeAll
	static void setUp() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		BlockFilter.rebuild(ConfigLoader.parse(new StringReader("""
				allowed-blocks: [stone, oak_log]
				non-full-block-whitelist: [oak_fence, oak_slab]
				"""), new ArrayList<>()));
	}

	@Test
	void onlyAllowedBlocks() {
		BlockState stone = Blocks.STONE.defaultBlockState();
		assertSame(stone, BlockFilter.adoptableState(stone));
		assertNull(BlockFilter.adoptableState(Blocks.DIAMOND_BLOCK.defaultBlockState()));
		assertNull(BlockFilter.adoptableState(Blocks.AIR.defaultBlockState()));
	}

	@Test
	void orientationIsKeptAndSurvivesStorage() throws Exception {
		BlockState lying = Blocks.OAK_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X);
		assertSame(lying, BlockFilter.adoptableState(lying));
		assertNotSame(lying, BlockFilter.adoptableState(Blocks.OAK_LOG.defaultBlockState()));
		String stored = BlockStateParser.serialize(lying);
		assertSame(lying, BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, stored, false).blockState());
	}

	@Test
	void connectionsDontMatterButWaterDoes() {
		BlockState fence = Blocks.OAK_FENCE.defaultBlockState();
		assertSame(fence, BlockFilter.adoptableState(fence.setValue(BlockStateProperties.NORTH, true)));
		assertNull(BlockFilter.adoptableState(fence.setValue(BlockStateProperties.WATERLOGGED, true)));
	}

	@Test
	void doubleSlabIsRefused() {
		BlockState slab = Blocks.OAK_SLAB.defaultBlockState();
		assertSame(slab, BlockFilter.adoptableState(slab));
		assertNull(BlockFilter.adoptableState(slab.setValue(BlockStateProperties.SLAB_TYPE, SlabType.DOUBLE)));
	}
}
