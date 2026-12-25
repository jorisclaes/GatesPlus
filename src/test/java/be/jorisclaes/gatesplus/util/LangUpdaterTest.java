package be.jorisclaes.gatesplus.util;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import be.jorisclaes.gatesplus.util.LangUpdater.Result;

class LangUpdaterTest {
	private static final String V1 = "a: one\n", V2 = "a: two\n", V3 = "a: three\n", MINE = "a: mine\n";
	@TempDir Path dir;
	private Path file, fresh;

	@BeforeEach
	void paths() {
		file = dir.resolve("en.yml");
		fresh = dir.resolve("en.new.yml");
	}

	private Result update(String bundled) throws IOException {
		return LangUpdater.update(dir, "en", bundled);
	}

	@Test
	void unchangedFileIsOverwritten() throws Exception {
		assertEquals(Result.CREATED, update(V1));
		assertEquals(Result.CURRENT, update(V1));
		Files.writeString(file, V1.replace("\n", "\r\n")); // only other line endings
		assertEquals(Result.UPDATED, update(V2));
		assertEquals(V2, Files.readString(file));
		assertEquals(Result.UPDATED, update(V3));
		assertEquals(V3, Files.readString(file));
		assertTrue(Files.notExists(fresh));
	}

	@Test
	void changedFileIsKeptAndNewVersionPutReady() throws Exception {
		update(V1);
		Files.writeString(file, MINE);
		assertEquals(Result.CURRENT, update(V1)); // no new version yet: nothing to merge
		assertTrue(Files.notExists(fresh));

		assertEquals(Result.MANUAL_ACTION, update(V2));
		assertEquals(MINE, Files.readString(file));
		assertEquals(V2, Files.readString(fresh));
		assertEquals(Result.MANUAL_ACTION, update(V2)); // keeps reminding

		assertEquals(Result.MANUAL_ACTION, update(V3)); // a newer version replaces the waiting one
		assertEquals(V3, Files.readString(fresh));

		Files.delete(fresh); // merged by the admin
		assertEquals(Result.CURRENT, update(V3));
		assertEquals(Result.CURRENT, update(V3));
		assertEquals(MINE, Files.readString(file));
		assertTrue(Files.notExists(fresh));
		assertEquals(Result.MANUAL_ACTION, update(V1)); // the next version asks again
	}

	@Test
	void takingTheNewVersionEndsTheManualAction() throws Exception {
		update(V1);
		Files.writeString(file, MINE);
		update(V2);
		Files.move(fresh, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		assertEquals(Result.CURRENT, update(V2));
		assertEquals(Result.UPDATED, update(V3)); // unchanged again, so automatic again
	}

	@Test
	void unknownOldFileIsNeverOverwritten() throws Exception {
		Files.writeString(file, V1); // from a build without a record
		assertEquals(Result.MANUAL_ACTION, update(V2));
		assertEquals(V1, Files.readString(file));
	}
}
