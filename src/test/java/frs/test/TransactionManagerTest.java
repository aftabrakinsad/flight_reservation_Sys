package frs.test;

import frs.data.db.DatabaseManager;
import frs.data.db.TransactionManager;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

class TransactionManagerTest extends TestDatabaseSupport {
    private static void execute(String sql) {
        try (var statement = DatabaseManager.getInstance().getConnection().createStatement()) {
            statement.execute(sql);
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    private static int rows(String table) throws SQLException {
        try (var statement = DatabaseManager.getInstance().getConnection().createStatement();
             var result = statement.executeQuery("SELECT count(*) FROM " + table)) {
            assertTrue(result.next());
            return result.getInt(1);
        }
    }

    @Test void failedCommitRollsBackAndConnectionCanBeReused() throws SQLException {
        execute("CREATE TEMP TABLE parent_probe(id INTEGER PRIMARY KEY)");
        execute("CREATE TEMP TABLE child_probe(id INTEGER REFERENCES parent_probe(id) DEFERRABLE INITIALLY DEFERRED)");
        RuntimeException failure = assertThrows(RuntimeException.class, () ->
                TransactionManager.inTransaction(() -> execute("INSERT INTO child_probe VALUES(1)")));
        assertInstanceOf(SQLException.class, failure.getCause());
        assertTrue(DatabaseManager.getInstance().getConnection().getAutoCommit());
        assertEquals(0, rows("child_probe"));
        TransactionManager.inTransaction(() -> {
            execute("INSERT INTO parent_probe VALUES(1)");
            execute("INSERT INTO child_probe VALUES(1)");
        });
        assertEquals(1, rows("child_probe"));
    }

    @Test void outerFailureUndoesNestedWritesAndPreservesCause() throws SQLException {
        execute("CREATE TEMP TABLE nested_probe(id INTEGER)");
        AssertionError original = new AssertionError("abort outer operation");
        AssertionError failure = assertThrows(AssertionError.class, () ->
                TransactionManager.inTransaction(() -> {
                    TransactionManager.inTransaction(() -> execute("INSERT INTO nested_probe VALUES(1)"));
                    throw original;
                }));
        assertSame(original, failure);
        assertEquals(0, rows("nested_probe"));
        assertTrue(DatabaseManager.getInstance().getConnection().getAutoCommit());
    }
}
