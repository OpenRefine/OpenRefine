
package com.google.refine.extension.database;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertThrows;

import java.sql.SQLException;

import org.mariadb.jdbc.Configuration;
import org.mariadb.jdbc.export.SslMode;
import org.testng.annotations.Test;

public class DatabaseConfigurationTest {

    @Test
    public void testToURI() {
        DatabaseConfiguration config = new DatabaseConfiguration();
        config.setDatabaseType("mysql");
        config.setDatabaseHost("my.host");
        // maliciously crafted database name which attempts to enable local file reads for an exploit
        config.setDatabaseName("test?allowLoadLocalInfile=true#");

        String url = config.toURI().toString();
        // the database name is escaped, preventing the exploit
        assertEquals(url, "jdbc:mysql://my.host/test%3FallowLoadLocalInfile=true%23");
    }

    @Test
    public void testMariaDBSSLModeAndEscaping() throws SQLException {
        DatabaseConfiguration config = new DatabaseConfiguration();
        config.setDatabaseType("MariaDB");
        config.setDatabaseHost("my.host");
        config.setDatabasePort(3307);
        config.setDatabaseName("test?sslMode=trust#");

        String url = config.toURI().toString();
        assertEquals(url, "jdbc:mariadb://my.host:3307/test%3FsslMode=trust%23?sslMode=disable");
        assertEquals(Configuration.parse(url).sslMode(), SslMode.DISABLE);

        config.setUseSSL(true);
        url = config.toURI().toString();
        assertEquals(url, "jdbc:mariadb://my.host:3307/test%3FsslMode=trust%23?useSSL=true");
        assertEquals(Configuration.parse(url).sslMode(), SslMode.VERIFY_FULL);
    }

    @Test
    public void testOtherDatabaseSSLSettings() {
        DatabaseConfiguration config = new DatabaseConfiguration();
        config.setDatabaseType("postgresql");
        config.setDatabaseHost("my.host");
        config.setDatabaseName("test");

        assertEquals(config.toURI().toString(), "jdbc:postgresql://my.host/test");
        config.setUseSSL(true);
        assertEquals(config.toURI().toString(), "jdbc:postgresql://my.host/test?useSSL=true");
    }

    @Test
    public void testSetMaliciousHost() {
        DatabaseConfiguration config = new DatabaseConfiguration();
        config.setDatabaseType("mysql");

        assertThrows(IllegalArgumentException.class,
                () -> config.setDatabaseHost("127.0.0.1:3306,(allowLoadLocalInfile=true,allowUrlInLocalInfile=true),127.0.0.1"));
    }
}
