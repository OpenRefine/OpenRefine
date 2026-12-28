
package com.google.refine.extension.database.mariadb;

import com.google.refine.extension.database.DatabaseConfiguration;
import com.google.refine.extension.database.JdbcDatabaseService;

public final class MariaDBDatabaseService extends JdbcDatabaseService {

    public static final String DB_NAME = "mariadb";
    private static final MariaDBDatabaseService INSTANCE = new MariaDBDatabaseService();

    private MariaDBDatabaseService() {
        super("MariaDBDatabaseService", config -> config.toURI().toString());
    }

    public static MariaDBDatabaseService getInstance() {
        return INSTANCE;
    }

    @Override
    protected String getDatabaseUrl(DatabaseConfiguration dbConfig) {
        return super.getDatabaseUrl(dbConfig) + "?useSSL=" + dbConfig.isUseSSL();
    }
}
