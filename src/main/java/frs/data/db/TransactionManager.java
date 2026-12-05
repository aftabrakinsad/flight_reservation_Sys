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
            if (!conn.getAutoCommit()) return work.get();
            conn.setAutoCommit(false);
            T result;
            try {
                result = work.get();
                conn.commit();
            } catch (SQLException | RuntimeException | Error failure) {
                recover(conn, failure);
                throw failure;
            }
            conn.setAutoCommit(true);
            return result;
        } catch (SQLException e) {
            throw new RuntimeException("Transaction failed", e);
        }
    }

    public static void inTransaction(Runnable work) {
        inTransaction(() -> { work.run(); return null; });
    }

    // Enabling auto-commit can commit pending writes. Roll back first, even
    // when the failure came from commit itself (e.g. a deferred constraint).
    private static void recover(Connection conn, Throwable failure) {
        try {
            conn.rollback();
            conn.setAutoCommit(true);
        } catch (SQLException recoveryFailure) {
            failure.addSuppressed(recoveryFailure);
            // Never let a later operation reuse a transaction of uncertain state.
            try {
                conn.close();
            } catch (SQLException closeFailure) {
                failure.addSuppressed(closeFailure);
            }
        }
    }
}
