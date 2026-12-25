package be.jorisclaes.gatesplus.gate;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** The way a gate opens; closing is always the reverse. */
public enum GateDirection {
	/** Opens from bottom to top. */
	VERTICAL(true, false),
	/** Opens from left to right (towards positive X or Z). */
	HORIZONTAL(false, false),
	/** Opens from top to bottom. */
	INVERSE_VERTICAL(true, true),
	/** Opens from right to left. */
	INVERSE_HORIZONTAL(false, true);

	private final boolean vertical;
	private final boolean inverse;

	GateDirection(boolean vertical, boolean inverse) {
		this.vertical = vertical;
		this.inverse = inverse;
	}

	public boolean vertical() { return vertical; }

	public boolean inverse() { return inverse; }

	/** Name used in commands, the config, language keys and the database, e.g. "inverse-vertical". */
	public String id() {
		return name().toLowerCase(Locale.ROOT).replace('_', '-');
	}

	public static List<String> ids() {
		return Arrays.stream(values()).map(GateDirection::id).toList();
	}

	/** @throws IllegalArgumentException for an unknown direction */
	public static GateDirection parse(String s) {
		return valueOf(s.trim().toUpperCase(Locale.ROOT).replace('-', '_'));
	}
}
