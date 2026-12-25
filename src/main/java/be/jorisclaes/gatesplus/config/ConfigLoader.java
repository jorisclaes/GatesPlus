package be.jorisclaes.gatesplus.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import be.jorisclaes.gatesplus.config.GatesPlusConfig.*;
import be.jorisclaes.gatesplus.gate.GateDirection;

/**
 * Loads config.yml. The bundled default file (with comments) is copied on first start;
 * missing keys fall back to the defaults below, so older config files keep working.
 */
public final class ConfigLoader {
	public static final String DEFAULT_RESOURCE = "/gatesplus/config.yml";
	/** Same options and values, comments in Dutch. */
	public static final String DUTCH_RESOURCE = "/gatesplus/config_nl.yml";

	/** Default config of the installed version, see {@link #writeDist}. */
	public static final String DIST_FILE = "config.dist.yml";
	private static final String DIST_HEADER_EN = """
			# REFERENCE ONLY: the default config.yml of the installed GatesPlus version.
			# This file is not read and is overwritten automatically; make your changes in config.yml.

			""";
	private static final String DIST_HEADER_NL = """
			# ALLEEN TER INFO: de standaard-config.yml van de geïnstalleerde GatesPlus-versie.
			# Dit bestand wordt niet gelezen en automatisch overschreven; pas config.yml aan.

			""";

	private ConfigLoader() {}

	public static GatesPlusConfig load(Path configDir, List<String> warnings) throws IOException {
		Files.createDirectories(configDir);
		Path file = configDir.resolve("config.yml");
		if (Files.notExists(file)) {
			Files.writeString(file, template("en"), StandardCharsets.UTF_8);
		}
		addMissingOptions(file, warnings);
		writeDist(file, warnings);
		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			return parse(reader, warnings);
		}
	}

	/**
	 * Keeps config.dist.yml next to config.yml: the default config of the installed version, for
	 * reference only. Never read; written again whenever it differs (update, edited, other language).
	 */
	private static void writeDist(Path file, List<String> warnings) {
		try {
			Map<?, ?> tree = tree(Files.readString(file, StandardCharsets.UTF_8));
			String lang = tree == null ? "en" : languageOf(tree, "en");
			String text = (lang.equals("nl") ? DIST_HEADER_NL : DIST_HEADER_EN) + template(lang);
			Path dist = file.resolveSibling(DIST_FILE);
			// compare bytes: an edited file may not even be valid UTF-8
			byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
			if (Files.exists(dist) && java.util.Arrays.equals(Files.readAllBytes(dist), bytes)) return;
			Files.write(dist, bytes);
		} catch (IOException e) {
			warnings.add(DIST_FILE + " could not be written: " + e.getMessage());
		}
	}

	/**
	 * A config.yml from an older version lacks newer options: add them (with their comments) so
	 * server owners can see and change them. A backup of the old file is kept as config.yml.bak.
	 */
	static void addMissingOptions(Path file, List<String> warnings) throws IOException {
		String user = Files.readString(file, StandardCharsets.UTF_8);
		Map<?, ?> tree = tree(user);
		if (tree == null) return; // broken YAML: parse() reports it, don't touch the file
		ConfigUpdater.Result r = ConfigUpdater.update(user, template(languageOf(tree, "en")), tree);
		if (r.added().isEmpty() && r.moved().isEmpty()) return;
		if (tree(r.text()) == null) {
			warnings.add("config.yml has a layout that can't be updated automatically; missing options use their default value");
			return;
		}
		Files.writeString(file.resolveSibling("config.yml.bak"), user, StandardCharsets.UTF_8);
		Files.writeString(file, r.text(), StandardCharsets.UTF_8);
		if (!r.added().isEmpty()) {
			warnings.add("config.yml completed with new options (default values): " + String.join(", ", r.added())
					+ " - previous version saved as config.yml.bak");
		}
		if (!r.moved().isEmpty()) {
			warnings.add("config.yml options moved, values kept: " + String.join(", ", r.moved())
					+ " - previous version saved as config.yml.bak");
		}
	}

	/**
	 * @param language language of the comments that were written
	 * @param dropped  options in the old file that GatesPlus doesn't know (only in the backup now)
	 */
	public record Export(String language, List<String> dropped) {}

	/**
	 * Writes config.yml again from the bundled file in the given language, with the values of the
	 * current file. The previous file is kept as config.yml.bak.
	 * @param language "en" or "nl", or null for the language option in the file
	 * @param auto     language to use when that option is "auto"
	 */
	public static Export export(Path configDir, String language, String auto) throws IOException {
		Files.createDirectories(configDir);
		Path file = configDir.resolve("config.yml");
		String user = Files.exists(file) ? Files.readString(file, StandardCharsets.UTF_8) : "";
		Map<?, ?> tree = user.isBlank() ? Map.of() : tree(user);
		if (tree == null) throw new IOException("config.yml is not valid YAML; fix it first, otherwise your settings would be lost");
		String lang = language != null ? language : languageOf(tree, auto);
		String template = template(lang);
		String text = ConfigUpdater.fill(template, tree);
		if (tree(text) == null) throw new IOException("the new config.yml would not be valid; nothing was changed");
		if (!user.isBlank()) Files.writeString(file.resolveSibling("config.yml.bak"), user, StandardCharsets.UTF_8);
		Files.writeString(file, text, StandardCharsets.UTF_8);
		return new Export(lang, ConfigUpdater.unknown(template, tree));
	}

	/** The bundled config.yml with comments in the given language (English unless "nl"). */
	static String template(String language) throws IOException {
		String resource = language.equals("nl") ? DUTCH_RESOURCE : DEFAULT_RESOURCE;
		try (InputStream in = ConfigLoader.class.getResourceAsStream(resource)) {
			if (in == null) throw new IOException("Default config missing from jar: " + resource);
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	private static String languageOf(Map<?, ?> tree, String auto) {
		String l = String.valueOf(tree.get("language")).toLowerCase(Locale.ROOT);
		return l.equals("auto") ? auto : l.equals("nl") ? "nl" : "en";
	}

	/** @return the parsed text, or null when it is not a valid YAML map */
	private static Map<?, ?> tree(String text) {
		try {
			return new Yaml(new SafeConstructor(new LoaderOptions())).load(text) instanceof Map<?, ?> m ? m : null;
		} catch (RuntimeException e) {
			return null;
		}
	}

	public static GatesPlusConfig parse(Reader reader, List<String> warnings) {
		Object root = new Yaml(new SafeConstructor(new LoaderOptions())).load(reader);
		Node n = new Node(root instanceof Map<?, ?> m ? m : Map.of(), "", warnings);

		Node st = n.child("storage");
		Node my = st.child("mysql");
		Storage storage = new Storage(
				st.enumValue("type", StorageType.class, StorageType.SQLITE),
				st.child("sqlite").str("file", "gatesplus.db"),
				new Mysql(my.str("host", "localhost"), my.integer("port", 3306, 1, 65535),
						my.str("database", "gatesplus"), my.str("user", "root"), my.str("password", ""),
						my.integer("pool-size", 4, 1, 64)));

		Node l = n.child("limits");
		Limits limits = new Limits(
				l.integer("max-gates-per-player", 5, 0, Integer.MAX_VALUE),
				l.integer("max-gate-blocks", 256, 1, 100_000),
				l.integer("max-width", 16, 1, 1024),
				l.integer("max-height", 16, 1, 1024),
				l.integer("max-depth", 4, 1, 1024),
				l.integer("max-trigger-distance", 5, 1, 256),
				l.integer("max-groups-per-player", 5, 0, Integer.MAX_VALUE),
				l.integer("max-members-per-group", 20, 1, Integer.MAX_VALUE),
				l.integer("max-concurrent-animations", 50, 0, 10_000));

		Node d = n.child("defaults");
		Defaults defaults = new Defaults(d.str("block", "minecraft:dirt"), d.bool("indestructible", true),
				d.bool("fireproof", true));

		Node a = n.child("animation");
		// older files have these under "defaults" (moved by ConfigUpdater when the file can be updated)
		boolean animationDefault = a.bool("default-enabled", d.bool("animation-enabled", true));
		int animationTicks = a.integer("default-ticks", d.integer("animation-ticks", 20, 1, 200), 1, 200);
		String directionText = a.str("direction", d.str("direction", "vertical"));
		GateDirection direction;
		try {
			direction = GateDirection.parse(directionText);
		} catch (IllegalArgumentException e) {
			warnings.add("animation.direction must be one of " + String.join(", ", GateDirection.ids())
					+ ", got '" + directionText + "'");
			direction = GateDirection.VERTICAL;
		}
		Node r = n.child("redstone");
		Node m = n.child("materials");

		String language = n.str("language", "en").toLowerCase(Locale.ROOT);
		if (!List.of("nl", "en", "auto").contains(language)) {
			warnings.add("language must be nl, en or auto, got '" + language + "'");
			language = "en";
		}

		return new GatesPlusConfig(
				language,
				storage,
				limits,
				n.strList("allowed-blocks", List.of("minecraft:dirt")),
				n.strList("non-full-block-whitelist", List.of("minecraft:iron_bars", "minecraft:glass_pane")),
				new Session(n.child("session").integer("timeout-minutes", 10, 1, 1440),
						n.child("session").bool("marker-sets-corner", true),
						n.child("session").bool("custom-marker-blocks", false),
						n.child("session").enumValue("selection-tool", SelectionTool.class, SelectionTool.BOTH)),
				new ClientMod(tipMoment(n.child("client-mod"))),
				defaults,
				new Animation(a.bool("enabled", true), a.bool("allow-player-toggle", true), animationDefault,
						animationTicks, direction),
				new Redstone(r.integer("check-interval-ticks", 4, 1, 100), r.bool("allow-inverted", true),
						r.enumValue("entity-in-gate", GatesPlusConfig.EntityInGate.class, GatesPlusConfig.EntityInGate.SUFFOCATE)),
				new Protection(n.child("protection").bool("allow-op-break", false)),
				new Materials(m.bool("require-blocks", true), m.bool("creative-free", true),
						m.bool("return-on-remove", true), m.integer("chest-threshold", 60, 0, Integer.MAX_VALUE)),
				new Repair(n.child("repair").bool("command-enabled", true),
						n.child("repair").integer("max-distance", 32, 0, 100_000)),
				new GatesPlusConfig.ExistingBlocks(n.child("existing-blocks").bool("enabled", true),
						n.child("existing-blocks").bool("allow-indestructible", false)),
				new GatesPlusConfig.Remove(n.child("remove").integer("max-distance", 32, 0, 100_000)),
				new GatesPlusConfig.Edit(n.child("edit").integer("max-distance", 32, 0, 100_000)));
	}

	/** YAML reads an unquoted off as false. */
	private static TipMoment tipMoment(Node clientMod) {
		if (Boolean.FALSE.equals(clientMod.map().get("tip"))) return TipMoment.OFF;
		return clientMod.enumValue("tip", TipMoment.class, TipMoment.SESSION);
	}

	/** Small typed view over a YAML map that records warnings instead of throwing. */
	private record Node(Map<?, ?> map, String path, List<String> warnings) {
		Node child(String key) {
			Object v = map.get(key);
			return new Node(v instanceof Map<?, ?> m ? m : Map.of(), path + key + ".", warnings);
		}

		String str(String key, String def) {
			Object v = map.get(key);
			return v == null ? def : String.valueOf(v);
		}

		boolean bool(String key, boolean def) {
			Object v = map.get(key);
			if (v == null) return def;
			if (v instanceof Boolean b) return b;
			warnings.add(path + key + " must be true or false, got '" + v + "'");
			return def;
		}

		int integer(String key, int def, int min, int max) {
			Object v = map.get(key);
			if (v == null) return def;
			if (v instanceof Number num) {
				int i = num.intValue();
				if (i < min || i > max) {
					warnings.add(path + key + " must be between " + min + " and " + max + ", got " + i);
					return Math.clamp(i, min, max);
				}
				return i;
			}
			warnings.add(path + key + " must be a number, got '" + v + "'");
			return def;
		}

		<E extends Enum<E>> E enumValue(String key, Class<E> type, E def) {
			Object v = map.get(key);
			if (v == null) return def;
			try {
				return Enum.valueOf(type, String.valueOf(v).toUpperCase(Locale.ROOT));
			} catch (IllegalArgumentException e) {
				warnings.add(path + key + " has an invalid value '" + v + "'");
				return def;
			}
		}

		List<String> strList(String key, List<String> def) {
			Object v = map.get(key);
			if (v == null) return def;
			if (v instanceof List<?> list) {
				List<String> out = new ArrayList<>(list.size());
				for (Object o : list) if (o != null) out.add(String.valueOf(o).trim());
				return List.copyOf(out);
			}
			warnings.add(path + key + " must be a list");
			return def;
		}
	}
}
