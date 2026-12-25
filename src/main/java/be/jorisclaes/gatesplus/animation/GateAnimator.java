package be.jorisclaes.gatesplus.animation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.math.Transformation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;

import be.jorisclaes.gatesplus.gate.Gate;
import be.jorisclaes.gatesplus.gate.GateGeometry;
import be.jorisclaes.gatesplus.mixin.BlockDisplayAccessor;
import be.jorisclaes.gatesplus.mixin.DisplayAccessor;

/**
 * Smooth gate animation with vanilla block-display entities, row by row: the edge of the gate moves
 * at a constant speed and a row only starts to move when the previous one is out of the way.
 *
 * The client gets the whole movement at once and plays it on its own clock, so late packets or slow
 * server ticks can't cause pauses between rows. Every row is one interpolation:
 * - opening: the real blocks become air; row i waits i row times (interpolation delay) and then
 *   shrinks to the far side of the whole gate (vertical: the top). All rows that have started share
 *   the same moving edge, and a row that is done stays hidden behind the next ones;
 * - closing: the exact reverse. All rows start together at the far side; the last-to-open row is in
 *   its place first, the others slide on behind it. A bit slower than opening; each row becomes real
 *   blocks as soon as it is done.
 * So the server only cleans up (or places blocks) behind the moving edge, and its timing is never
 * visible. The inverse directions mirror this (vertical: opens top row first, retracting downwards).
 */
public final class GateAnimator {
	public static final String DISPLAY_TAG = "gatesplus_anim";
	/**
	 * Ticks between spawning the displays and starting the movement. When both arrive within one
	 * client tick, the client skips the movement and shows the end state, so leave some room.
	 */
	private static final int LEAD_TICKS = 3;
	/**
	 * Extra ticks a finished row keeps its display before it is swapped for the real block (closing)
	 * or removed (opening): the client runs a little behind the server.
	 */
	private static final int SETTLE_TICKS = 2;
	/**
	 * Closing: ticks a finished row keeps its display on top of the freshly placed real block. The
	 * client needs a frame or two to rebuild the chunk mesh; removing the display in the same tick
	 * leaves a short hole (flicker).
	 */
	private static final int OVERLAP_TICKS = 3;
	/**
	 * How much thinner (per side) a row gets towards the far side, so rows that are behind each other
	 * don't z-fight. Only across the gate, otherwise there would be gaps between neighbouring blocks.
	 */
	private static final float INSET = 0.01f;
	/** The flat end state lies just inside the block next to the gate instead of on its surface. */
	private static final float SINK = 0.002f;

	/** Places the real blocks of one finished closing row. */
	public interface RowPlacer {
		void placeRow(ServerLevel level, Gate gate, List<BlockPos> positions);
	}

	private static final class Row {
		/** Row index in opening order, see {@link GateGeometry#row}. */
		final int index;
		final List<Display.BlockDisplay> displays = new ArrayList<>();
		final List<BlockPos> positions = new ArrayList<>();

		Row(int index) {
			this.index = index;
		}
	}

	private static final class Animation {
		final Gate gate;
		final ServerLevel level;
		final boolean opening;
		final Map<BlockPos, BlockState> states;
		/** Rows in animation order. */
		final List<Row> rows = new ArrayList<>();
		/** Tick on which the movement starts. */
		final long startTick;
		/** Ticks the moving edge needs for one row. */
		final int rowDuration;
		boolean started;
		int nextToFinish;

		Animation(Gate gate, ServerLevel level, boolean opening, Map<BlockPos, BlockState> states, long startTick, int rowDuration) {
			this.gate = gate;
			this.level = level;
			this.opening = opening;
			this.states = states;
			this.startTick = startTick;
			this.rowDuration = rowDuration;
		}

		/** Tick on which the moving edge has passed the i-th row (in animation order). */
		long rowEnd(int i) {
			return startTick + (long) (i + 1) * rowDuration;
		}
	}

	private final Map<Integer, Animation> running = new HashMap<>();
	/** Displays of finished closing rows, removed at the given tick (see {@link #OVERLAP_TICKS}). */
	private record Lingering(int gateId, Display.BlockDisplay display, long removeAt) {}
	private final List<Lingering> lingering = new ArrayList<>();
	private long lastTick;
	/** Displays spawned by running animations; any other tagged display is a leftover and removed. */
	private final Set<UUID> ownDisplays = new HashSet<>();
	private final RowPlacer placer;

	public GateAnimator(RowPlacer placer) {
		this.placer = placer;
	}

	public boolean isOwnDisplay(Entity entity) {
		return ownDisplays.contains(entity.getUUID());
	}

	public boolean isAnimating(Gate gate) {
		return running.containsKey(gate.id());
	}

	public int runningCount() {
		return running.size();
	}

	public int displayCount() {
		int n = 0;
		for (Animation a : running.values()) for (Row r : a.rows) n += r.displays.size();
		return n + lingering.size();
	}

	/** Ticks the edge needs per row: the gate's animation time spread over its rows (min. 2). */
	public static int rowTicks(Gate gate) {
		int rows = GateGeometry.rowCount(gate);
		return Math.max(2, Math.round((float) Math.max(2, gate.animationTicks()) / rows));
	}

	/** Closing rows take 1.5x as long as opening rows. */
	public static int closingRowDuration(Gate gate) {
		return Math.max(3, Math.round(rowTicks(gate) * 1.5f));
	}

	/**
	 * Starts an animation. The caller has already removed the real blocks when opening.
	 * @param states the block state to show at each position; positions that are not in it get no
	 *               display (kept empty because of a block in the opening)
	 */
	public void start(ServerLevel level, Gate gate, Map<BlockPos, BlockState> states, boolean opening, long now) {
		cancel(gate);
		int rowCount = GateGeometry.rowCount(gate);
		int duration = opening ? rowTicks(gate) : closingRowDuration(gate);
		Animation anim = new Animation(gate, level, opening, states, now + LEAD_TICKS, duration);
		for (int i = 0; i < rowCount; i++) anim.rows.add(new Row(opening ? i : rowCount - 1 - i));
		for (BlockPos pos : GateGeometry.positions(gate)) {
			if (!states.containsKey(pos)) continue;
			int row = GateGeometry.row(gate, pos);
			// opening: first row first; closing: last row first (vertical: top row first, going down; see GateGeometry.row)
			anim.rows.get(opening ? row : rowCount - 1 - row).positions.add(pos);
		}
		int gateLight = brightestSide(level, GateGeometry.positions(gate));
		for (Row r : anim.rows) spawnRow(anim, r, opening ? full() : collapsed(gate, r.index), gateLight);
		running.put(gate.id(), anim);
	}

	private void spawnRow(Animation a, Row row, Transformation startState, int gateLight) {
		for (BlockPos pos : row.positions) {
			Display.BlockDisplay display = EntityTypes.BLOCK_DISPLAY.create(a.level, EntitySpawnReason.TRIGGERED);
			if (display == null) continue;
			display.setPos(pos.getX(), pos.getY(), pos.getZ());
			display.addTag(DISPLAY_TAG);
			((BlockDisplayAccessor) display).gatesplus$setBlockState(a.states.get(pos));
			((DisplayAccessor) display).gatesplus$setViewRange(1.5f);
			((DisplayAccessor) display).gatesplus$setTransformation(startState);
			// Fix the light at what a real block here gets on its sides, otherwise the display changes
			// brightness when the real blocks around it come and go.
			int light = brightestSide(a.level, List.of(pos));
			((DisplayAccessor) display).gatesplus$setBrightnessOverride(Brightness.unpack(light == 0 ? gateLight : light));
			ownDisplays.add(display.getUUID());
			a.level.addFreshEntity(display);
			row.displays.add(display);
		}
	}

	public void tick(long now) {
		lastTick = now;
		lingering.removeIf(l -> {
			if (now < l.removeAt()) return false;
			discard(l.display());
			return true;
		});
		Iterator<Animation> it = running.values().iterator();
		while (it.hasNext()) {
			Animation a = it.next();
			if (!a.started && now >= a.startTick) {
				a.started = true;
				startRows(a);
			}
			while (a.nextToFinish < a.rows.size() && now >= a.rowEnd(a.nextToFinish) + SETTLE_TICKS) {
				finishRow(a, a.rows.get(a.nextToFinish));
				a.nextToFinish++;
			}
			if (a.nextToFinish >= a.rows.size()) it.remove();
		}
	}

	/** Sends every row its complete movement; all in one tick, so the rows stay in step on the client. */
	private static void startRows(Animation a) {
		int rowCount = a.rows.size();
		for (int i = 0; i < rowCount; i++) {
			Row row = a.rows.get(i);
			// opening: wait for the rows before it, then move along to the far side of the gate;
			// closing: move from the far side to its own place
			int delay = a.opening ? i * a.rowDuration : 0;
			int duration = (a.opening ? rowCount - i : i + 1) * a.rowDuration;
			Transformation target = a.opening ? collapsed(a.gate, row.index) : covering();
			for (Display.BlockDisplay display : row.displays) {
				DisplayAccessor d = (DisplayAccessor) display;
				d.gatesplus$setInterpolationDelay(delay);
				d.gatesplus$setInterpolationDuration(duration);
				d.gatesplus$setTransformation(target);
			}
		}
	}

	/** Highest block and sky light next to the given positions. */
	private static int brightestSide(ServerLevel level, List<BlockPos> positions) {
		int block = 0;
		int sky = 0;
		for (BlockPos pos : positions) {
			for (Direction side : Direction.values()) {
				BlockPos p = pos.relative(side);
				block = Math.max(block, level.getBrightness(LightLayer.BLOCK, p));
				sky = Math.max(sky, level.getBrightness(LightLayer.SKY, p));
			}
		}
		return new Brightness(block, sky).pack();
	}

	private void finishRow(Animation a, Row row) {
		if (a.opening) {
			for (Display.BlockDisplay d : row.displays) discard(d);
		} else {
			placer.placeRow(a.level, a.gate, row.positions);
			for (Display.BlockDisplay d : row.displays) lingering.add(new Lingering(a.gate.id(), d, lastTick + OVERLAP_TICKS));
		}
		row.displays.clear();
	}

	private void discard(Display.BlockDisplay d) {
		ownDisplays.remove(d.getUUID());
		d.discard();
	}

	/** Stops an animation immediately and puts the gate in its final state. */
	public void cancel(Gate gate) {
		Animation a = running.remove(gate.id());
		if (a != null) {
			for (int i = a.nextToFinish; i < a.rows.size(); i++) finishRow(a, a.rows.get(i));
		}
		// no overlap displays may hang over a gate that opens again or is removed
		lingering.removeIf(l -> {
			if (l.gateId() != gate.id()) return false;
			discard(l.display());
			return true;
		});
	}

	public void cancelAll() {
		for (Animation a : new ArrayList<>(running.values())) cancel(a.gate);
		for (Lingering l : lingering) discard(l.display());
		lingering.clear();
	}

	private static Transformation full() {
		return new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(1, 1, 1), new Quaternionf());
	}

	/**
	 * Closing end state: a hair larger than a block, so the display cleanly covers the real block
	 * during {@link #OVERLAP_TICKS} instead of z-fighting with it.
	 */
	private static Transformation covering() {
		return new Transformation(new Vector3f(-0.001f, -0.001f, -0.001f), new Quaternionf(),
				new Vector3f(1.002f, 1.002f, 1.002f), new Quaternionf());
	}

	/**
	 * A block of the given row squashed flat against the far side of the whole gate (where the gate
	 * retracts to: top or "right"; inverse: bottom or "left").
	 */
	static Transformation collapsed(Gate gate, int row) {
		int rowsToSide = GateGeometry.rowCount(gate) - row; // this row included
		float side = gate.direction().inverse() ? 1 - rowsToSide - SINK : rowsToSide + SINK;
		int axis = gate.direction().vertical() ? 1 : GateGeometry.alongX(gate) ? 0 : 2;
		int[] size = {gate.sizeX(), gate.sizeY(), gate.sizeZ()};
		int a = (axis + 1) % 3;
		int b = (axis + 2) % 3;
		int thin = size[a] <= size[b] ? a : b;
		Vector3f move = new Vector3f();
		Vector3f scale = new Vector3f(1, 1, 1);
		for (int c : new int[]{a, b}) {
			if (c != thin && size[c] > 1) continue;
			move.setComponent(c, INSET);
			scale.setComponent(c, 1 - 2 * INSET);
		}
		move.setComponent(axis, side);
		scale.setComponent(axis, 0);
		return new Transformation(move, new Quaternionf(), scale, new Quaternionf());
	}
}
