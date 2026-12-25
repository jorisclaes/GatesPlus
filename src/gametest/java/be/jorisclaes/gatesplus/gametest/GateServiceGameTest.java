package be.jorisclaes.gatesplus.gametest;

import static be.jorisclaes.gatesplus.gametest.GateScenario.C1;
import static be.jorisclaes.gatesplus.gametest.GateScenario.C2;
import static be.jorisclaes.gatesplus.gametest.GateScenario.CHECK;
import static be.jorisclaes.gatesplus.gametest.GateScenario.TRIGGER;
import static be.jorisclaes.gatesplus.gametest.GateScenario.gates;
import static be.jorisclaes.gatesplus.gametest.GateScenario.sessions;
import static be.jorisclaes.gatesplus.gametest.GateScenario.withConfig;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;

import be.jorisclaes.gatesplus.animation.GateAnimator;
import be.jorisclaes.gatesplus.gate.Gate;
import be.jorisclaes.gatesplus.gate.GateStatus;
import be.jorisclaes.gatesplus.gate.Materials;
import be.jorisclaes.gatesplus.protection.Protection;
import be.jorisclaes.gatesplus.session.CreateSession;

/** The whole life of a gate in a real world: build, redstone, damage, repair, edit, remove. */
public class GateServiceGameTest {

	private static AABB box(Gate g) {
		return new AABB(g.minX(), g.minY(), g.minZ(), g.maxX() + 1, g.maxY() + 1, g.maxZ() + 1);
	}

	private static int displays(GateScenario t, Gate g) {
		return t.level.getEntitiesOfClass(Display.BlockDisplay.class, box(g).inflate(1),
				d -> d.entityTags().contains(GateAnimator.DISPLAY_TAG)).size();
	}

	// ------------------------------------------------------------------ building and paying

	@GameTest
	public void survivalPaysForTheGate(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		p.give(Items.DIRT, 20);
		Gate g = t.build(p);
		t.state(g, GateStatus.OK, false, 9);
		t.equal(11, p.count(Items.DIRT), "dirt left");
		t.equal(9, g.paidCount(), "paid");
		t.equal(0, p.count(Items.WOODEN_AXE), "axes left after confirm");
		t.check(sessions().get(p) == null, "session ended");
		Gate row = t.stored(g);
		t.equal(9, row.placedCount(), "placed count in the database");
		t.equal(g.name(), row.name(), "name in the database");
		t.succeed();
	}

	@GameTest
	public void creativeBuildsFreeAndGetsNothingBack(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.creative();
		Gate g = t.build(p);
		t.state(g, GateStatus.OK, false, 9);
		t.equal(0, g.paidCount(), "paid");
		p.command("gp remove " + g.name());
		t.got(p, "rm.done", g.name(), g.id());
		t.equal(0, p.count(Items.DIRT), "dirt given back");
		t.equal(0, t.count(C1, C2, Blocks.DIRT), "blocks left in the world");
		t.succeed();
	}

	@GameTest(maxTicks = 60)
	public void incompleteGateIgnoresRedstoneUntilRepaired(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		p.give(Items.DIRT, 5);
		Gate g = t.build(p, "animation disabled");
		t.state(g, GateStatus.INCOMPLETE, false, 5);
		t.equal(3, t.count(new BlockPos(2, 2, 3), new BlockPos(4, 2, 3), Blocks.DIRT), "bottom row is built first");
		t.power(true);
		helper.startSequence().thenExecuteAfter(CHECK, () -> {
			t.state(g, GateStatus.INCOMPLETE, false, 5);
			p.command("gp repair " + g.name());
			t.got(p, "repair.no_blocks");
			p.give(Items.DIRT, 1);
			p.command("gp repair " + g.name());
			t.got(p, "repair.partial", g.name(), 6, 9);
			p.give(Items.DIRT, 10);
			p.command("gp repair " + g.name());
			t.got(p, "repair.done", g.name(), 9, 9);
			t.equal(7, p.count(Items.DIRT), "only the missing blocks are taken");
			t.equal(9, g.paidCount(), "paid");
		}).thenExecuteAfter(CHECK, () -> {
			t.state(g, GateStatus.OK, true, 0);
			t.succeed();
		});
	}

	// ------------------------------------------------------------------ redstone

	@GameTest(maxTicks = 60)
	public void powerOpensAndCloses(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		Gate g = t.buildPlain(t.survival());
		t.power(true);
		helper.startSequence().thenExecuteAfter(CHECK, () -> {
			t.state(g, GateStatus.OK, true, 0);
			t.equal(true, t.stored(g).isOpen(), "open in the database");
			t.power(false);
		}).thenExecuteAfter(CHECK, () -> {
			t.state(g, GateStatus.OK, false, 9);
			t.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void invertedGateOpensWithoutPower(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		Gate g = t.buildPlain(t.survival(), "redstone inverted");
		helper.startSequence().thenExecuteAfter(CHECK, () -> {
			t.state(g, GateStatus.OK, true, 0);
			t.power(true);
		}).thenExecuteAfter(CHECK, () -> {
			t.state(g, GateStatus.OK, false, 9);
			t.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void animationClosesFromTopToBottom(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		p.give(Items.DIRT, 9);
		Gate g = t.build(p);
		boolean[] closing = new boolean[1];
		boolean[] sawHalf = new boolean[1];
		helper.onEachTick(() -> {
			if (!closing[0]) return;
			int top = t.count(new BlockPos(2, 4, 3), new BlockPos(4, 4, 3), Blocks.DIRT);
			int middle = t.count(new BlockPos(2, 3, 3), new BlockPos(4, 3, 3), Blocks.DIRT);
			int bottom = t.count(new BlockPos(2, 2, 3), new BlockPos(4, 2, 3), Blocks.DIRT);
			t.check(top >= middle && middle >= bottom, "rows close from top to bottom: " + top + middle + bottom);
			if (top == 3 && bottom == 0) sawHalf[0] = true;
		});
		t.power(true);
		helper.startSequence().thenWaitUntil(() -> {
			t.check(gates().animator().isAnimating(g), "animation runs");
			t.equal(9, displays(t, g), "one display per block");
			t.equal(0, t.blocks(g), "real blocks while opening");
		}).thenWaitUntil(() -> {
			t.check(!gates().animator().isAnimating(g), "animation finished");
			t.equal(0, displays(t, g), "displays left");
		}).thenExecute(() -> {
			t.state(g, GateStatus.OK, true, 0);
			closing[0] = true;
			t.power(false);
		}).thenWaitUntil(() -> {
			t.state(g, GateStatus.OK, false, 9);
			t.equal(0, displays(t, g), "displays left");
		}).thenExecute(() -> {
			t.check(sawHalf[0], "the top row is real before the bottom row");
			t.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void ironBarsConnectAfterClosing(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		Gate g = t.build(t.creative(), "block iron_bars");
		t.power(true);
		helper.startSequence().thenWaitUntil(() -> t.check(g.isOpen() && !gates().animator().isAnimating(g), "open"))
				.thenExecute(() -> t.power(false))
				.thenWaitUntil(() -> t.state(g, GateStatus.OK, false, 9))
				.thenExecute(() -> {
					BlockState s = helper.getBlockState(new BlockPos(3, 3, 3));
					t.check(s.getValue(BlockStateProperties.EAST) && s.getValue(BlockStateProperties.WEST), "bars connect: " + s);
					t.succeed();
				});
	}

	// ------------------------------------------------------------------ the opening

	@GameTest(maxTicks = 80)
	public void closesUpToABlockAndFurtherOnceItIsGone(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		Gate g = t.buildPlain(p);
		BlockPos block = new BlockPos(3, 3, 3);
		t.power(true);
		helper.startSequence().thenExecuteAfter(CHECK, () -> {
			helper.setBlock(block, Blocks.STONE);
			t.power(false);
		}).thenExecuteAfter(CHECK, () -> {
			t.state(g, GateStatus.OK, false, 7);
			helper.assertBlockPresent(Blocks.STONE, block);
			helper.assertBlockPresent(Blocks.AIR, block.below());
			t.got(p, "gate.blocked", g.name());
			gates().verify(t.level, g, t.level.getGameTime(), true);
			t.equal(GateStatus.OK, g.status(), "held back blocks don't count as damage");
			helper.setBlock(block, Blocks.AIR);
		}).thenExecuteAfter(CHECK, () -> {
			t.state(g, GateStatus.OK, false, 9);
			t.succeed();
		});
	}

	@GameTest(maxTicks = 80)
	public void anItemInTheOpeningKeepsTheGateOpen(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		Gate g = t.buildPlain(p);
		ItemEntity[] item = new ItemEntity[1];
		t.power(true);
		helper.startSequence().thenExecuteAfter(CHECK, () -> {
			item[0] = helper.spawnItem(Items.STICK, new BlockPos(3, 3, 3));
			item[0].setNoGravity(true);
			item[0].setDeltaMovement(0, 0, 0);
			item[0].setNeverPickUp();
			t.power(false);
		}).thenExecuteAfter(CHECK, () -> {
			t.state(g, GateStatus.OK, true, 0);
			t.got(p, "gate.wants_to_close", g.name());
			item[0].discard();
		}).thenExecuteAfter(CHECK, () -> {
			t.state(g, GateStatus.OK, false, 9);
			t.succeed();
		});
	}

	@GameTest
	public void mobsInTheOpeningFollowTheConfig(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		Gate g = t.buildPlain(t.survival());
		gates().open(t.level, g);
		LivingEntity pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(3, 2, 3));
		withConfig("redstone:\n  entity-in-gate: suffocate", () ->
				t.check(!gates().entitiesInside(t.level, g), "suffocate: a mob doesn't stop the gate"));
		withConfig("redstone:\n  entity-in-gate: wait", () ->
				t.check(gates().entitiesInside(t.level, g), "wait: a mob stops the gate"));
		withConfig("redstone:\n  entity-in-gate: push", () -> {
			t.check(!gates().entitiesInside(t.level, g), "push: a mob doesn't stop the gate");
			gates().close(t.level, g);
		});
		t.state(g, GateStatus.OK, false, 9);
		t.check(!pig.getBoundingBox().intersects(box(g)), "the pig was pushed out of the gate");
		t.succeed();
	}

	@GameTest
	public void closingFurtherWaitsForMobs(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		Gate g = t.buildPlain(t.survival());
		gates().open(t.level, g);
		helper.setBlock(new BlockPos(3, 3, 3), Blocks.STONE);
		gates().close(t.level, g);
		t.equal(7, t.blocks(g), "blocks held back");
		LivingEntity pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(3, 2, 3));
		helper.setBlock(new BlockPos(3, 3, 3), Blocks.AIR);
		withConfig("redstone:\n  entity-in-gate: wait", () -> gates().extendClosed(t.level, g));
		t.equal(8, t.blocks(g), "only the free position closes");
		pig.discard();
		gates().extendClosed(t.level, g);
		t.equal(9, t.blocks(g), "blocks after the mob left");
		t.succeed();
	}

	// ------------------------------------------------------------------ trigger

	@GameTest(maxTicks = 80)
	public void destroyedTriggerOpensTheGateUntilItIsBack(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		Gate g = t.buildPlain(p);
		helper.setBlock(TRIGGER, Blocks.AIR);
		helper.startSequence().thenExecuteAfter(CHECK, () -> {
			t.state(g, GateStatus.NO_TRIGGER, true, 0);
			t.got(p, "gate.no_trigger", g.name());
			p.command("gp repair " + g.name());
			t.got(p, "repair.need_trigger", g.name());
			helper.setBlock(TRIGGER, Blocks.STONE);
		}).thenExecuteAfter(CHECK * 2, () -> {
			t.state(g, GateStatus.OK, false, 9);
			t.equal("minecraft:stone", g.triggerBlock(), "trigger block");
			t.got(p, "gate.trigger_restored", g.name());
			t.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void incompleteGateComesBackIncompleteWithItsTrigger(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		p.give(Items.DIRT, 4);
		Gate g = t.build(p, "animation disabled");
		p.gameMode.destroyBlock(t.abs(TRIGGER));
		t.state(g, GateStatus.NO_TRIGGER, true, 0);
		p.give(Items.DIRT, 1);
		p.command("gp repair " + g.name());
		t.equal(5, g.placedCount(), "blocks invested while open");
		t.equal(0, t.blocks(g), "blocks in the world while open");
		helper.setBlock(TRIGGER, Blocks.STONE);
		helper.startSequence().thenExecuteAfter(CHECK, () -> {
			t.state(g, GateStatus.INCOMPLETE, false, 5);
			t.succeed();
		});
	}

	// ------------------------------------------------------------------ damage and repair

	@GameTest(maxTicks = 200)
	public void brokenGateStaysUntilTheHoleIsFilledByHand(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		Gate g = t.buildPlain(p, "indestructible off");
		BlockPos hole = new BlockPos(3, 3, 3);
		t.check(p.gameMode.destroyBlock(t.abs(hole)), "a breakable gate can be broken");
		t.state(g, GateStatus.BROKEN, false, 8);
		t.equal(8, g.paidCount(), "paid after losing a block");
		t.got(p, "gate.broken", g.name(), 8, 9);
		t.power(true);
		helper.startSequence().thenExecuteAfter(CHECK, () -> {
			t.state(g, GateStatus.BROKEN, false, 8);
			t.power(false);
			helper.setBlock(hole, Blocks.DIRT);
		}).thenWaitUntil(() -> t.state(g, GateStatus.OK, false, 9)).thenExecute(() -> {
			t.got(p, "repair.done", g.name(), 9, 9);
			t.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void groupHearsOnceThatTheGateBrokeAndAPlacedBlockCountsAtOnce(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival(), member = t.survival(), stranger = t.survival();
		String group = "brk" + t.name();
		BlockPos hole = new BlockPos(3, 3, 3), hole2 = new BlockPos(2, 4, 3);
		Gate[] gate = new Gate[1];
		p.command("gp group create " + group);
		helper.startSequence().thenWaitUntil(() -> t.check(saved(group), "group saved")).thenExecute(() ->
				p.command("gp group add " + group + " " + member.getGameProfile().name())
		).thenWaitUntil(() ->
				t.check(gates().groups().byName(group).contains(member.getUUID()), "member of the group")
		).thenExecute(() -> {
			Gate g = gate[0] = t.buildPlain(p, "indestructible off", "group " + group);
			member.forget();
			stranger.gameMode.destroyBlock(t.abs(hole));
			t.got(p, "gate.broken", g.name(), 8, 9);
			t.got(member, "gate.broken", g.name(), 8, 9);
			t.check(!stranger.gotAny("gate.broken"), "only the owner and the group are told");
			p.forget();
			stranger.gameMode.destroyBlock(t.abs(hole2));
			t.check(!p.gotAny("gate.broken"), "told once per broken gate");

			p.give(Items.DIRT, 2);
			p.hold(s -> s.is(Items.DIRT));
			p.rightClick(t.abs(hole.below()), Direction.UP);
			p.rightClick(t.abs(hole2.below()), Direction.UP);
		}).thenExecuteAfter(3, () -> { // the periodic check takes up to 100 ticks
			t.state(gate[0], GateStatus.OK, false, 9);
			t.got(member, "repair.done", gate[0].name(), 9, 9);
			t.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void blocksThatDisappearedUnnoticedBreakTheGate(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		Gate g = t.buildPlain(t.survival());
		helper.setBlock(new BlockPos(2, 2, 3), Blocks.AIR); // like /setblock: no event
		t.power(true);
		helper.startSequence().thenExecuteAfter(CHECK, () -> {
			t.state(g, GateStatus.BROKEN, false, 8);
			t.succeed();
		});
	}

	@GameTest
	public void repairExplainsWhyItCannot(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		Gate g = t.buildPlain(p, "indestructible off");
		p.command("gp repair " + g.name());
		t.got(p, "repair.not_needed", g.name());
		BlockPos hole = new BlockPos(3, 3, 3), hole2 = new BlockPos(2, 2, 3);
		p.gameMode.destroyBlock(t.abs(hole));
		p.gameMode.destroyBlock(t.abs(hole2));
		helper.setBlock(hole, Blocks.STONE);
		p.give(Items.DIRT, 5);
		p.command("gp repair " + g.name());
		t.got(p, "repair.partial", g.name(), 8, 9);
		p.command("gp repair " + g.name());
		t.got(p, "repair.obstructed", g.name());
		helper.assertBlockPresent(Blocks.STONE, hole);
		p.standAt(t.abs(new BlockPos(60, 2, 3)));
		p.command("gp repair " + g.name());
		t.got(p, "repair.too_far");
		withConfig("repair:\n  command-enabled: false", () -> p.command("gp repair " + g.name()));
		t.got(p, "repair.command_disabled");
		t.equal(8, g.placedCount(), "placed count");
		t.succeed();
	}

	// ------------------------------------------------------------------ protection

	@GameTest(maxTicks = 40)
	public void indestructibleGateSurvivesPlayersPistonsAndExplosions(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		helper.setBlock(TRIGGER, Blocks.OBSIDIAN); // only the gate itself is at stake
		TestPlayer p = t.survival();
		Gate g = t.buildPlain(p);
		t.check(!p.gameMode.destroyBlock(t.abs(new BlockPos(3, 3, 3))), "a player can't break it");
		helper.setBlock(new BlockPos(3, 3, 2), Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.SOUTH));
		helper.setBlock(new BlockPos(3, 3, 1), Blocks.REDSTONE_BLOCK);
		helper.startSequence().thenExecuteAfter(CHECK, () -> {
			t.state(g, GateStatus.OK, false, 9);
			BlockPos at = t.abs(new BlockPos(3, 3, 5));
			t.level.explode(null, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 3f, Level.ExplosionInteraction.TNT);
		}).thenExecuteAfter(2, () -> {
			t.state(g, GateStatus.OK, false, 9);
			t.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void explosionBreaksADestructibleGate(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		helper.setBlock(TRIGGER, Blocks.OBSIDIAN); // only the gate itself is at stake
		Gate g = t.buildPlain(t.survival(), "indestructible off");
		BlockPos at = t.abs(new BlockPos(3, 3, 4));
		t.level.explode(null, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 3f, Level.ExplosionInteraction.TNT);
		// well before the periodic check (100 ticks)
		helper.startSequence().thenWaitUntil(() -> t.equal(GateStatus.BROKEN, g.status(), "status")).thenExecute(() -> {
			int left = t.blocks(g);
			t.check(left < 9, "the explosion took blocks");
			t.equal(left, g.placedCount(), "placed count follows the world");
			t.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void sandStaysAndFireproofGateDoesNotBurn(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.creative();
		Gate g = t.build(p, "block sand", "animation disabled");
		BlockPos block = t.abs(new BlockPos(3, 3, 3));
		t.check(Protection.preventBurn(t.level, block), "fireproof gate doesn't burn");
		g.setFireproof(false);
		t.check(!Protection.preventBurn(t.level, block), "a flammable gate burns");
		helper.startSequence().thenExecuteAfter(CHECK * 2, () -> {
			t.state(g, GateStatus.OK, false, 9);
			t.succeed();
		});
	}

	// ------------------------------------------------------------------ remove and give back

	@GameTest
	public void removeGivesBackOnlyWhatIsStillThere(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		Gate g = t.buildPlain(p, "indestructible off");
		helper.setBlock(new BlockPos(2, 2, 3), Blocks.AIR);
		gates().verify(t.level, g, t.level.getGameTime(), true);
		TestPlayer other = t.survival();
		other.command("gp remove " + g.id());
		t.got(other, "gate.not_found");
		p.standAt(t.abs(new BlockPos(60, 2, 3)));
		p.command("gp remove " + g.name());
		t.got(p, "rm.too_far", g.name(), 32);
		t.check(gates().manager().byId(g.id()) == g, "too far: the gate stays");
		p.standAt(t.abs(new BlockPos(1, 2, 6)));
		p.command("gp remove " + g.name());
		t.equal(8, p.count(Items.DIRT), "dirt given back");
		t.equal(0, t.count(C1, C2, Blocks.DIRT), "blocks left in the world");
		t.check(t.stored(g) == null, "gone from the database");
		t.succeed();
	}

	@GameTest(maxTicks = 80)
	public void manyBlocksComeBackInAChestThatDisappears(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		Gate g = t.buildPlain(p);
		withConfig("materials:\n  chest-threshold: 5", () -> p.command("gp remove " + g.name()));
		t.equal(0, p.count(Items.DIRT), "dirt in the inventory");
		t.got(p, "chest.placed");
		BlockPos chest = findChest(t);
		ChestBlockEntity be = helper.getBlockEntity(chest, ChestBlockEntity.class);
		t.equal(9, be.getItem(0).getCount(), "dirt in the chest");
		helper.startSequence().thenExecuteAfter(25, () -> {
			helper.assertBlockPresent(Blocks.CHEST, chest);
			be.clearContent();
		}).thenExecuteAfter(25, () -> {
			helper.assertBlockPresent(Blocks.AIR, chest);
			t.succeed();
		});
	}

	private static BlockPos findChest(GateScenario t) {
		for (BlockPos pos : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(7, 7, 7))) {
			if (t.helper.getBlockState(pos).is(Blocks.CHEST)) return pos.immutable();
		}
		throw t.helper.assertionException("no chest in the test area");
	}

	@GameTest
	public void keptBlocksAreCollectedWithClaim(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		Gate g = t.buildPlain(p);
		var chests = gates().returnChests();
		t.equal(9, gates().remove(g, Materials.Recipient.offlineOwner(g), true), "blocks given");
		t.equal(9, chests.pendingCount(p.getUUID()), "blocks waiting");
		p.command("gp claim");
		t.got(p, "claim.done", 9);
		t.equal(9, helper.getBlockEntity(findChest(t), ChestBlockEntity.class).getItem(0).getCount(), "dirt in the chest");
		p.command("gp claim");
		t.got(p, "claim.none");

		// blocks of another dimension don't move to this one
		Materials.giveBack(new Materials.Recipient(p.getUUID(), null, null, null, "minecraft:the_nether", false), Blocks.DIRT, 7);
		p.command("gp claim");
		t.got(p, "claim.other_dimension", 7, "minecraft:the_nether");
		t.equal(7, chests.pendingCount(p.getUUID()), "blocks still waiting");
		t.succeed();
	}

	@GameTest
	public void adminGivesTheBlocksToAPlayer(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer owner = t.survival(), admin = t.survival(), receiver = t.survival();
		Gate g = t.buildPlain(owner);
		admin.op();
		admin.command("gp remove " + g.id() + " nobody_here");
		t.got(admin, "rm.player_not_found", "nobody_here");
		admin.command("gp remove " + g.id() + " " + receiver.getGameProfile().name());
		t.equal(9, receiver.count(Items.DIRT), "dirt for the receiver");
		t.equal(0, owner.count(Items.DIRT) + admin.count(Items.DIRT), "dirt for the others");
		t.got(receiver, "rm.received", 9, g.name());
		t.succeed();
	}

	// ------------------------------------------------------------------ confirm refuses

	private static void refused(GateScenario t, TestPlayer p, String command, String key, Object... args) {
		p.forget();
		int before = gates().manager().ownedBy(p.getUUID()).size();
		p.command(command);
		t.got(p, key, args);
		t.equal(before, gates().manager().ownedBy(p.getUUID()).size(), "gates after a refused confirm (" + key + ")");
	}

	@GameTest
	public void confirmRefusesAnInvalidSelection(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.creative();
		String ok = "gp confirm " + t.name();
		refused(t, p, ok, "session.none");
		CreateSession s = t.select(p, C1, C2, null);
		refused(t, p, ok, "confirm.no_trigger");
		t.clickTrigger(p, TRIGGER);
		refused(t, p, "gp confirm", "confirm.need_name");
		refused(t, p, "gp confirm 123", "confirm.bad_name", "123");
		s.block = "minecraft:bedrock";
		refused(t, p, ok, "set.block.not_allowed", "minecraft:bedrock");
		s.block = "minecraft:dirt";
		s.setDimension("minecraft:the_nether");
		refused(t, p, ok, "confirm.wrong_dimension");
		s.setDimension("minecraft:overworld");
		s.groupId = 987654;
		refused(t, p, ok, "set.group.not_member");
		s.groupId = null;
		withConfig("limits:\n  max-width: 2", () -> refused(t, p, ok, "confirm.too_big_dims", 3, 3, 1, 2, 16, 4));
		withConfig("limits:\n  max-gate-blocks: 8", () -> refused(t, p, ok, "confirm.too_big", 9, 8));
		withConfig("limits:\n  max-trigger-distance: 1", () -> refused(t, p, ok, "trigger.too_far", 1));

		helper.setBlock(new BlockPos(3, 3, 3), Blocks.STONE);
		refused(t, p, ok, "confirm.not_air", 1);
		helper.assertBlockPresent(Blocks.STONE, new BlockPos(3, 3, 3));
		helper.setBlock(new BlockPos(3, 3, 3), Blocks.AIR);
		s.clickTrigger(t.abs(new BlockPos(3, 3, 3)), "minecraft:stone");
		refused(t, p, ok, "trigger.inside_gate");
		s.clickTrigger(t.abs(new BlockPos(6, 4, 3)), "minecraft:stone");
		refused(t, p, ok, "trigger.is_air");
		s.clickTrigger(t.abs(TRIGGER), "minecraft:glowstone");
		p.command(ok);
		t.state(t.gate(p, t.name()), GateStatus.OK, false, 9);
		t.succeed();
	}

	@GameTest
	public void confirmRefusesConflictsWithAnotherGate(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.creative();
		Gate first = t.build(p, "animation disabled");
		BlockPos trigger2 = new BlockPos(6, 3, 5);
		helper.setBlock(trigger2, Blocks.GLOWSTONE);
		BlockPos b1 = new BlockPos(2, 4, 5), b2 = new BlockPos(4, 2, 5);

		CreateSession s = t.select(p, b1, b2, trigger2);
		refused(t, p, "gp confirm " + first.name(), "confirm.name_taken", first.name());
		withConfig("limits:\n  max-gates-per-player: 1", () -> refused(t, p, "gp confirm b", "create.max_gates", 1));
		s.clickTrigger(t.abs(TRIGGER), "minecraft:glowstone");
		refused(t, p, "gp confirm b", "trigger.taken", first.name());
		s.clickTrigger(t.abs(new BlockPos(3, 3, 3)), "minecraft:dirt");
		refused(t, p, "gp confirm b", "trigger.inside_other");
		t.select(p, new BlockPos(3, 4, 3), new BlockPos(3, 3, 5), trigger2);
		refused(t, p, "gp confirm b", "confirm.overlap", first.name());
		t.select(p, new BlockPos(6, 4, 3), new BlockPos(6, 2, 3), trigger2);
		refused(t, p, "gp confirm b", "confirm.overlap_trigger", first.name());
		t.state(first, GateStatus.OK, false, 9);
		t.succeed();
	}

	// ------------------------------------------------------------------ edit

	private static CreateSession edit(GateScenario t, TestPlayer p, Gate g) {
		p.forget();
		p.command("gp edit " + g.name());
		CreateSession s = sessions().get(p);
		t.check(s != null && s.gateId() == g.id(), "edit session started: " + p.messages());
		return s;
	}

	@GameTest
	public void editChangesSizeAndSettlesTheDifference(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		Gate g = t.buildPlain(p);
		int id = g.id();
		p.give(Items.DIRT, 5);
		edit(t, p, g).setCorner(CreateSession.Point.CORNER2, t.abs(new BlockPos(5, 2, 3)));
		p.command("gp confirm bigger" + id);
		t.got(p, "confirm.updated", "bigger" + id, id);
		t.state(g, GateStatus.OK, false, 12);
		t.equal(2, p.count(Items.DIRT), "dirt left after growing");

		edit(t, p, g).setCorner(CreateSession.Point.CORNER2, t.abs(new BlockPos(3, 2, 3)));
		p.command("gp confirm");
		t.state(g, GateStatus.OK, false, 6);
		t.equal(8, p.count(Items.DIRT), "dirt after shrinking");
		t.equal(6, t.count(new BlockPos(0, 1, 3), new BlockPos(5, 5, 3), Blocks.DIRT), "no old blocks left");
		t.equal("bigger" + id, t.stored(g).name(), "name in the database");
		t.check(!gates().isLocked(g), "gate is unlocked after the edit");
		t.succeed();
	}

	@GameTest
	public void editChangesTheBlock(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		Gate g = t.buildPlain(p);
		p.give(Items.STONE, 4);
		edit(t, p, g);
		p.command("gp set block stone");
		p.command("gp confirm");
		t.equal(9, p.count(Items.DIRT), "the old blocks come back");
		t.equal(0, p.count(Items.STONE), "stone left");
		t.state(g, GateStatus.INCOMPLETE, false, 4);
		t.got(p, "gate.incomplete", g.name(), 4, 9);
		t.equal(0, t.count(C1, C2, Blocks.DIRT), "old blocks in the world");
		t.succeed();
	}

	@GameTest
	public void editRefusesFromTooFarAndWhenTheGateIsGone(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival(), other = t.survival();
		Gate g = t.buildPlain(p);
		CreateSession s = edit(t, p, g);
		p.standAt(t.abs(new BlockPos(60, 2, 3)));
		refused(t, p, "gp confirm", "edit.too_far", g.name(), 32);
		p.standAt(t.abs(new BlockPos(1, 2, 6)));
		other.op();
		other.command("gp edit " + g.id());
		t.got(other, "edit.in_use", g.name());
		gates().manager().remove(g);
		t.check(!gates().confirm(p, s, null), "confirm fails");
		t.got(p, "edit.gone");
		gates().manager().add(g);
		t.succeed();
	}

	@GameTest(maxTicks = 40)
	public void editGivesANewTriggerToAGateWithoutOne(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		Gate g = t.buildPlain(p);
		p.gameMode.destroyBlock(t.abs(TRIGGER));
		t.state(g, GateStatus.NO_TRIGGER, true, 0);
		BlockPos next = new BlockPos(6, 4, 3);
		helper.setBlock(next, Blocks.GLOWSTONE);
		edit(t, p, g);
		p.hold(be.jorisclaes.gatesplus.wand.Wand::isWand);
		t.clickTrigger(p, next);
		p.command("gp confirm");
		helper.startSequence().thenExecuteAfter(CHECK, () -> {
			t.state(g, GateStatus.OK, false, 9);
			t.check(g.isTrigger(t.abs(next).getX(), t.abs(next).getY(), t.abs(next).getZ()), "new trigger");
			t.succeed();
		});
	}

	// ------------------------------------------------------------------ gates of existing blocks

	@GameTest(maxTicks = 80)
	public void existingBlocksStayInTheWorld(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		Gate g = t.adopt(p, Blocks.COBBLESTONE);
		t.state(g, GateStatus.OK, false, 9);
		t.check(g.existingBlocks() && !g.indestructible(), "existing blocks, breakable");
		t.equal(0, g.paidCount(), "paid");
		t.power(true);
		helper.startSequence().thenExecuteAfter(CHECK, () -> {
			t.state(g, GateStatus.OK, true, 0);
			helper.setBlock(new BlockPos(3, 3, 3), Blocks.STONE);
			p.command("gp remove " + g.name());
			t.got(p, "rm.blocked", g.name());
			t.check(gates().manager().byId(g.id()) == g, "the gate stays when a block can't return");
			helper.setBlock(new BlockPos(3, 3, 3), Blocks.AIR);
			p.command("gp remove " + g.name());
			t.got(p, "rm.done_existing", g.name(), g.id());
			t.equal(9, t.count(C1, C2, Blocks.COBBLESTONE), "blocks back in the world");
			t.equal(0, p.count(Items.COBBLESTONE), "no items, otherwise blocks are duplicated");
			t.succeed();
		});
	}

	@GameTest
	public void adminRemovesAnObstructedGateOfExistingBlocks(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival(), admin = t.survival();
		admin.op();
		Gate g = t.adopt(p, Blocks.COBBLESTONE);
		gates().open(t.level, g);
		helper.setBlock(new BlockPos(3, 3, 3), Blocks.STONE);
		admin.command("gp remove " + g.id());
		t.equal(8, t.count(C1, C2, Blocks.COBBLESTONE), "blocks back in the world");
		t.equal(1, admin.count(Items.COBBLESTONE), "the block without a place");
		t.succeed();
	}

	@GameTest
	public void existingBlocksKeepTheirDirection(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		BlockState log = Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
		for (BlockPos pos : BlockPos.betweenClosed(C1, C2)) helper.setBlock(pos.immutable(), log);
		t.selectExisting(p);
		p.command("gp set animation disabled");
		p.command("gp confirm " + t.name());
		Gate g = t.gate(p, t.name());
		gates().open(t.level, g);
		t.state(g, GateStatus.OK, true, 0);
		gates().close(t.level, g);
		for (BlockPos pos : BlockPos.betweenClosed(C1, C2)) helper.assertBlockState(pos.immutable(), log);
		t.succeed();
	}

	@GameTest
	public void existingBlocksMustBeTheSameAndBreakable(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		t.fill(C1, C2, Blocks.COBBLESTONE);
		helper.setBlock(new BlockPos(3, 3, 3), Blocks.STONE);
		t.selectExisting(p);
		refused(t, p, "gp confirm " + t.name(), "confirm.not_same", 1);
		helper.setBlock(new BlockPos(3, 3, 3), Blocks.COBBLESTONE);
		p.command("gp cancel");
		TestPlayer visitor = t.player(GameType.ADVENTURE);
		t.selectExisting(visitor);
		refused(t, visitor, "gp confirm " + t.name(), "confirm.protected");
		t.succeed();
	}

	@GameTest
	public void editingExistingBlocksPaysForNewOnes(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.survival();
		Gate g = t.adopt(p, Blocks.COBBLESTONE);
		CreateSession s = edit(t, p, g);
		BlockPos corner = s.corner2();
		s.setCorner(CreateSession.Point.CORNER2, t.abs(new BlockPos(5, 2, 3)));
		refused(t, p, "gp confirm", "edit.box_fixed");
		s.setCorner(CreateSession.Point.CORNER2, corner);
		p.give(Items.STONE, 9);
		p.command("gp set block stone");
		withConfig("materials:\n  require-blocks: false", () -> p.command("gp confirm"));
		t.state(g, GateStatus.OK, false, 9);
		t.equal(0, p.count(Items.STONE), "stone is paid, also with require-blocks off");
		t.equal(9, p.count(Items.COBBLESTONE), "the old blocks come back");
		t.check(g.existingBlocks() && g.paidCount() == 0, "still a gate of existing blocks");
		t.succeed();
	}

	// ------------------------------------------------------------------ names and groups

	@GameTest(maxTicks = 200)
	public void groupGatesAreFoundAndBecomePersonalAgain(GameTestHelper helper) {
		GateScenario t = new GateScenario(helper);
		TestPlayer p = t.creative(), member = t.creative(), stranger = t.creative();
		String a = "a" + t.name(), b = "b" + t.name();
		p.command("gp group create " + a);
		p.command("gp group create " + b);
		Gate[] g = new Gate[2];
		helper.startSequence().thenWaitUntil(() ->
				t.check(saved(a) && saved(b), "groups saved"))
				.thenExecute(() -> {
					p.command("gp group add " + a + " " + member.getGameProfile().name());
					p.command("gp group add " + b + " " + member.getGameProfile().name());
					helper.setBlock(new BlockPos(6, 2, 5), Blocks.GLOWSTONE);
					g[0] = groupGate(t, p, a, 3);
					g[1] = groupGate(t, p, b, 5);
				}).thenWaitUntil(() -> {
					t.check(gates().groups().byName(a).contains(member.getUUID()), "member of " + a);
					t.check(gates().groups().byName(b).contains(member.getUUID()), "member of " + b);
				}).thenExecute(() -> {
					t.check(gates().resolve(member, "same", false) == null, "two gates with that name");
					t.got(member, "gate.ambiguous");
					t.check(gates().resolve(member, a + ":same", false) == g[0], "group:name");
					t.check(gates().resolve(member, "" + g[1].id(), false) == g[1], "id");
					t.check(gates().resolve(stranger, "" + g[1].id(), false) == null, "a stranger can't see it");
					t.check(gates().resolve(stranger, a + ":same", false) == null, "a stranger can't see it by name");
					t.check(gates().resolve(stranger, "" + g[1].id(), true) == g[1], "an admin can");
					t.check(gates().resolve(member, "nothing", false) == null, "unknown name");
					t.got(member, "gate.not_found", "nothing");
					member.command("gp remove " + a + ":same");
					member.command("gp remove " + g[0].id());
					t.got(member, "rm.not_owner", "same");

					gates().notifyGate(g[0], "gate.blocked", "same");
					t.got(member, "gate.blocked", "same");
					t.check(!stranger.gotAny("gate.blocked"), "strangers get no messages");

					gates().detachGroup(gates().groups().byName(a));
					gates().detachGroup(gates().groups().byName(b));
					t.equal("same", g[0].name(), "first name");
					t.equal("same-2", g[1].name(), "second name gets a number");
					t.check(gates().resolve(p, "same-2", false) == g[1], "found as a personal gate");
					t.succeed();
				});
	}

	/** A new group has id 0 until it is in the database. */
	private static boolean saved(String group) {
		var g = gates().groups().byName(group);
		return g != null && g.id() != 0;
	}

	private static Gate groupGate(GateScenario t, TestPlayer p, String group, int z) {
		t.select(p, new BlockPos(2, 3, z), new BlockPos(3, 2, z), new BlockPos(6, 2, z));
		p.command("gp set group " + group);
		p.command("gp confirm same");
		Gate g = gates().manager().byName(Gate.scopeKey(null, gates().groups().byName(group).id()), "same");
		t.check(g != null, "group gate built: " + p.messages());
		return g;
	}
}
