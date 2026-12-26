package com.hrms.util;

/**
 * Abstraction for executing work inside a transaction, allowing direct execution in unit tests.
 */
@FunctionalInterface
public interface TxRunner {
    <T> T run(Tx.SqlWork<T> work);
}
