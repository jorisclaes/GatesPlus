package be.jorisclaes.gatesplus.config;

import static org.junit.jupiter.api.Assertions.*;

import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import be.jorisclaes.gatesplus.gate.GateDirection;

class ConfigLoaderTest {
	@Test
	void bundledDefaultParsesWithoutWarnings() throws Exception {
		List<String> warnings = new ArrayList<>();
		GatesPlusConfig cfg;
		try (var in = new InputStreamReader(ConfigLoader.class.getResourceAsStream(ConfigLoader.DEFAULT_RESOURCE),
				StandardCharsets.UTF_8)) {
			cfg = ConfigLoader.parse(in, warnings);
		}
		assertEquals(List.of(), warnings);
		assertEquals(GatesPlusConfig.StorageType.SQLITE, cfg.storage().type());
		assertEquals(60, cfg.materials().chestThreshold());
		assertEquals("minecraft:dirt", cfg.defaults().block());
		assertTrue(cfg.allowedBlocks().contains("minecraft:sand"));
		assertTrue(cfg.session().markerSetsCorner());
		assertFalse(cfg.session().customMarkerBlocks()); // vanilla clients can join by default
		assertTrue(cfg.existingBlocks().enabled());
		assertFalse(cfg.existingBlocks().allowIndestructible());
		assertEquals("en", cfg.language());
	}

	@Test
	void missingKeysUseDefaultsAndBadValuesWarn() {
		List<String> warnings = new ArrayList<>();
		GatesPlusConfig cfg = ConfigLoader.parse(new StringReader("""
				storage:
				  type: mysql
				limits:
				  max-width: -3
				animation:
				  enabled: nope
				  direction: diagonal
				"""), warnings);
		assertEquals(GatesPlusConfig.StorageType.MYSQL, cfg.storage().type());
		assertEquals(1, cfg.limits().maxWidth());
		assertTrue(cfg.animation().enabled());
		assertEquals(GateDirection.VERTICAL, cfg.animation().direction());
		assertEquals(5, cfg.limits().maxGatesPerPlayer());
		assertEquals("en", cfg.language()); // missing language = English
		assertTrue(cfg.session().markerSetsCorner());
		assertEquals(3, warnings.size(), warnings.toString());
	}

	@Test
	void markerSetsCornerCanBeTurnedOff() {
		GatesPlusConfig cfg = ConfigLoader.parse(new StringReader("""
				session:
				  marker-sets-corner: false
				"""), new ArrayList<>());
		assertFalse(cfg.session().markerSetsCorner());
	}

	@Test
	void selectionToolAndRepairOptions() {
		GatesPlusConfig def = ConfigLoader.parse(new StringReader(""), new ArrayList<>());
		assertEquals(GatesPlusConfig.SelectionTool.BOTH, def.session().selectionTool());
		assertTrue(def.repair().commandEnabled());
		assertEquals(32, def.repair().maxDistance());
		assertEquals(32, def.remove().maxDistance());
		assertEquals(32, def.edit().maxDistance());

		GatesPlusConfig cfg = ConfigLoader.parse(new StringReader("""
				session:
				  selection-tool: markers
				  marker-sets-corner: false
				repair:
				  command-enabled: false
				  max-distance: 12
				"""), new ArrayList<>());
		assertEquals(GatesPlusConfig.SelectionTool.MARKERS, cfg.session().selectionTool());
		assertFalse(cfg.session().selectionTool().axe());
		assertTrue(cfg.session().markersSetCorner(), "markers-only always sets the corner");
		assertFalse(cfg.repair().commandEnabled());
		assertEquals(12, cfg.repair().maxDistance());
	}

	@Test
	void clientModTip() {
		assertEquals(GatesPlusConfig.TipMoment.SESSION, tip("session"));
		assertEquals(GatesPlusConfig.TipMoment.JOIN, tip("join"));
		assertEquals(GatesPlusConfig.TipMoment.OFF, tip("off"), "unquoted off is a boolean in YAML");
		assertEquals(GatesPlusConfig.TipMoment.OFF, tip("\"off\""));
		assertEquals(GatesPlusConfig.TipMoment.SESSION,
				ConfigLoader.parse(new StringReader(""), new ArrayList<>()).clientMod().tip());
	}

	private static GatesPlusConfig.TipMoment tip(String value) {
		ArrayList<String> warnings = new ArrayList<>();
		GatesPlusConfig cfg = ConfigLoader.parse(new StringReader("client-mod:\n  tip: " + value + "\n"), warnings);
		assertTrue(warnings.isEmpty(), warnings.toString());
		return cfg.clientMod().tip();
	}

	@Test
	void customMarkerBlocksCanBeTurnedOn() {
		GatesPlusConfig cfg = ConfigLoader.parse(new StringReader("""
				session:
				  custom-marker-blocks: true
				"""), new ArrayList<>());
		assertTrue(cfg.session().customMarkerBlocks());
	}

	@Test
	void templatesDifferOnlyInComments() throws Exception {
		assertEquals(withoutComments(ConfigLoader.template("en")), withoutComments(ConfigLoader.template("nl")));
		assertTrue(ConfigLoader.template("nl").contains("GatesPlus configuratie"));
	}

	@Test
	void noBlockIsListedTwice() throws Exception {
		GatesPlusConfig cfg = ConfigLoader.parse(new StringReader(ConfigLoader.template("en")), new ArrayList<>());
		List<String> all = new ArrayList<>(cfg.allowedBlocks());
		all.addAll(cfg.nonFullBlockWhitelist());
		assertEquals(all.stream().distinct().toList(), all);
	}

	private static List<String> withoutComments(String s) {
		return s.lines().filter(l -> !l.strip().startsWith("#")).toList();
	}

	@Test
	void oldAnimationOptionsMoveWithTheirValue(@TempDir Path dir) throws Exception {
		Path file = dir.resolve("config.yml");
		String old = ConfigLoader.template("en").replaceAll("(?m)^  (direction|default-enabled|default-ticks): .*\n", "")
				.replace("  fireproof: true", "  fireproof: true\n  animation-enabled: false\n"
						+ "  # my note\n  direction: horizontal\n  animation-ticks: 35");
		Files.writeString(file, old);
		List<String> warnings = new ArrayList<>();
		GatesPlusConfig cfg = ConfigLoader.load(dir, warnings);
		assertEquals(GateDirection.HORIZONTAL, cfg.animation().direction());
		assertEquals(35, cfg.animation().defaultTicks());
		assertFalse(cfg.animation().defaultEnabled());
		assertTrue(cfg.animation().enabled());
		String text = Files.readString(file);
		assertEquals(options(ConfigLoader.template("en")), options(text)); // old names are gone
		assertEquals(1, text.split("(?m)^  direction:", -1).length - 1, text);
		assertTrue(text.indexOf("  direction: horizontal") > text.indexOf("\nanimation:"), text);
		assertEquals(old, Files.readString(dir.resolve("config.yml.bak")));
		assertEquals(1, warnings.size(), warnings.toString());
		List<String> again = new ArrayList<>();
		assertEquals(cfg, ConfigLoader.load(dir, again));
		assertEquals(List.of(), again);
	}

	@Test
	void compactLayoutStillReadsOldDirectionAndIsNotDamaged(@TempDir Path dir) throws Exception {
		String user = "defaults: { direction: inverse-horizontal, animation-enabled: false, animation-ticks: 35 }\nanimation: { enabled: false }\n";
		Files.writeString(dir.resolve("config.yml"), user);
		GatesPlusConfig cfg = ConfigLoader.load(dir, new ArrayList<>());
		assertEquals(GateDirection.INVERSE_HORIZONTAL, cfg.animation().direction());
		assertFalse(cfg.animation().enabled());
		assertEquals(user, Files.readString(dir.resolve("config.yml")));
		// export turns it into the normal layout with the same settings
		ConfigLoader.export(dir, "nl", "en");
		List<String> warnings = new ArrayList<>();
		GatesPlusConfig after = ConfigLoader.load(dir, warnings);
		assertFalse(after.animation().enabled());
		assertEquals(cfg.animation(), after.animation());
		assertFalse(after.animation().defaultEnabled());
		assertEquals(35, after.animation().defaultTicks());
		assertEquals(GateDirection.INVERSE_HORIZONTAL, after.animation().direction());
		assertEquals(List.of(), warnings);
	}

	@Test
	void exportKeepsValuesAndChangesLanguage(@TempDir Path dir) throws Exception {
		Path file = dir.resolve("config.yml");
		String user = ConfigLoader.template("en")
				.replace("language: en", "language: nl")
				.replace("password: \"\"", "password: 'p#a: \"x\" 01'")
				.replace("user: root", "user: '123'")
				.replace("max-width: 16", "max-width: 40\n  my-own-key: 3")
				.replace("  direction: vertical", "  direction: inverse-vertical")
				.replaceAll("(?s)allowed-blocks:\n.*?\n\n", "allowed-blocks:\n  - minecraft:sand\n  - minecraft:stone\n\n")
				.replaceAll("(?s)non-full-block-whitelist:\n.*?\n\n", "non-full-block-whitelist: []\n\n");
		Files.writeString(file, user);
		GatesPlusConfig before = ConfigLoader.load(dir, new ArrayList<>());
		assertEquals("p#a: \"x\" 01", before.storage().mysql().password());

		ConfigLoader.Export r = ConfigLoader.export(dir, null, "en"); // null = language option in the file
		assertEquals("nl", r.language());
		assertEquals(List.of("limits.my-own-key"), r.dropped());
		assertTrue(Files.readString(file).contains("GatesPlus configuratie"));
		assertEquals(user, Files.readString(dir.resolve("config.yml.bak")));
		assertEquals(before, ConfigLoader.load(dir, new ArrayList<>()));

		assertEquals("en", ConfigLoader.export(dir, "en", "en").language());
		assertTrue(Files.readString(file).contains("GatesPlus configuration"));
		assertEquals(before, ConfigLoader.load(dir, new ArrayList<>())); // "language: nl" is a setting: kept
	}

	/** Every option of the bundled config, as "section.option" (lists count as one option). */
	private static java.util.Set<String> options(String yaml) {
		java.util.Set<String> out = new java.util.TreeSet<>();
		collect("", new org.yaml.snakeyaml.Yaml().load(yaml), out);
		return out;
	}

	private static void collect(String path, Object node, java.util.Set<String> out) {
		if (node instanceof java.util.Map<?, ?> m) m.forEach((k, v) -> collect(path + "." + k, v, out));
		else out.add(path);
	}

	@Test
	void everyMissingOptionIsAddedOnLoadAndByExport(@TempDir Path dir) throws Exception {
		Path file = dir.resolve("config.yml");
		for (String lang : List.of("en", "nl")) {
			String template = ConfigLoader.template(lang);
			var all = options(template);
			assertTrue(all.containsAll(List.of(".existing-blocks.enabled", ".existing-blocks.allow-indestructible",
					".repair.max-distance", ".remove.max-distance", ".edit.max-distance")), all.toString());
			GatesPlusConfig defaults = ConfigLoader.parse(new StringReader(template), new ArrayList<>());
			List<String> lines = template.lines().toList();
			// a config without one of its lines (an option or a whole section), and a nearly empty one
			List<String> old = new ArrayList<>(List.of("language: " + defaults.language() + "\n"));
			for (int i = 0; i < lines.size(); i++) {
				String l = lines.get(i);
				if (!l.matches(" *[a-z-]+:.*")) continue;
				int indent = l.length() - l.stripLeading().length(), end = i + 1;
				while (end < lines.size() && (lines.get(end).isBlank()
						|| lines.get(end).length() - lines.get(end).stripLeading().length() > indent)) end++;
				List<String> rest = new ArrayList<>(lines.subList(0, i));
				rest.addAll(lines.subList(end, lines.size()));
				old.add(String.join("\n", rest) + "\n");
			}
			assertTrue(old.size() > 40, "options tried: " + old.size());
			for (String text : old) {
				Files.writeString(file, text);
				assertEquals(defaults, ConfigLoader.load(dir, new ArrayList<>()));
				assertEquals(all, options(Files.readString(file)), "load of:\n" + text);

				Files.writeString(file, text);
				ConfigLoader.export(dir, lang, "en");
				assertEquals(all, options(Files.readString(file)), "export of:\n" + text);
				assertEquals(defaults, ConfigLoader.load(dir, new ArrayList<>()));
			}
		}
	}


	@Test
	void exportRefusesBrokenYaml(@TempDir Path dir) throws Exception {
		Files.writeString(dir.resolve("config.yml"), "limits: [oops\n");
		assertThrows(java.io.IOException.class, () -> ConfigLoader.export(dir, "en", "en"));
		assertEquals("limits: [oops\n", Files.readString(dir.resolve("config.yml")));
	}

	@Test
	void writesDefaultFileOnFirstLoad(@TempDir Path dir) throws Exception {
		ConfigLoader.load(dir, new ArrayList<>());
		assertTrue(Files.readString(dir.resolve("config.yml")).contains("GatesPlus configuration"));
	}
}
