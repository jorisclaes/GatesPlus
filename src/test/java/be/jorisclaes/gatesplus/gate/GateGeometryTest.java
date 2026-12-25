package be.jorisclaes.gatesplus.gate;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import net.minecraft.core.BlockPos;

class GateGeometryTest {
	private static Gate gate(GateDirection dir) {
		Gate g = new Gate(1, UUID.randomUUID(), "o", "g", 0);
		g.setBox(0, 0, 0, 2, 3, 0); // 3 wide (x), 4 high (y), 1 deep
		g.setDirection(dir);
		return g;
	}

	@Test
	void verticalLineStopsAtBlockAndHoldsEverythingBelow() {
		Gate g = gate(GateDirection.VERTICAL);
		BlockPos obstacle = new BlockPos(1, 2, 0);
		Set<BlockPos> held = GateGeometry.heldBack(g, obstacle::equals);
		// column x=1 closes from the top: y=3 is placed, y=2 (the block) and below stay empty
		assertEquals(Set.of(new BlockPos(1, 2, 0), new BlockPos(1, 1, 0), new BlockPos(1, 0, 0)), held);
	}

	@Test
	void horizontalLineClosesFromTheRight() {
		Gate g = gate(GateDirection.HORIZONTAL);
		BlockPos obstacle = new BlockPos(1, 0, 0);
		Set<BlockPos> held = GateGeometry.heldBack(g, obstacle::equals);
		// row y=0 closes from x=2 towards x=0: x=2 placed, x=1 (the block) and x=0 held back
		assertEquals(Set.of(new BlockPos(1, 0, 0), new BlockPos(0, 0, 0)), held);
	}

	@Test
	void inverseDirectionsMirrorTheRows() {
		Gate v = gate(GateDirection.INVERSE_VERTICAL);
		assertEquals(0, GateGeometry.row(v, new BlockPos(0, 3, 0))); // top row opens first
		assertEquals(new BlockPos(1, 3, 0), GateGeometry.onRow(v, new BlockPos(1, 0, 0), 0));
		// closes from the bottom: y=0 is placed, the block at y=1 and everything above is held back
		assertEquals(Set.of(new BlockPos(1, 1, 0), new BlockPos(1, 2, 0), new BlockPos(1, 3, 0)),
				GateGeometry.heldBack(v, new BlockPos(1, 1, 0)::equals));

		Gate h = gate(GateDirection.INVERSE_HORIZONTAL);
		assertEquals(0, GateGeometry.row(h, new BlockPos(2, 0, 0)));
		assertEquals(Set.of(new BlockPos(1, 0, 0), new BlockPos(2, 0, 0)),
				GateGeometry.heldBack(h, new BlockPos(1, 0, 0)::equals));
	}

	@Test
	void directionIdsRoundTrip() {
		for (GateDirection d : GateDirection.values()) assertEquals(d, GateDirection.parse(d.id()));
		assertEquals("inverse-horizontal", GateDirection.INVERSE_HORIZONTAL.id());
	}

	@Test
	void noObstructionHoldsNothing() {
		assertTrue(GateGeometry.heldBack(gate(GateDirection.VERTICAL), p -> false).isEmpty());
	}
}
