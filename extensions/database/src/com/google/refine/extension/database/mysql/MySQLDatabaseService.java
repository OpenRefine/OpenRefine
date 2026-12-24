
package com.google.refine.extension.database.mysql;

import com.google.refine.extension.database.DatabaseConfiguration;
import com.google.refine.extension.database.JdbcConnectionManager;
import com.google.refine.extension.database.JdbcDatabaseService;

public final class MySQLDatabaseService extends JdbcDatabaseService {

    public static final String DB_NAME = "mysql";
    public static final String DB_DRIVER = com.mysql.cj.jdbc.Driver.class.getCanonicalName();

    private static final MySQLDatabaseService INSTANCE = new MySQLDatabaseService();

    private MySQLDatabaseService() {
    }

    public static MySQLDatabaseService getInstance() {
        return INSTANCE;
    }

    @Override
    protected JdbcConnectionManager getConnectionManager() {
        return MySQLConnectionManager.getInstance().getDelegate();
    }

    @Override
    protected String getDatabaseUrl(DatabaseConfiguration dbConfig) {
        return super.getDatabaseUrl(dbConfig) + "?useSSL=" + dbConfig.isUseSSL();
    }
}
