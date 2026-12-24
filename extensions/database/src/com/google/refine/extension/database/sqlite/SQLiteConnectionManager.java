
package com.google.refine.extension.database.sqlite;

import java.io.File;
import java.net.URI;
import java.net.URISyntaxException;
import java.sql.Connection;

import com.google.refine.extension.database.DatabaseConfiguration;
import com.google.refine.extension.database.DatabaseServiceException;
import com.google.refine.extension.database.JdbcConnectionManager;

public final class SQLiteConnectionManager {

    private static final SQLiteConnectionManager INSTANCE = new SQLiteConnectionManager();

    private final JdbcConnectionManager delegate = new JdbcConnectionManager(
            "SQLiteConnectionManager", SQLiteConnectionManager::getDatabaseUrl, false);

    private SQLiteConnectionManager() {
    }

    static String getDatabaseUrl(DatabaseConfiguration dbConfig) {
        String dbPath = dbConfig.getDatabaseName();
        if (dbPath.contains("?")) {
            throw new IllegalArgumentException("Paths to SQLite databases are not allowed to contain '?'");
        }
        if (dbPath.startsWith("//") || dbPath.startsWith("\\\\") || dbPath.startsWith("\\/")
                || dbPath.startsWith("/\\")) {
            throw new IllegalArgumentException("File path starts with illegal prefix; only local files are accepted.");
        }
        if (!new File(dbPath).isFile()) {
            throw new IllegalArgumentException("File could not be read: " + dbPath);
        }
        try {
            URI uri = new URI(
                    "jdbc:" + dbConfig.getDatabaseType().toLowerCase(),
                    dbPath + "?open_mode=1&limit_attached=0",
                    null);
            return uri.toASCIIString();
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException(e);
        }
    }

    public static SQLiteConnectionManager getInstance() {
        return INSTANCE;
    }

    JdbcConnectionManager getDelegate() {
        return delegate;
    }

    public boolean testConnection(DatabaseConfiguration dbConfig) throws DatabaseServiceException {
        return delegate.testConnection(dbConfig);
    }

    public Connection getConnection(DatabaseConfiguration databaseConfiguration) throws DatabaseServiceException {
        return delegate.getConnection(databaseConfiguration, true);
    }

    /**
     * @deprecated Connections are owned by callers and should be closed directly.
     */
    @Deprecated(since = "3.10")
    public void shutdown() {
        delegate.shutdown();
    }
}
