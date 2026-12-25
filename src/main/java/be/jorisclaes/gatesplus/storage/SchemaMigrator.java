package be.jorisclaes.gatesplus.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.function.Function;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Forward-only schema migrations. A schema version is the GatesPlus release that introduced it, so
 * releases that don't change the database have no migration and leave the version as it is. The order
 * of the list counts; version texts are never compared. Each migration runs in a transaction. A
 * database with a version this mod doesn't know is refused.
 */
public final class SchemaMigrator {
	private static final Logger LOGGER = LoggerFactory.getLogger("gatesplus/storage");

	/** @param release the GatesPlus release this schema belongs to, e.g. "1.0.0-beta" */
	record Migration(String release, Function<SqlDialect, List<String>> statements) {}

	/** In release order; never change the migration of a published release, add a new one. */
	static final List<Migration> MIGRATIONS = List.of(new Migration("1.0.0-beta", SchemaMigrator::beta100));

	/** Test builds just before the first release wrote its name this way; the tables are the same. */
	private static final String OLD_FIRST_NAME = "beta-1.0.0";

	public static String latestVersion() {
		return MIGRATIONS.getLast().release();
	}

	private SchemaMigrator() {}

	/**
	 * @param sqliteFile database file to back up before migrating, or null (MySQL)
	 */
	public static void migrate(Connection c, SqlDialect dialect, Path sqliteFile) throws StorageException {
		try {
			try (Statement st = c.createStatement()) {
				st.executeUpdate("CREATE TABLE IF NOT EXISTS gp_schema_version (version VARCHAR(32) NOT NULL)" + dialect.tableSuffix);
			}
			String current = currentVersion(c);
			if (OLD_FIRST_NAME.equals(current)) {
				current = MIGRATIONS.getFirst().release();
				try (Statement st = c.createStatement()) {
					st.executeUpdate("UPDATE gp_schema_version SET version = '" + current + "'");
				}
			}
			int done = 0; // number of migrations this database already has
			if (current != null) {
				while (done < MIGRATIONS.size() && !MIGRATIONS.get(done).release().equals(current)) done++;
				if (done == MIGRATIONS.size()) throw new StorageException(unknownVersion(current));
				done++;
			}
			if (done == MIGRATIONS.size()) return;

			if (current != null && sqliteFile != null && Files.exists(sqliteFile)) {
				Path backup = sqliteFile.resolveSibling(sqliteFile.getFileName() + "." + current + ".bak");
				Files.copy(sqliteFile, backup, StandardCopyOption.REPLACE_EXISTING);
				LOGGER.info("Backed up database to {}", backup);
			}

			boolean auto = c.getAutoCommit();
			c.setAutoCommit(false);
			try {
				for (int i = done; i < MIGRATIONS.size(); i++) {
					Migration m = MIGRATIONS.get(i);
					try (Statement st = c.createStatement()) {
						for (String sql : m.statements().apply(dialect)) st.executeUpdate(sql);
						st.executeUpdate(i == 0 ? "INSERT INTO gp_schema_version (version) VALUES ('" + m.release() + "')"
								: "UPDATE gp_schema_version SET version = '" + m.release() + "'");
					}
					c.commit();
					LOGGER.info("GatesPlus database is now at version {}", m.release());
				}
			} catch (SQLException e) {
				c.rollback();
				throw e;
			} finally {
				c.setAutoCommit(auto);
			}
		} catch (SQLException | IOException e) {
			throw new StorageException("Schema migration failed: " + e.getMessage(), e);
		}
	}

	/** Test builds before the first release numbered their schema 1, 2, 3. */
	private static String unknownVersion(String version) {
		if (version.matches("\\d+")) {
			return "The database was made by a GatesPlus test build from before " + MIGRATIONS.getFirst().release()
					+ " (version " + version + ") and can't be used any more. Nothing was changed. Remove the gates with"
					+ " that test build first if you still need their blocks, then delete the database"
					+ " (gatesplus.db, or the gp_ tables in MySQL) and start again.";
		}
		return "Database version " + version + " is newer than this GatesPlus version supports (" + latestVersion()
				+ "). Update the mod.";
	}

	/** Release name of the database's schema, or null for a new database. */
	static String currentVersion(Connection c) throws SQLException {
		try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT version FROM gp_schema_version")) {
			return rs.next() ? rs.getString(1) : null;
		}
	}

	private static List<String> beta100(SqlDialect d) {
		String key = d.keyString;
		return List.of(
				"CREATE TABLE gp_groups ("
						+ "id " + d.autoIncrementPk + ", "
						+ "name " + key + " NOT NULL UNIQUE, "
						+ "owner_uuid CHAR(36) NOT NULL, "
						+ "owner_name VARCHAR(32) NOT NULL, "
						+ "created_at BIGINT NOT NULL)" + d.tableSuffix,
				"CREATE TABLE gp_group_members ("
						+ "group_id INT NOT NULL, "
						+ "player_uuid CHAR(36) NOT NULL, "
						+ "player_name VARCHAR(32) NOT NULL, "
						+ "PRIMARY KEY (group_id, player_uuid))" + d.tableSuffix,
				"CREATE TABLE gp_gates ("
						+ "id " + d.autoIncrementPk + ", "
						+ "owner_uuid CHAR(36) NOT NULL, "
						+ "owner_name VARCHAR(32) NOT NULL, "
						+ "group_id INT NULL, "
						+ "scope_key " + key + " NOT NULL, "
						+ "name " + key + " NOT NULL, "
						+ "dimension VARCHAR(128) NOT NULL, "
						+ "min_x INT NOT NULL, min_y INT NOT NULL, min_z INT NOT NULL, "
						+ "max_x INT NOT NULL, max_y INT NOT NULL, max_z INT NOT NULL, "
						+ "trigger_x INT NOT NULL, trigger_y INT NOT NULL, trigger_z INT NOT NULL, "
						+ "trigger_block VARCHAR(128) NOT NULL, "
						+ "block VARCHAR(128) NOT NULL, "
						+ "indestructible BOOLEAN NOT NULL, "
						+ "fireproof BOOLEAN NOT NULL, "
						+ "animation_enabled BOOLEAN NOT NULL, "
						+ "direction VARCHAR(32) NOT NULL, "
						+ "animation_ticks INT NOT NULL, "
						+ "redstone_inverted BOOLEAN NOT NULL, "
						+ "is_open BOOLEAN NOT NULL, "
						+ "status VARCHAR(16) NOT NULL, "
						+ "placed_count INT NOT NULL, "
						+ "paid_count INT NOT NULL, "
						+ "total_count INT NOT NULL, "
						+ "existing_blocks BOOLEAN NOT NULL, "
						+ "block_state VARCHAR(255) NULL, "
						+ "created_at BIGINT NOT NULL, "
						+ "UNIQUE (scope_key, name))" + d.tableSuffix,
				"CREATE TABLE gp_return_chests ("
						+ "dimension VARCHAR(128) NOT NULL, "
						+ "x INT NOT NULL, y INT NOT NULL, z INT NOT NULL, "
						+ "owner_uuid CHAR(36) NOT NULL, "
						+ "created_at BIGINT NOT NULL, "
						+ "PRIMARY KEY (dimension, x, y, z))" + d.tableSuffix,
				// blocks that didn't fit in return chests, waiting for /gp claim
				"CREATE TABLE gp_pending_returns ("
						+ "owner_uuid CHAR(36) NOT NULL, "
						+ "dimension VARCHAR(128) NOT NULL, "
						+ "item VARCHAR(128) NOT NULL, "
						+ "amount INT NOT NULL, "
						+ "PRIMARY KEY (owner_uuid, dimension, item))" + d.tableSuffix);
	}
}
