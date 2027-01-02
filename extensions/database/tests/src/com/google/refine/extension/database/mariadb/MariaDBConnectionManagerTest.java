
package com.google.refine.extension.database.mariadb;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.testng.Assert;
import org.testng.annotations.BeforeTest;
import org.testng.annotations.Test;

import com.google.refine.extension.database.DBExtensionTests;
import com.google.refine.extension.database.DatabaseConfiguration;
import com.google.refine.extension.database.DatabaseService;
import com.google.refine.extension.database.DatabaseServiceException;

@Test(groups = { "requiresMariaDB" })
public class MariaDBConnectionManagerTest extends DBExtensionTests {

    private DatabaseConfiguration testDbConfig;

    @BeforeTest
    public void beforeTest() {
        testDbConfig = getMariaDBDatabaseConfiguration();

//        testTable = mariaDbTestTable;
        // DBExtensionTestUtils.initTestData(testDbConfig);

        DatabaseService.DBType.registerDatabase(MariaDBDatabaseService.DB_NAME, MariaDBDatabaseService.getInstance());

    }

    @Test
    public void testTestConnection() throws DatabaseServiceException {
        boolean conn = MariaDBConnectionManager.getInstance().testConnection(testDbConfig);
        Assert.assertEquals(conn, true);
    }

    @Test
    public void testGetConnection() throws DatabaseServiceException {
        Connection conn = MariaDBConnectionManager.getInstance().getConnection(testDbConfig, true);
        Assert.assertNotNull(conn);
    }

    @Test
    public void testConnectionWithoutSSL() throws DatabaseServiceException, SQLException {
        try (Connection conn = MariaDBConnectionManager.getInstance().getConnection(testDbConfig, true);
                Statement statement = conn.createStatement();
                ResultSet result = statement.executeQuery("SHOW SESSION STATUS LIKE 'Ssl_cipher'")) {
            Assert.assertTrue(result.next());
            Assert.assertEquals(result.getString(2), "");
        }
    }

    @Test
    public void testInvalidCredentials() {
        DatabaseConfiguration config = getMariaDBDatabaseConfiguration();
        config.setDatabaseUser(config.getDatabaseUser() + "_invalid");
        Assert.assertThrows(DatabaseServiceException.class,
                () -> MariaDBConnectionManager.getInstance().getConnection(config, true));
    }

    @Test
    public void testShutdown() throws DatabaseServiceException, SQLException {
        Connection conn = MariaDBConnectionManager.getInstance().getConnection(testDbConfig, true);
        Assert.assertNotNull(conn);

        MariaDBConnectionManager.getInstance().shutdown();

        if (conn != null) {
            Assert.assertEquals(conn.isClosed(), true);
        }

    }

}
