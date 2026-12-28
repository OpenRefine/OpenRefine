
package com.google.refine.extension.database.sqlite;

import java.io.File;
import java.net.URI;
import java.net.URISyntaxException;

import com.google.refine.extension.database.DatabaseConfiguration;
import com.google.refine.extension.database.JdbcDatabaseService;

public final class SQLiteDatabaseService extends JdbcDatabaseService {

    public static final String DB_NAME = "sqlite";
    private static final SQLiteDatabaseService INSTANCE = new SQLiteDatabaseService();

    private SQLiteDatabaseService() {
        super("SQLiteDatabaseService", SQLiteDatabaseService::buildSQLiteUrl);
    }

    public static SQLiteDatabaseService getInstance() {
        return INSTANCE;
    }

    @Override
    protected String getDatabaseUrl(DatabaseConfiguration dbConfig) {
        return buildSQLiteUrl(dbConfig);
    }

    private static String buildSQLiteUrl(DatabaseConfiguration dbConfig) {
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
}
