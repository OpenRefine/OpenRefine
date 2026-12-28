
package com.google.refine.extension.database.mysql;

import com.google.refine.extension.database.DatabaseConfiguration;
import com.google.refine.extension.database.JdbcDatabaseService;

public final class MySQLDatabaseService extends JdbcDatabaseService {

    public static final String DB_NAME = "mysql";
    private static final MySQLDatabaseService INSTANCE = new MySQLDatabaseService();

    private MySQLDatabaseService() {
        super("MySQLDatabaseService", config -> config.toURI().toString());
    }

    public static MySQLDatabaseService getInstance() {
        return INSTANCE;
    }

    @Override
    protected String getDatabaseUrl(DatabaseConfiguration dbConfig) {
        return super.getDatabaseUrl(dbConfig) + "?useSSL=" + dbConfig.isUseSSL();
    }
}
