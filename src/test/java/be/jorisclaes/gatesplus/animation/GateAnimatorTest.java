package be.jorisclaes.gatesplus.animation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;

import org.joml.Vector3fc;
import org.junit.jupiter.api.Test;

import be.jorisclaes.gatesplus.gate.Gate;
import be.jorisclaes.gatesplus.gate.GateDirection;
import be.jorisclaes.gatesplus.gate.GateGeometry;

class GateAnimatorTest {
	/** Every row that has started must have its moving edge at the same place, at a constant speed. */
	@Test
	void allRowsShareOneMovingEdge() {
		for (GateDirection dir : GateDirection.values()) {
			for (boolean alongX : new boolean[]{true, false}) {
				Gate g = new Gate(1, UUID.randomUUID(), "o", "g", 0);
				g.setBox(0, 0, 0, alongX ? 4 : 0, 3, alongX ? 0 : 4);
				g.setDirection(dir);
				int axis = dir.vertical() ? 1 : alongX ? 0 : 2;
				int rows = GateGeometry.rowCount(g);
				for (int row = 0; row < rows; row++) {
					var end = GateAnimator.collapsed(g, row);
					Vector3fc move = end.translation();
					Vector3fc scale = end.scale();
					assertEquals(0, scale.get(axis), 1e-6);
					// opening: starts at time "row", ends at time "rows" (in row durations)
					for (double t = row; t <= rows; t += 0.25) {
						double p = (t - row) / (rows - row);
						double low = p * move.get(axis);
						double size = 1 - p;
						int cell = dir.inverse() ? rows - 1 - row : row;
						double edge = dir.inverse() ? rows - (cell + low + size) : cell + low;
						assertEquals(t, edge, 0.003, dir + " row " + row + " t " + t);
						// and never outside the gate
						assertTrue(cell + low >= -0.003 && cell + low + size <= rows + 0.003, dir + " row " + row);
					}
				}
			}
		}
	}
}
