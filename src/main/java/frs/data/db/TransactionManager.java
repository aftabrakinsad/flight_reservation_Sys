package frs.data.db;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.function.Supplier;

/**
 * Wraps a unit of work in a single SQLite transaction. Detects re-entrancy
 * (a controller calling into another controller that also wraps itself) so
 * only the outermost call actually controls commit/rollback.
 */
public final class TransactionManager {
    private TransactionManager() {}

    public static <T> T inTransaction(Supplier<T> work) {
        Connection conn = DatabaseManager.getInstance().getConnection();
        try {
            boolean alreadyInTransaction = !conn.getAutoCommit();
            if (!alreadyInTransaction) conn.setAutoCommit(false);
            try {
                T result = work.get();
                if (!alreadyInTransaction) conn.commit();
                return result;
            } catch (RuntimeException e) {
                if (!alreadyInTransaction) safeRollback(conn);
                throw e;
            } finally {
                if (!alreadyInTransaction) conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Transaction failed", e);
        }
    }

    public static void inTransaction(Runnable work) {
        inTransaction(() -> { work.run(); return null; });
    }

    private static void safeRollback(Connection conn) {
        try {
            conn.rollback();
        } catch (SQLException ignored) {
            // best-effort: the connection may already be unusable, the original exception is what matters
        }
    }
}
