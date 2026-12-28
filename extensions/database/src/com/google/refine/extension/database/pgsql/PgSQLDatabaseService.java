
package com.google.refine.extension.database.pgsql;

import com.google.refine.extension.database.DatabaseConfiguration;
import com.google.refine.extension.database.JdbcDatabaseService;

public final class PgSQLDatabaseService extends JdbcDatabaseService {

    public static final String DB_NAME = "postgresql";
    private static final PgSQLDatabaseService INSTANCE = new PgSQLDatabaseService();

    private PgSQLDatabaseService() {
        super("PgSQLDatabaseService", config -> config.toURI().toString());
    }

    public static PgSQLDatabaseService getInstance() {
        return INSTANCE;
    }

    @Override
    protected String getDatabaseUrl(DatabaseConfiguration dbConfig) {
        return super.getDatabaseUrl(dbConfig) + "?useSSL=" + dbConfig.isUseSSL();
    }
}
