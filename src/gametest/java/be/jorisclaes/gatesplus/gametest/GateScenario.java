package be.jorisclaes.gatesplus.gametest;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import be.jorisclaes.gatesplus.GatesPlus;
import be.jorisclaes.gatesplus.config.ConfigLoader;
import be.jorisclaes.gatesplus.config.GatesPlusConfig;
import be.jorisclaes.gatesplus.gate.Gate;
import be.jorisclaes.gatesplus.gate.GateGeometry;
import be.jorisclaes.gatesplus.gate.GateService;
import be.jorisclaes.gatesplus.gate.GateStatus;
import be.jorisclaes.gatesplus.session.CreateSession;
import be.jorisclaes.gatesplus.session.SessionManager;

/**
 * One gate in the 8x8x8 area of a game test. All positions are relative to the area. The standard
 * gate is 3 wide and 3 high (x 2..4, y 2..4, z 3) with its trigger at {@link #TRIGGER}; power is a
 * redstone block next to that trigger.
 */
final class GateScenario {
	static final BlockPos C1 = new BlockPos(2, 4, 3);
	static final BlockPos C2 = new BlockPos(4, 2, 3);
	static final BlockPos TRIGGER = new BlockPos(6, 2, 3);
	static final BlockPos POWER = new BlockPos(6, 1, 3);
	/** Longer than one check interval (4 ticks). */
	static final int CHECK = 6;

	final GameTestHelper helper;
	final ServerLevel level;
	private final List<TestPlayer> players = new ArrayList<>();
	private final String name;

	GateScenario(GameTestHelper helper) {
		this.helper = helper;
		this.level = helper.getLevel();
		BlockPos o = helper.absolutePos(BlockPos.ZERO);
		this.name = "g" + Integer.toHexString(o.hashCode());
		helper.setBlock(TRIGGER, Blocks.GLOWSTONE);
	}

	static GateService gates() {
		return GatesPlus.get().gates();
	}

	static SessionManager sessions() {
		return gates().sessions();
	}

	String name() {
		return name;
	}

	BlockPos abs(BlockPos relative) {
		return helper.absolutePos(relative);
	}

	// ---- players ----

	TestPlayer survival() {
		return player(GameType.SURVIVAL);
	}

	TestPlayer creative() {
		return player(GameType.CREATIVE);
	}

	TestPlayer player(GameType mode) {
		TestPlayer p = TestPlayer.join(level, abs(new BlockPos(1, 2, 6)), mode);
		players.add(p);
		return p;
	}

	/** Ends the test: gates and players of this scenario leave the shared world. */
	void succeed() {
		cleanUp();
		helper.succeed();
	}

	private void cleanUp() {
		for (TestPlayer p : players) {
			sessions().end(p, false);
			for (Gate g : gates().manager().ownedBy(p.getUUID())) gates().manager().remove(g);
			p.leave();
		}
	}

	// ---- building with the axe ----

	/** Clicks so that the air at this position becomes the next corner. */
	void clickCorner(TestPlayer p, BlockPos corner) {
		p.leftClick(abs(corner.above()), Direction.DOWN);
	}

	void clickTrigger(TestPlayer p, BlockPos trigger) {
		p.leftClick(abs(trigger), Direction.UP);
	}

	/** /gp create and the three clicks; settings follow with /gp set. */
	CreateSession select(TestPlayer p, BlockPos c1, BlockPos c2, BlockPos trigger) {
		p.command("gp create");
		p.hold(be.jorisclaes.gatesplus.wand.Wand::isWand);
		clickCorner(p, c1);
		clickCorner(p, c2);
		if (trigger != null) clickTrigger(p, trigger);
		return sessions().get(p);
	}

	/** Builds the standard gate; settings are /gp set ... arguments. */
	Gate build(TestPlayer p, String... settings) {
		return build(p, name, C1, C2, TRIGGER, settings);
	}

	Gate build(TestPlayer p, String gateName, BlockPos c1, BlockPos c2, BlockPos trigger, String... settings) {
		select(p, c1, c2, trigger);
		for (String s : settings) p.command("gp set " + s);
		p.command("gp confirm " + gateName);
		Gate g = gates().manager().ownedBy(p.getUUID()).stream() // personal or of a group
				.filter(x -> x.name().equals(gateName)).findFirst().orElse(null);
		if (g == null) throw helper.assertionException("gate not built; messages: " + p.messages());
		p.forget();
		return g;
	}

	/** The standard gate without animation, paid with exactly enough dirt. */
	Gate buildPlain(TestPlayer p, String... settings) {
		p.give(Blocks.DIRT.asItem(), 9);
		List<String> all = new ArrayList<>(List.of("animation disabled"));
		all.addAll(List.of(settings));
		return build(p, all.toArray(String[]::new));
	}

	/** Existing blocks: fills the standard gate with this block and makes a gate of them. */
	Gate adopt(TestPlayer p, Block block, String... settings) {
		fill(C1, C2, block);
		selectExisting(p);
		p.command("gp set animation disabled");
		for (String s : settings) p.command("gp set " + s);
		p.command("gp confirm " + name);
		Gate g = gate(p, name);
		if (g == null) throw helper.assertionException("gate not made; messages: " + p.messages());
		p.forget();
		return g;
	}

	CreateSession selectExisting(TestPlayer p) {
		p.command("gp create");
		p.hold(be.jorisclaes.gatesplus.wand.Wand::isWand);
		p.leftClick(abs(C1), Direction.SOUTH);
		p.leftClick(abs(C2), Direction.SOUTH);
		clickTrigger(p, TRIGGER);
		return sessions().get(p);
	}

	Gate gate(TestPlayer owner, String gateName) {
		return gates().manager().byName(Gate.scopeKey(owner.getUUID(), null), gateName);
	}

	// ---- world ----

	void fill(BlockPos a, BlockPos b, Block block) {
		for (BlockPos p : BlockPos.betweenClosed(a, b)) helper.setBlock(p.immutable(), block);
	}

	void power(boolean on) {
		helper.setBlock(POWER, on ? Blocks.REDSTONE_BLOCK : Blocks.AIR);
	}

	/** Gate blocks standing in the world, inside the gate box. */
	int blocks(Gate g) {
		return g.totalCount() - gates().countMissing(level, g);
	}

	/** Number of positions of the box holding this block. */
	int count(BlockPos a, BlockPos b, Block block) {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(a, b)) if (helper.getBlockState(p).is(block)) n++;
		return n;
	}

	// ---- assertions ----

	void check(boolean ok, String what) {
		helper.assertTrue(ok, what);
	}

	void equal(Object expected, Object actual, String what) {
		if (!java.util.Objects.equals(expected, actual)) {
			throw helper.assertionException(what + ": expected " + expected + " but was " + actual);
		}
	}

	void got(TestPlayer p, String key, Object... args) {
		if (!(args.length == 0 ? p.gotAny(key) : p.got(key, args))) {
			throw helper.assertionException("no message '" + key + "' for the player, but: " + p.messages());
		}
	}

	void state(Gate g, GateStatus status, boolean open, int blocksInWorld) {
		equal(status, g.status(), "status");
		equal(open, g.isOpen(), "open");
		equal(blocksInWorld, blocks(g), "gate blocks in the world");
	}

	/** The row of the gate stored in the database, after all queued writes. */
	Gate stored(Gate g) {
		try {
			return GatesPlus.get().storage().call(s -> s.loadGates()).get(10, TimeUnit.SECONDS).stream()
					.filter(x -> x.id() == g.id()).findFirst().orElse(null);
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	static int distance(Gate g, BlockPos p) {
		return GateGeometry.distanceToBox(g, p.getX(), p.getY(), p.getZ());
	}

	// ---- config ----

	/**
	 * Runs with these options changed (YAML, everything else default). Only within one tick: tests
	 * share the server, so the old config is back before another test runs.
	 */
	static void withConfig(String yaml, Runnable run) {
		GatesPlusConfig before = GatesPlus.get().config();
		TestPlayer.setField(GatesPlus.get(), "config", ConfigLoader.parse(new StringReader(yaml), new ArrayList<>()));
		try {
			run.run();
		} finally {
			TestPlayer.setField(GatesPlus.get(), "config", before);
		}
	}
}
