
package com.google.refine.extension.database.sqlite;

import com.google.refine.extension.database.DatabaseConfiguration;
import com.google.refine.extension.database.JdbcConnectionManager;
import com.google.refine.extension.database.JdbcDatabaseService;

public final class SQLiteDatabaseService extends JdbcDatabaseService {

    public static final String DB_NAME = "sqlite";
    public static final String DB_DRIVER = org.sqlite.JDBC.class.getCanonicalName();

    private static final SQLiteDatabaseService INSTANCE = new SQLiteDatabaseService();

    private SQLiteDatabaseService() {
    }

    public static SQLiteDatabaseService getInstance() {
        return INSTANCE;
    }

    @Override
    protected JdbcConnectionManager getConnectionManager() {
        return SQLiteConnectionManager.getInstance().getDelegate();
    }

    @Override
    protected String getDatabaseUrl(DatabaseConfiguration dbConfig) {
        return SQLiteConnectionManager.getDatabaseUrl(dbConfig);
    }
}
