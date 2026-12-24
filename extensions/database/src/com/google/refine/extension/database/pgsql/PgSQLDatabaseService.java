
package com.google.refine.extension.database.pgsql;

import com.google.refine.extension.database.DatabaseConfiguration;
import com.google.refine.extension.database.JdbcConnectionManager;
import com.google.refine.extension.database.JdbcDatabaseService;

public final class PgSQLDatabaseService extends JdbcDatabaseService {

    public static final String DB_NAME = "postgresql";
    public static final String DB_DRIVER = org.postgresql.Driver.class.getCanonicalName();

    private static final PgSQLDatabaseService INSTANCE = new PgSQLDatabaseService();

    private PgSQLDatabaseService() {
    }

    public static PgSQLDatabaseService getInstance() {
        return INSTANCE;
    }

    @Override
    protected JdbcConnectionManager getConnectionManager() {
        return PgSQLConnectionManager.getInstance().getDelegate();
    }

    @Override
    protected String getDatabaseUrl(DatabaseConfiguration dbConfig) {
        return super.getDatabaseUrl(dbConfig) + "?useSSL=" + dbConfig.isUseSSL();
    }
}
