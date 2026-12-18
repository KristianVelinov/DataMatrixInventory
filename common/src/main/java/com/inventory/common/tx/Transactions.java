package com.inventory.common.tx;

import java.util.function.Supplier;

/**
 * Transaction boundary used by application services, free of any database API.
 * A call made while a transaction is already open on the same thread joins it.
 */
public interface Transactions {

    /** Runs the work atomically; any exception rolls everything back. */
    <T> T write(Supplier<T> work);

    /** Runs read-only work against one consistent snapshot of the data. */
    <T> T read(Supplier<T> work);
}
