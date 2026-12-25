package be.jorisclaes.gatesplus.gametest;

import static be.jorisclaes.gatesplus.gametest.GateScenario.C1;
import static be.jorisclaes.gatesplus.gametest.GateScenario.C2;
import static be.jorisclaes.gatesplus.gametest.GateScenario.TRIGGER;
import static be.jorisclaes.gatesplus.gametest.GateScenario.gates;
import static be.jorisclaes.gatesplus.gametest.GateScenario.sessions;
import static be.jorisclaes.gatesplus.gametest.GateScenario.withConfig;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import be.jorisclaes.gatesplus.gate.Gate;
import be.jorisclaes.gatesplus.gate.GateStatus;
import be.jorisclaes.gatesplus.marker.MarkerBlocks;
import be.jorisclaes.gatesplus.marker.MarkerLabels;
import be.jorisclaes.gatesplus.session.CreateSession;
import be.jorisclaes.gatesplus.session.CreateSession.Point;
import be.jorisclaes.gatesplus.util.ClientModTip;
import be.jorisclaes.gatesplus.wand.Wand;

/** Selecting with the axe and the markers, and everything a session must clean up again. */
public class SessionManagerGameTest {
	private static final Block ONE = MarkerBlocks.vanillaBlockFor(Point.CORNER1);
	private static final Block TWO = MarkerBlocks.vanillaBlockFor(Point.CORNER2);

	private static int labels(GateScenario t) {
		return t.level.getEntitiesOfClass(Display.TextDisplay.class, t.helper.getBounds(),
				d -> d.entityTags().contains(MarkerLabels.TAG)).size();
	}

	private static void noMarkersLeft(GateScenario t, TestPlayer p) {
		BlockPos far = new BlockPos(7, 7, 7);
		t.equal(0, t.count(BlockPos.ZERO, far, ONE) + t.count(BlockPos.ZERO, far, TWO), "marker blocks in the world");
		t.equal(0, labels(t), "marker labels");
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			t.check(!Wand.isSessionTool(p.getInventory().getItem(i)), "no axe or markers in the inventory");
		}
	}

	/** One undo per tick is allowed; tests undo several points in one tick. */
	private static void undo(TestPlayer p) {
		CreateSession s = sessions().get(p);
		if (s != null) TestPlayer.setField(s, "lastRightClickTick", Integer.MIN_VALUE);
		p.gameMode.useItem(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND);
	}

	private static void holdMarker(TestPlayer p, Point corner) {
		p.hold(i -> MarkerBlocks.cornerOfItem(i) == corner);
	}

	// ------------------------------------------------------------------ the axe

	@GameTest
	public void threeClicksSelectAndUndoGoesBack(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		CreateSession s = t.select(p, C1, C2, null);
		t.equal(t.abs(C1), s.corner1(), "corner 1");
		t.equal(t.abs(C2), s.corner2(), "corner 2");
		helper.assertBlockPresent(ONE, C1);
		helper.assertBlockPresent(TWO, C2);
		t.equal(2, labels(t), "labels");
		t.got(p, "wand.hint_trigger_click");

		t.clickTrigger(p, new BlockPos(3, 6, 3));
		t.got(p, "trigger.not_air");
		t.clickTrigger(p, TRIGGER);
		t.equal(t.abs(TRIGGER), s.trigger(), "trigger");
		t.equal("minecraft:glowstone", s.triggerBlock(), "trigger block");
		BlockPos second = new BlockPos(6, 3, 3);
		helper.setBlock(second, Blocks.STONE);
		t.clickTrigger(p, second);
		t.got(p, "wand.trigger_replaced");

		undo(p);
		t.check(s.trigger() == null && s.hasBox(), "first undo: the trigger");
		undo(p);
		t.check(s.corner2() == null && s.corner1() != null, "second undo: corner 2");
		helper.assertBlockPresent(Blocks.AIR, C2);
		undo(p);
		t.check(s.corner1() == null, "third undo: corner 1");
		undo(p);
		t.got(p, "wand.nothing_to_undo");
		noMarkersLeftInWorld(t);
		p.command("gp cancel");
		t.got(p, "session.cancelled");
		noMarkersLeft(t, p);
		undoWithoutSession(t, p);
		t.succeed();
	}

	private static void noMarkersLeftInWorld(GateScenario t) {
		t.equal(0, t.count(BlockPos.ZERO, new BlockPos(7, 7, 7), ONE) + t.count(BlockPos.ZERO, new BlockPos(7, 7, 7), TWO),
				"marker blocks in the world");
	}

	private static void undoWithoutSession(GateScenario t, TestPlayer p) {
		p.forget();
		sessions().onRightClick(p);
		t.got(p, "wand.no_session");
		p.forget();
		sessions().onLeftClick(p, t.abs(TRIGGER), Direction.UP);
		t.got(p, "wand.no_session");
		p.forget();
		sessions().onTriggerMarkerUsed(p, t.abs(TRIGGER));
		t.got(p, "wand.no_session");
		t.check(!sessions().setTriggerLookedAt(p), "no session, no trigger");
	}

	@GameTest
	public void theTriggerMustBeNearAndOutside(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		CreateSession s = t.select(p, C1, C2, null);
		helper.setBlock(new BlockPos(3, 3, 3), Blocks.GLOWSTONE);
		t.clickTrigger(p, new BlockPos(3, 3, 3));
		t.got(p, "trigger.inside_gate");
		withConfig("limits:\n  max-trigger-distance: 1", () -> t.clickTrigger(p, TRIGGER));
		t.got(p, "trigger.too_far", 1);
		t.check(s.trigger() == null, "no trigger chosen");
		s.setDimension("minecraft:the_nether");
		t.clickTrigger(p, TRIGGER);
		t.got(p, "wand.other_dimension");
		s.setDimension("minecraft:overworld");
		t.succeed();
	}

	@GameTest
	public void clicksWithinTwoTenthsOfASecondCountOnce(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		CreateSession s = t.select(p, C1, C2, null);
		TestPlayer.setField(s, "lastClickMillis", System.currentTimeMillis());
		sessions().onLeftClick(p, t.abs(TRIGGER), Direction.UP);
		t.check(s.trigger() == null, "a repeated click is ignored");
		t.succeed();
	}

	// ------------------------------------------------------------------ the marker blocks

	private static CreateSession withMarkers(GateScenario t, TestPlayer p) {
		t.helper.setBlock(C1.above(), Blocks.GLOWSTONE);
		t.helper.setBlock(C2.below(), Blocks.GLOWSTONE);
		p.command("gp create");
		p.command("gp get markerblock");
		return sessions().get(p);
	}

	@GameTest
	public void placedMarkersSetCornersAndMove(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		p.command("gp get markerblock");
		t.got(p, "get.marker.no_session");
		CreateSession s = withMarkers(t, p);
		holdMarker(p, Point.TRIGGER);
		p.rightClick(t.abs(TRIGGER), Direction.UP);
		t.got(p, "set.trigger.need_corners");
		holdMarker(p, Point.CORNER2);
		p.rightClick(t.abs(C2.below()), Direction.UP);
		t.equal(t.abs(C2), s.corner2(), "corner 2 first");
		holdMarker(p, Point.CORNER1);
		p.rightClick(t.abs(C1.above()), Direction.DOWN);
		t.equal(t.abs(C1), s.corner1(), "corner 1");
		t.got(p, "wand.hint_trigger_marker");
		holdMarker(p, Point.TRIGGER);
		p.rightClick(t.abs(TRIGGER), Direction.UP);
		t.equal(t.abs(TRIGGER), s.trigger(), "trigger");
		t.check(MarkerBlocks.hasItem(p, Point.TRIGGER), "marker 3 is not used up");
		t.check(!MarkerBlocks.hasItem(p, Point.CORNER1), "marker 1 is used up");

		// breaking marker 1: the corner is gone, the item is back
		p.emptyHandSlot();
		p.leftClick(t.abs(C1), Direction.SOUTH);
		t.check(s.corner1() == null && s.corner2() != null, "only corner 1 is gone");
		t.check(s.trigger() == null, "the trigger goes with it");
		t.check(MarkerBlocks.hasItem(p, Point.CORNER1), "marker 1 is back");
		helper.assertBlockPresent(Blocks.AIR, C1);

		// another marker 2 moves it: only one in the world
		p.getInventory().add(MarkerBlocks.create(p, Point.CORNER2));
		helper.setBlock(new BlockPos(5, 1, 3), Blocks.GLOWSTONE);
		holdMarker(p, Point.CORNER2);
		p.rightClick(t.abs(new BlockPos(5, 1, 3)), Direction.UP);
		t.equal(t.abs(new BlockPos(5, 2, 3)), s.corner2(), "moved corner 2");
		helper.assertBlockPresent(Blocks.AIR, C2);
		t.equal(1, labels(t), "labels");
		p.command("gp cancel");
		noMarkersLeft(t, p);
		t.succeed();
	}

	@GameTest
	public void axeOnAMarkerSetsThatCorner(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		withConfig("session:\n  marker-sets-corner: false", () -> {
			CreateSession s = withMarkers(t, p);
			holdMarker(p, Point.CORNER2);
			p.rightClick(t.abs(C2.below()), Direction.UP);
			t.check(s.corner2() == null, "the marker only marks");
			p.hold(Wand::isWand);
			p.leftClick(t.abs(C2), Direction.SOUTH);
			t.equal(t.abs(C2), s.corner2(), "clicked marker 2");
			t.check(s.corner1() == null, "corner 1 is untouched");
			helper.assertBlockPresent(TWO, C2);
			p.command("gp cancel");
		});
		noMarkersLeft(t, p);
		t.succeed();
	}

	@GameTest
	public void markersAsTheOnlyTool(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		withConfig("session:\n  selection-tool: markers", () -> {
			CreateSession s = withMarkers(t, p);
			t.got(p, "create.started_markers");
			t.check(!Wand.has(p), "no axe");
			p.command("gp set trigger");
			t.got(p, "set.trigger.need_corners");
			holdMarker(p, Point.CORNER1);
			p.rightClick(t.abs(C1.above()), Direction.DOWN);
			holdMarker(p, Point.CORNER2);
			p.rightClick(t.abs(C2.below()), Direction.UP);
			t.check(s.hasBox(), "both corners");
			p.standAt(t.abs(new BlockPos(6, 1, 6)));
			p.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(t.abs(new BlockPos(6, 7, 6))));
			p.setXRot(-90);
			withConfig("session:\n  selection-tool: markers", () -> p.command("gp set trigger"));
			t.check(s.trigger() == null || !s.trigger().equals(t.abs(TRIGGER)), "not looking at the trigger");
			p.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(t.abs(TRIGGER)));
			p.command("gp set trigger");
			t.equal(t.abs(TRIGGER), s.trigger(), "the block the player looks at");
		});
		t.succeed();
	}

	// ------------------------------------------------------------------ existing blocks

	@GameTest
	public void theFirstCornerChoosesExistingBlocksOrAir(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		t.fill(C1, C2, Blocks.COBBLESTONE);
		CreateSession s = t.selectExisting(p);
		t.check(s.existing(), "existing blocks");
		t.equal("minecraft:cobblestone", s.block, "block");
		t.equal(t.abs(C1), s.corner1(), "corner 1 is the block itself");
		t.equal(9, t.count(C1, C2, Blocks.COBBLESTONE), "no marker replaces a block");
		p.command("gp set block stone");
		t.got(p, "set.block.existing");
		p.command("gp set indestructible on");
		t.got(p, "set.indestructible.existing");
		undo(p);
		undo(p);
		undo(p);
		t.check(!s.existing(), "back to a new gate");
		t.equal("minecraft:dirt", s.block, "block chosen before");

		p.setShiftKeyDown(true);
		p.leftClick(t.abs(C1), Direction.SOUTH);
		p.setShiftKeyDown(false);
		t.check(!s.existing(), "sneaking selects the air");
		t.equal(t.abs(C1.south()), s.corner1(), "air in front of the block");
		t.succeed();
	}

	@GameTest
	public void markersSelectExistingBlocks(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		t.fill(C1, C2, Blocks.COBBLESTONE);
		p.command("gp create");
		p.command("gp get markerblock");
		CreateSession s = sessions().get(p);
		holdMarker(p, Point.CORNER1);
		p.rightClick(t.abs(C1), Direction.SOUTH);
		holdMarker(p, Point.CORNER2);
		p.rightClick(t.abs(C2), Direction.SOUTH);
		t.check(s.existing() && s.hasBox(), "existing blocks selected");
		t.equal(t.abs(C2), s.corner2(), "corner 2");
		t.check(MarkerBlocks.hasItem(p, Point.CORNER1) && MarkerBlocks.hasItem(p, Point.CORNER2), "markers are not placed");
		t.equal(9, t.count(C1, C2, Blocks.COBBLESTONE), "blocks untouched");
		t.succeed();
	}

	// ------------------------------------------------------------------ edit

	@GameTest
	public void editMarkersGiveTheGateBlocksBack(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		Gate g = t.buildPlain(p);
		p.command("gp edit " + g.name());
		CreateSession s = sessions().get(p);
		t.check(sessions().isEditing(g) && gates().isLocked(g), "gate is locked");
		helper.assertBlockPresent(ONE, C1);
		helper.assertBlockPresent(TWO, C2);
		t.equal(7, t.blocks(g), "gate blocks while editing");
		t.check(gates().verify(t.level, g, t.level.getGameTime(), true), "markers don't break the gate");

		// undo the trigger and corner 2, then click the gate block itself
		p.hold(Wand::isWand);
		undo(p);
		undo(p);
		helper.assertBlockPresent(Blocks.DIRT, C2);
		p.leftClick(t.abs(new BlockPos(4, 3, 3)), Direction.SOUTH);
		t.equal(t.abs(new BlockPos(4, 3, 3)), s.corner2(), "corner on the gate block");
		helper.assertBlockPresent(TWO, new BlockPos(4, 3, 3));

		// a marker item on a gate block
		p.command("gp get markerblock");
		holdMarker(p, Point.CORNER2);
		p.rightClick(t.abs(C2), Direction.SOUTH);
		helper.assertBlockPresent(TWO, C2);
		helper.assertBlockPresent(Blocks.DIRT, new BlockPos(4, 3, 3));
		p.emptyHandSlot();
		p.leftClick(t.abs(C2), Direction.SOUTH);
		helper.assertBlockPresent(Blocks.DIRT, C2);
		t.check(s.corner2() == null, "breaking the marker removes the corner");

		p.command("gp cancel");
		t.state(g, GateStatus.OK, false, 9);
		t.check(!gates().isLocked(g), "gate is unlocked");
		noMarkersLeft(t, p);
		t.equal(0, p.count(Items.DIRT), "nothing given");
		t.succeed();
	}

	@GameTest
	public void cornersOfExistingBlocksAreFixed(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		Gate g = t.adopt(p, Blocks.COBBLESTONE);
		p.command("gp edit " + g.name());
		CreateSession s = sessions().get(p);
		t.equal(9, t.blocks(g), "no markers over the blocks");
		p.command("gp get markerblock");
		holdMarker(p, Point.CORNER1);
		p.rightClick(t.abs(new BlockPos(3, 3, 3)), Direction.SOUTH);
		t.got(p, "edit.box_fixed");
		p.forget();
		p.rightClick(t.abs(TRIGGER), Direction.UP); // in the air next to the gate
		t.got(p, "edit.box_fixed");
		helper.assertBlockPresent(Blocks.AIR, TRIGGER.above());
		t.check(MarkerBlocks.hasItem(p, Point.CORNER1), "the marker comes back");
		p.hold(Wand::isWand);
		undo(p);
		undo(p);
		t.check(s.trigger() == null && s.hasBox(), "only the trigger can be undone");
		p.command("gp cancel");
		t.state(g, GateStatus.OK, false, 9);
		t.succeed();
	}

	// ------------------------------------------------------------------ the end of a session

	@GameTest
	public void timeoutDeathAndLeavingCleanUp(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		CreateSession s = t.select(p, C1, C2, TRIGGER);
		sessions().tickTimeouts(t.level.getServer());
		t.check(sessions().get(p) == s, "an active session stays");
		TestPlayer.setField(s, "lastActivityMillis", 0L);
		sessions().tickTimeouts(t.level.getServer());
		t.check(sessions().get(p) == null, "session timed out");
		t.got(p, "session.timeout", 10);
		noMarkersLeft(t, p);

		t.select(p, C1, C2, TRIGGER);
		p.kill(t.level);
		t.check(sessions().get(p) == null, "session ended by death");
		noMarkersLeft(t, p);

		TestPlayer q = t.survival();
		Gate g = t.buildPlain(q);
		q.command("gp edit " + g.name());
		q.leave();
		t.check(sessions().get(q) == null && !gates().isLocked(g), "session ended by leaving");
		t.state(g, GateStatus.OK, false, 9);
		noMarkersLeft(t, q);
		gates().manager().remove(g);
		t.succeed();
	}

	@GameTest
	public void removingAGateEndsItsEditSession(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival(), admin = t.survival();
		admin.op();
		Gate g = t.buildPlain(p);
		p.command("gp edit " + g.name());
		admin.command("gp remove " + g.id());
		t.check(sessions().get(p) == null, "edit session ended");
		t.got(p, "session.cancelled");
		noMarkersLeft(t, p);
		t.equal(0, t.count(C1, C2, Blocks.DIRT), "gate blocks left");
		t.equal(9, admin.count(Items.DIRT), "blocks for the admin");
		t.succeed();
	}

	// ------------------------------------------------------------------ what a player without the client mod sees

	@GameTest(maxTicks = 60)
	public void fakeBlocksAndOutlinesAreCleanedUp(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		helper.setBlock(new BlockPos(3, 1, 3), Blocks.STONE);
		p.forget();
		t.select(p, C1, C2, TRIGGER);
		int[] outlines = new int[1];
		BlockPos inTheWay = new BlockPos(3, 4, 3);
		// a click is answered with the real block; the fake ones follow a tick later
		helper.startSequence().thenExecuteAfter(2, () -> {
			Map<BlockPos, BlockState> seen = lastSeen(p);
			t.equal(Blocks.STAINED_GLASS.lime(), blockAt(seen, t.abs(new BlockPos(3, 4, 3))), "edge of the gate");
			t.equal(Blocks.DIAMOND_BLOCK, blockAt(seen, t.abs(TRIGGER)), "the trigger");
			t.check(seen.values().stream().anyMatch(b -> b.is(Blocks.STAINED_GLASS.lightBlue())), "frame of the trigger range");
			outlines[0] = fakeEntities(t, p).size();
			t.check(outlines[0] >= 6, "red sides around the trigger range: " + outlines[0]);

			helper.setBlock(inTheWay, Blocks.STONE);
		}).thenExecuteAfter(12, () -> {
			Set<Integer> shown = fakeEntities(t, p);
			t.check(shown.size() > outlines[0], "a block in the way gets an outline");
			t.check(!Blocks.STAINED_GLASS.lime().equals(blockAt(lastSeen(p), t.abs(inTheWay))),
					"a block in the way is never covered with glass");
			p.command("gp cancel");
			Set<Integer> left = fakeEntities(t, p);
			t.equal(Set.of(), left, "fake entities left on the client");
			for (var e : lastSeen(p).entrySet()) {
				t.equal(t.level.getBlockState(e.getKey()), e.getValue(), "block the client sees at " + e.getKey());
			}
			t.succeed();
		});
	}

	// ------------------------------------------------------------------ tip about the client mod

	private static long tips(TestPlayer p) {
		return p.packets(ClientboundSystemChatPacket.class).stream().flatMap(m -> m.content().getSiblings().stream())
				.filter(c -> c.getStyle().getClickEvent() instanceof ClickEvent.OpenUrl url
						&& url.uri().equals(ClientModTip.DOWNLOAD)).count();
	}

	@GameTest
	public void downloadTipOncePerLogin(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		t.equal(0L, tips(p), "tips when joining");
		p.command("gp create");
		t.equal(1L, tips(p), "tips at the first session");
		p.command("gp cancel");
		p.command("gp create");
		t.equal(1L, tips(p), "tips after a second session");
		p.leave();
		TestPlayer again = TestPlayer.join(t.level, t.abs(new BlockPos(1, 2, 6)), GameType.SURVIVAL, p.getGameProfile());
		again.command("gp create");
		long tips = tips(again);
		sessions().end(again, false);
		again.leave();
		t.equal(1L, tips, "tips after logging in again");
		t.succeed();
	}

	@GameTest
	public void downloadTipFollowsConfig(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		withConfig("client-mod:\n  tip: join", () -> {
			TestPlayer p = t.survival();
			t.equal(1L, tips(p), "tips when joining");
			p.command("gp create");
			t.equal(1L, tips(p), "tips after joining and a session");
		});
		withConfig("client-mod:\n  tip: off", () -> {
			TestPlayer p = t.survival();
			p.command("gp create");
			t.equal(0L, tips(p), "tips when turned off");
		});
		t.succeed();
	}

	@GameTest
	public void downloadTipWhenEditing(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		Gate g = t.buildPlain(p);
		ClientModTip.forget(p.getUUID()); // as if the player logged in again
		p.command("gp edit " + g.name());
		t.equal(1L, tips(p), "tips at /gp edit");
		t.succeed();
	}

	private static Block blockAt(Map<BlockPos, BlockState> seen, BlockPos pos) {
		BlockState s = seen.get(pos);
		return s == null ? null : s.getBlock();
	}

	/** Per position the last block the client was told about. */
	private static Map<BlockPos, BlockState> lastSeen(TestPlayer p) {
		Map<BlockPos, BlockState> out = new HashMap<>();
		for (var packet : p.packets(ClientboundBlockUpdatePacket.class)) out.put(packet.getPos(), packet.getBlockState());
		return out;
	}

	/** Block displays the client has that don't exist on the server. */
	private static Set<Integer> fakeEntities(GateScenario t, TestPlayer p) {
		Set<Integer> ids = new HashSet<>();
		for (var packet : p.packets(ClientboundAddEntityPacket.class)) {
			if (packet.getType() == EntityTypes.BLOCK_DISPLAY && t.level.getEntity(packet.getId()) == null) ids.add(packet.getId());
		}
		for (var packet : p.packets(ClientboundRemoveEntitiesPacket.class)) packet.entityIds().forEach((int id) -> ids.remove(id));
		return ids;
	}
}
