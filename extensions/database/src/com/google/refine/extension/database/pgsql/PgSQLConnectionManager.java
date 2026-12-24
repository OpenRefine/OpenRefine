
package com.google.refine.extension.database.pgsql;

import java.sql.Connection;

import com.google.refine.extension.database.DatabaseConfiguration;
import com.google.refine.extension.database.DatabaseServiceException;
import com.google.refine.extension.database.JdbcConnectionManager;

/**
 * Compatibility facade for the shared JDBC connection manager.
 */
public final class PgSQLConnectionManager {

    private static final PgSQLConnectionManager INSTANCE = new PgSQLConnectionManager();

    private final JdbcConnectionManager delegate = new JdbcConnectionManager(
            "PgSQLConnectionManager", config -> config.toURI().toString(), true);

    private PgSQLConnectionManager() {
    }

    public static PgSQLConnectionManager getInstance() {
        return INSTANCE;
    }

    JdbcConnectionManager getDelegate() {
        return delegate;
    }

    public boolean testConnection(DatabaseConfiguration databaseConfiguration) throws DatabaseServiceException {
        return delegate.testConnection(databaseConfiguration);
    }

    public Connection getConnection(DatabaseConfiguration databaseConfiguration, boolean forceNewConnection)
            throws DatabaseServiceException {
        return delegate.getConnection(databaseConfiguration, forceNewConnection);
    }

    public void shutdown() {
        delegate.shutdown();
    }
}
