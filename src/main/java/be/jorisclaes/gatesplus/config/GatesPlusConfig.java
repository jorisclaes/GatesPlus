package be.jorisclaes.gatesplus.config;

import java.util.List;

import be.jorisclaes.gatesplus.gate.GateDirection;

/**
 * Immutable snapshot of config.yml. A reload produces a new instance.
 */
public record GatesPlusConfig(
		String language,
		Storage storage,
		Limits limits,
		List<String> allowedBlocks,
		List<String> nonFullBlockWhitelist,
		Session session,
		ClientMod clientMod,
		Defaults defaults,
		Animation animation,
		Redstone redstone,
		Protection protection,
		Materials materials,
		Repair repair,
		ExistingBlocks existingBlocks,
		Remove remove,
		Edit edit) {

	public enum StorageType { SQLITE, MYSQL }

	public record Storage(StorageType type, String sqliteFile, Mysql mysql) {}

	public record Mysql(String host, int port, String database, String user, String password, int poolSize) {}

	public record Limits(int maxGatesPerPlayer, int maxGateBlocks, int maxWidth, int maxHeight, int maxDepth,
			int maxTriggerDistance, int maxGroupsPerPlayer, int maxMembersPerGroup, int maxConcurrentAnimations) {}

	/**
	 * @param customMarkerBlocks own marker blocks (every player needs the client mod); false = vanilla
	 *                           blocks with a floating label, so vanilla clients can join. Needs a restart.
	 */
	public record Session(int timeoutMinutes, boolean markerSetsCorner, boolean customMarkerBlocks,
			SelectionTool selectionTool) {
		/** Placing a marker sets its corner; always so when markers are the only selection tool. */
		public boolean markersSetCorner() {
			return markerSetsCorner || selectionTool == SelectionTool.MARKERS;
		}
	}

	/** How players select a gate: the axe, the marker blocks, or both. */
	public enum SelectionTool {
		AXE, MARKERS, BOTH;

		public boolean axe() { return this != MARKERS; }
		public boolean markers() { return this != AXE; }
	}

	/** When players without the client mod get the tip with the download link. */
	public enum TipMoment { SESSION, JOIN, OFF }

	public record ClientMod(TipMoment tip) {}

	public record Defaults(String block, boolean indestructible, boolean fireproof) {}

	/**
	 * @param enabled        false = no gate is animated at all
	 * @param defaultEnabled whether a new gate is animated
	 * @param defaultTicks   total duration for a new gate
	 * @param direction      default direction of a new gate
	 */
	public record Animation(boolean enabled, boolean allowPlayerToggle, boolean defaultEnabled, int defaultTicks,
			GateDirection direction) {}

	/** What a closing gate does with players and mobs in its opening. */
	public enum EntityInGate {
		/** Close anyway; the blocks are placed in them (vanilla suffocation). */
		SUFFOCATE,
		/** Close anyway; they are pushed out of the gate to the nearest side. */
		PUSH,
		/** Don't close until the opening is free. */
		WAIT
	}

	public record Redstone(int checkIntervalTicks, boolean allowInverted, EntityInGate entityInGate) {}

	public record Protection(boolean allowOpBreak) {}

	public record Materials(boolean requireBlocks, boolean creativeFree, boolean returnOnRemove, int chestThreshold) {}

	/**
	 * @param commandEnabled false = /gp repair is off; holes must be filled by hand with the right block
	 * @param maxDistance    max distance (blocks) between the player and the gate for /gp repair; 0 = anywhere in
	 *                       the same dimension
	 */
	public record Repair(boolean commandEnabled, int maxDistance) {}

	/** @param maxDistance like {@link Repair#maxDistance}, for /gp remove */
	public record Remove(int maxDistance) {}

	/** @param maxDistance like {@link Repair#maxDistance}, for confirming /gp edit */
	public record Edit(int maxDistance) {}

	/**
	 * Gates made of blocks that are already in the world.
	 * @param enabled             clicking an allowed block selects the block itself instead of the air in front
	 * @param allowIndestructible such a gate may be indestructible (without a claim mod anyone could then
	 *                            lock somebody else's wall)
	 */
	public record ExistingBlocks(boolean enabled, boolean allowIndestructible) {}
}
