package be.jorisclaes.gatesplus.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;

/**
 * Adds options that are missing from an existing config.yml (written by an older version), copied
 * from the bundled default together with their comments. Values, comments and order already in the
 * file are left untouched, except for options that moved to another section (their value moves along).
 * Can also fill the bundled file with the values of an existing one ({@link #fill}). Works on the text, so it only relies on the simple layout of our own
 * config: two-space indentation, one key per line.
 */
public final class ConfigUpdater {
	private ConfigUpdater() {}

	/** One "key:" line with the comments right above it and everything nested below it. */
	private record Entry(List<String> path, int indent, int start, int keyLine, int end) {}

	/** Options that got another place: old path -> new path. */
	private static final Map<List<String>, List<String>> MOVED = Map.of(
			List.of("defaults", "direction"), List.of("animation", "direction"),
			List.of("defaults", "animation-enabled"), List.of("animation", "default-enabled"),
			List.of("defaults", "animation-ticks"), List.of("animation", "default-ticks"));

	/** @param moved descriptions ("old -> new") of options that were moved with their value */
	public record Result(String text, List<String> added, List<String> moved) {}

	/**
	 * @param user        the current file
	 * @param defaults    the bundled default file
	 * @param userTree    the parsed current file (to see which keys exist)
	 */
	public static Result update(String user, String defaults, Map<?, ?> userTree) {
		List<String> userLines = new ArrayList<>(List.of(user.split("\n", -1)));
		List<String> defLines = List.of(defaults.split("\n", -1));
		List<String> added = new ArrayList<>();
		List<List<String>> skipUnder = new ArrayList<>();

		for (Entry e : scan(defLines)) {
			boolean underAdded = skipUnder.stream().anyMatch(p -> isBelow(e.path(), p));
			if (underAdded || has(userTree, e.path())) continue;

			List<String> block = new ArrayList<>(defLines.subList(e.start(), e.end()));
			while (!block.isEmpty() && block.getLast().isBlank()) block.removeLast();
			List<String> parent = e.path().subList(0, e.path().size() - 1);
			int insertAt;
			if (parent.isEmpty()) {
				insertAt = lastNonBlank(userLines) + 1;
				block.addFirst("");
			} else {
				Entry p = find(scan(userLines), parent);
				if (p == null) continue; // parent exists in the tree but not as a plain section: leave it
				insertAt = p.end();
				while (insertAt > p.keyLine() + 1 && userLines.get(insertAt - 1).isBlank()) insertAt--;
			}
			userLines.addAll(insertAt, block);
			added.add(String.join(".", e.path()));
			skipUnder.add(e.path());
		}
		List<String> moved = new ArrayList<>();
		MOVED.forEach((from, to) -> {
			Object value = get(userTree, from);
			if (value == null || has(userTree, to)) return;
			Entry target = find(scan(userLines), to);
			if (target == null) return; // not in the defaults, or its section could not be extended
			setValue(userLines, target, value);
			Entry old = find(scan(userLines), from);
			if (old != null) userLines.subList(old.start(), old.end()).clear();
			added.remove(String.join(".", to));
			moved.add(String.join(".", from) + " -> " + String.join(".", to));
		});
		return new Result(String.join("\n", userLines), added, moved);
	}

	/** The template with every option set to its value in the tree (options not in the tree keep the default). */
	public static String fill(String template, Map<?, ?> values) {
		List<String> lines = new ArrayList<>(List.of(template.split("\n", -1)));
		List<Entry> entries = scan(lines);
		for (Entry e : entries.reversed()) { // bottom up, so line numbers stay valid
			boolean section = entries.stream().anyMatch(o -> isBelow(o.path(), e.path()));
			Object value = get(values, e.path());
			if (value == null) { // maybe still at its old place
				for (var m : MOVED.entrySet()) if (m.getValue().equals(e.path())) value = get(values, m.getKey());
			}
			if (!section && value != null && !(value instanceof Map<?, ?>)) setValue(lines, e, value);
		}
		return String.join("\n", lines);
	}

	/** Paths in the tree that the template doesn't have. */
	public static List<String> unknown(String template, Map<?, ?> tree) {
		List<List<String>> known = scan(List.of(template.split("\n", -1))).stream().map(Entry::path).toList();
		List<String> out = new ArrayList<>();
		collectUnknown(known, List.of(), tree, out);
		return out;
	}

	private static void collectUnknown(List<List<String>> known, List<String> prefix, Map<?, ?> tree, List<String> out) {
		for (var e : tree.entrySet()) {
			List<String> path = new ArrayList<>(prefix);
			path.add(String.valueOf(e.getKey()));
			if (MOVED.containsKey(path)) continue;
			if (!known.contains(path)) out.add(String.join(".", path));
			else if (e.getValue() instanceof Map<?, ?> m) collectUnknown(known, path, m, out);
		}
	}

	private static boolean isBelow(List<String> path, List<String> parent) {
		return path.size() > parent.size() && path.subList(0, parent.size()).equals(parent);
	}

	/** Replaces the value (one line, or a list) of an option without nested options. */
	private static void setValue(List<String> lines, Entry e, Object value) {
		String key = " ".repeat(e.indent()) + e.path().getLast() + ":";
		List<String> block = new ArrayList<>();
		if (value instanceof List<?> list && !list.isEmpty()) {
			block.add(key);
			for (Object o : list) block.add(" ".repeat(e.indent() + 2) + "- " + inline(o));
		} else {
			block.add(key + " " + inline(value));
		}
		List<String> old = lines.subList(e.keyLine(), e.end());
		old.clear();
		old.addAll(block);
	}

	/** A value as YAML on one line, quoted where needed. */
	private static String inline(Object value) {
		if (value instanceof String s && s.isEmpty()) return "\"\"";
		DumperOptions o = new DumperOptions();
		o.setDefaultFlowStyle(DumperOptions.FlowStyle.FLOW);
		o.setWidth(Integer.MAX_VALUE);
		o.setSplitLines(false);
		return new Yaml(o).dump(value).strip();
	}

	private static int lastNonBlank(List<String> lines) {
		for (int i = lines.size() - 1; i >= 0; i--) if (!lines.get(i).isBlank()) return i;
		return -1;
	}

	private static Object get(Map<?, ?> tree, List<String> path) {
		Object cur = tree;
		for (String k : path) cur = cur instanceof Map<?, ?> m ? m.get(k) : null;
		return cur;
	}

	private static boolean has(Map<?, ?> tree, List<String> path) {
		Object cur = tree;
		for (String k : path) {
			if (!(cur instanceof Map<?, ?> m) || !m.containsKey(k)) return false;
			cur = m.get(k);
		}
		return true;
	}

	private static Entry find(List<Entry> entries, List<String> path) {
		for (Entry e : entries) if (e.path().equals(path)) return e;
		return null;
	}

	private static List<Entry> scan(List<String> lines) {
		List<Entry> out = new ArrayList<>();
		List<String> stack = new ArrayList<>();
		List<Integer> indents = new ArrayList<>();
		for (int i = 0; i < lines.size(); i++) {
			String line = lines.get(i);
			String t = line.strip();
			if (t.isEmpty() || t.startsWith("#") || t.startsWith("- ") || t.equals("-")) continue;
			int colon = t.indexOf(':');
			if (colon <= 0) continue;
			String key = t.substring(0, colon).replace("\"", "").replace("'", "");
			int indent = line.length() - line.stripLeading().length();
			while (!indents.isEmpty() && indents.getLast() >= indent) {
				indents.removeLast();
				stack.removeLast();
			}
			stack.add(key);
			indents.add(indent);

			int start = i;
			while (start > 0 && lines.get(start - 1).strip().startsWith("#")
					&& indentOf(lines.get(start - 1)) == indent) start--;
			int end = i + 1;
			while (end < lines.size()) {
				String l = lines.get(end);
				if (l.isBlank()) {
					end++;
					continue;
				}
				int li = indentOf(l);
				boolean nestedList = li == indent && l.strip().startsWith("-");
				if (li <= indent && !nestedList) break;
				end++;
			}
			// don't swallow the comments of the next key
			while (end > i + 1 && (lines.get(end - 1).isBlank() || lines.get(end - 1).strip().startsWith("#"))) end--;
			out.add(new Entry(List.copyOf(stack), indent, start, i, end));
		}
		return out;
	}

	private static int indentOf(String line) {
		return line.length() - line.stripLeading().length();
	}
}
