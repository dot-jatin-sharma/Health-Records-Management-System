package com.hrms.util;

import com.hrms.exception.AppException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Transaction helper ensuring atomic commit or rollback across multi-statement operations (Section 2.4, 9.3).
 */
public final class Tx {

    private static final Logger LOG = Logger.getLogger(Tx.class.getName());
    private static boolean directExecutionForTests = false;

    @FunctionalInterface
    public interface SqlWork<T> {
        T execute(Connection conn) throws Exception;
    }

    private Tx() {}

    public static void setDirectExecutionForTests(boolean enabled) {
        directExecutionForTests = enabled;
    }

    public static <T> T run(SqlWork<T> work) {
        if (directExecutionForTests) {
            try {
                return work.execute(null);
            } catch (AppException e) {
                throw e;
            } catch (Exception e) {
                throw new AppException("Operation failed, please try again", e);
            }
        }
        try (Connection conn = Database.getConnection()) {
            conn.setAutoCommit(false);
            try {
                T result = work.execute(conn);
                conn.commit();
                return result;
            } catch (AppException e) {
                rollbackQuietly(conn);
                throw e;
            } catch (Exception e) {
                rollbackQuietly(conn);
                LOG.log(Level.SEVERE, "Transaction rolled back due to error", e);
                throw new AppException("Operation failed, please try again", e);
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Database connection error during transaction", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    private static void rollbackQuietly(Connection conn) {
        try {
            conn.rollback();
        } catch (SQLException ex) {
            LOG.log(Level.SEVERE, "Rollback failed", ex);
        }
    }
}
