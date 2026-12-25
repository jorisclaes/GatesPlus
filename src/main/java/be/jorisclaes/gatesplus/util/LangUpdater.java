package be.jorisclaes.gatesplus.util;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Properties;

/**
 * Keeps the language files in config/gatesplus/lang/ up to date. A file the admin never changed is
 * overwritten by the new version; next to a changed file the new version is put ready as
 * "&lt;lang&gt;.new.yml", and the admin has to merge it by hand.
 */
final class LangUpdater {
	/** Hashes of the texts we wrote, to recognise a file that was not changed by the admin. */
	static final String RECORD = ".shipped.properties";

	enum Result {
		/** nothing to do */
		CURRENT,
		CREATED,
		/** unchanged old version replaced by the new one */
		UPDATED,
		/** changed by the admin: the new version is waiting in {@link #newFile} */
		MANUAL_ACTION
	}

	private LangUpdater() {}

	static Path newFile(Path langDir, String lang) {
		return langDir.resolve(lang + ".new.yml");
	}

	static Result update(Path langDir, String lang, String bundled) throws IOException {
		Files.createDirectories(langDir);
		Path file = langDir.resolve(lang + ".yml");
		Path fresh = newFile(langDir, lang);
		Path recordFile = langDir.resolve(RECORD);
		Properties shipped = new Properties();
		if (Files.exists(recordFile)) {
			try (Reader r = Files.newBufferedReader(recordFile, StandardCharsets.UTF_8)) {
				shipped.load(r);
			}
		}
		String offeredKey = lang + ".offered";
		String now = hash(bundled);
		String current = Files.exists(file) ? hash(Files.readString(file, StandardCharsets.UTF_8)) : null;

		Result result;
		if (current == null) {
			Files.writeString(file, bundled, StandardCharsets.UTF_8);
			result = Result.CREATED;
		} else if (current.equals(now)) {
			result = Result.CURRENT;
		} else if (current.equals(shipped.getProperty(lang))) {
			Files.writeString(file, bundled, StandardCharsets.UTF_8);
			result = Result.UPDATED;
		} else if (now.equals(shipped.getProperty(lang))) {
			return Result.CURRENT; // changed by the admin, but based on this version
		} else if (now.equals(shipped.getProperty(offeredKey)) && Files.notExists(fresh)) {
			result = Result.CURRENT; // the admin merged the new version and removed it
		} else {
			if (!now.equals(shipped.getProperty(offeredKey))) {
				Files.writeString(fresh, bundled, StandardCharsets.UTF_8);
				shipped.setProperty(offeredKey, now);
				store(recordFile, shipped);
			}
			return Result.MANUAL_ACTION;
		}

		// the file now belongs to this version
		Files.deleteIfExists(fresh);
		boolean changed = !now.equals(shipped.setProperty(lang, now));
		if (shipped.remove(offeredKey) != null || changed) store(recordFile, shipped);
		return result;
	}

	private static void store(Path file, Properties p) throws IOException {
		try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
			p.store(w, "Written by GatesPlus to recognise unchanged language files. Do not edit.");
		}
	}

	/** Line endings don't count: an editor that only changes those didn't change the texts. */
	private static String hash(String text) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
					.digest(text.replace("\r\n", "\n").getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e); // every Java version has SHA-256
		}
	}
}
