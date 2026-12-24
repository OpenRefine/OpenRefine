
package com.google.refine.extension.database.mariadb;

import com.google.refine.extension.database.DatabaseConfiguration;
import com.google.refine.extension.database.JdbcConnectionManager;
import com.google.refine.extension.database.JdbcDatabaseService;

public final class MariaDBDatabaseService extends JdbcDatabaseService {

    public static final String DB_NAME = "mariadb";
    public static final String DB_DRIVER = org.mariadb.jdbc.Driver.class.getCanonicalName();

    private static final MariaDBDatabaseService INSTANCE = new MariaDBDatabaseService();

    private MariaDBDatabaseService() {
    }

    public static MariaDBDatabaseService getInstance() {
        return INSTANCE;
    }

    @Override
    protected JdbcConnectionManager getConnectionManager() {
        return MariaDBConnectionManager.getInstance().getDelegate();
    }

    @Override
    protected String getDatabaseUrl(DatabaseConfiguration dbConfig) {
        return super.getDatabaseUrl(dbConfig) + "?useSSL=" + dbConfig.isUseSSL();
    }
}
