package be.jorisclaes.gatesplus.gametest.client;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import be.jorisclaes.gatesplus.GatesPlus;
import be.jorisclaes.gatesplus.gametest.TestPlayer;
import be.jorisclaes.gatesplus.gate.Gate;
import be.jorisclaes.gatesplus.gate.GateStatus;

/**
 * End to end with the real client (and the client mod) in a singleplayer world: select with the
 * mouse, build, open and close with redstone, walk through, and load the world again.
 * Screenshots end up in build/run/clientGameTest/screenshots.
 */
public class GateClientGameTest implements FabricClientGameTest {
	/** The gate: x 1..3, y -60..-58 (on the ground of the flat world), z 0. */
	private static final BlockPos LOW = new BlockPos(1, -60, 0), HIGH = new BlockPos(3, -58, 0);
	private static final BlockPos TRIGGER = new BlockPos(5, -60, 0);

	/** Far enough back to have the whole gate in the picture. */
	private static final String VIEW = "2.5 -60 6.5 180 0";

	@Override
	public void runTest(ClientGameTestContext context) {
		TestWorldSave save;
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			save = world.getWorldSave();
			world.getConnection().waitForChunksRender();
			// a wall to click on, right behind the gate
			world.getServer().runCommand("fill 1 -60 -1 3 -58 -1 minecraft:glowstone");
			world.getServer().runCommand("setblock 5 -60 0 minecraft:glowstone");
			world.getServer().runCommand("gamemode creative @a");
			stand(context, world, "2.5 -60 3.5 180 0");

			command(context, world, "gp create");
			click(context, world, new BlockPos(1, -58, -1));
			click(context, world, new BlockPos(3, -60, -1));
			click(context, world, TRIGGER);
			var s = world.getServer().computeOnServer(server -> GatesPlus.get().gates().sessions()
					.get(server.getPlayerList().getPlayers().getFirst()));
			check(new BlockPos(1, -58, 0).equals(s.corner1()), "corner 1: " + s.corner1());
			check(new BlockPos(3, -60, 0).equals(s.corner2()), "corner 2: " + s.corner2());
			check(TRIGGER.equals(s.trigger()), "trigger: " + s.trigger());
			check(blocks(context, new BlockPos(1, -60, -1), new BlockPos(3, -58, -1), Blocks.GLOWSTONE) == 9,
					"the axe breaks nothing");
			context.takeScreenshot("1-selection");

			command(context, world, "gp confirm e2e");
			context.waitFor(mc -> count(mc, LOW, HIGH, Blocks.DIRT) == 9);
			check(gate(world).status() == GateStatus.OK, "gate works");
			world.getServer().runCommand("fill 1 -60 -1 3 -58 -1 minecraft:air");
			stand(context, world, VIEW);
			gateOnly(context, "2-closed");

			power(world, true);
			context.waitFor(mc -> displays(mc) == 9);
			context.waitTicks(12);
			gateOnly(context, "3-opening");
			context.waitFor(mc -> displays(mc) == 0 && count(mc, LOW, HIGH, Blocks.AIR) == 9);
			gateOnly(context, "4-open");

			// through the open gate; afterwards the closed one stops the player
			stand(context, world, "2.5 -60 3.5 180 0");
			context.getInput().holdKeyFor(o -> o.keyUp, 40);
			check(z(context) < -1, "walked through the open gate: z " + z(context));
			power(world, false);
			context.waitFor(mc -> displays(mc) == 9);
			context.waitFor(mc -> displays(mc) == 0 && count(mc, LOW, HIGH, Blocks.DIRT) == 9);
			stand(context, world, "2.5 -60 3.5 180 0");
			context.getInput().holdKeyFor(o -> o.keyUp, 40);
			check(z(context) > 1, "the closed gate stops the player: z " + z(context));
		}

		// the gate survives a restart
		try (TestSingleplayerContext world = save.open()) {
			world.getConnection().waitForChunksRender();
			Gate g = gate(world);
			check(g != null && g.status() == GateStatus.OK && !g.isOpen(), "gate loaded: " + g);
			power(world, true);
			context.waitFor(mc -> count(mc, LOW, HIGH, Blocks.AIR) == 9);
			context.waitFor(mc -> displays(mc) == 0);
			power(world, false);
			context.waitFor(mc -> count(mc, LOW, HIGH, Blocks.DIRT) == 9);
			stand(context, world, VIEW);
			command(context, world, "gp edit e2e");
			context.waitTicks(5);
			context.takeScreenshot("5-edit");
			command(context, world, "gp cancel");
			context.waitFor(mc -> count(mc, LOW, HIGH, Blocks.DIRT) == 9);
			command(context, world, "gp remove e2e");
			context.waitFor(mc -> count(mc, LOW, HIGH, Blocks.AIR) == 9);
			check(gate(world) == null, "gate removed");
		}
	}

	/** A picture without the chat, which covers the bottom row of the gate. */
	private static void gateOnly(ClientGameTestContext context, String name) {
		context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		context.takeScreenshot(name);
	}

	private static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError(what);
	}

	private static Gate gate(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(server -> GatesPlus.get().gates().manager().all().stream()
				.filter(g -> g.name().equals("e2e")).findFirst().orElse(null));
	}

	private static void command(ClientGameTestContext context, TestSingleplayerContext world, String command) {
		context.runOnClient(mc -> mc.player.connection.sendCommand(command));
		settle(context, world);
	}

	/** Looks at the block and left-clicks it with the mouse button. */
	private static void click(ClientGameTestContext context, TestSingleplayerContext world, BlockPos pos) {
		world.getServer().runOnServer(server -> {
			var s = GatesPlus.get().gates().sessions().get(server.getPlayerList().getPlayers().getFirst());
			TestPlayer.allowNextClick(s);
		});
		context.getInput().lookAt(pos);
		context.waitTick();
		context.getInput().pressKey(o -> o.keyAttack);
		settle(context, world);
	}

	private static void settle(ClientGameTestContext context, TestSingleplayerContext world) {
		world.getConnection().waitForServerboundPackets();
		context.waitTicks(2);
		world.getConnection().waitForClientboundPackets();
	}

	private static void stand(ClientGameTestContext context, TestSingleplayerContext world, String where) {
		world.getServer().runCommand("tp @a " + where);
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
	}

	private static void power(TestSingleplayerContext world, boolean on) {
		world.getServer().runCommand("setblock 6 -60 0 minecraft:" + (on ? "redstone_block" : "air"));
	}

	private static double z(ClientGameTestContext context) {
		return context.computeOnClient(mc -> mc.player.getZ());
	}

	private static int blocks(ClientGameTestContext context, BlockPos a, BlockPos b, Block block) {
		return context.computeOnClient(mc -> count(mc, a, b, block));
	}

	/** Blocks as the client sees them. */
	private static int count(Minecraft mc, BlockPos a, BlockPos b, Block block) {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(a, b)) if (mc.level.getBlockState(p).is(block)) n++;
		return n;
	}

	private static int displays(Minecraft mc) {
		int n = 0;
		for (var e : mc.level.entitiesForRendering()) if (e instanceof Display.BlockDisplay) n++;
		return n;
	}
}
