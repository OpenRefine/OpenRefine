
package com.google.refine.extension.database.mysql;

import java.sql.Connection;

import com.google.refine.extension.database.DatabaseConfiguration;
import com.google.refine.extension.database.DatabaseServiceException;
import com.google.refine.extension.database.JdbcConnectionManager;

/**
 * Compatibility facade for the shared JDBC connection manager.
 */
public final class MySQLConnectionManager {

    private static final MySQLConnectionManager INSTANCE = new MySQLConnectionManager();

    private final JdbcConnectionManager delegate = new JdbcConnectionManager(
            "MySQLConnectionManager", config -> config.toURI().toString(), true);

    private MySQLConnectionManager() {
    }

    public static MySQLConnectionManager getInstance() {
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
