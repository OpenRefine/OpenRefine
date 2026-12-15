/*
 * Copyright (c) 2026, Mark G. Bilby (mgbilby)
 *        All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 * - Redistributions of source code must retain the above copyright notice, this
 *   list of conditions and the following disclaimer.
 * - Redistributions in binary form must reproduce the above copyright notice,
 *   this list of conditions and the following disclaimer in the documentation
 *   and/or other materials provided with the distribution.
 *
 * Neither the name of Google nor the names of its contributors may be used to
 * endorse or promote products derived from this software without specific
 * prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO,
 * THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR
 * PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR
 * CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 * EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 * PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS;
 * OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY,
 * WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR
 * OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF
 * ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */

package com.google.refine.extension.database.duckdb;

import static org.testng.Assert.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import org.testng.Assert;
import org.testng.annotations.BeforeTest;
import org.testng.annotations.Test;

import com.google.refine.extension.database.DBExtensionTests;
import com.google.refine.extension.database.DatabaseConfiguration;
import com.google.refine.extension.database.DatabaseService;
import com.google.refine.extension.database.DatabaseServiceException;
import com.google.refine.extension.database.model.DatabaseColumn;
import com.google.refine.extension.database.model.DatabaseInfo;
import com.google.refine.extension.database.model.DatabaseRow;

@Test(groups = { "requiresDuckDB" })
public class DuckDBDatabaseServiceTest extends DBExtensionTests {

    private DatabaseConfiguration testDbConfig;
    private String testTable;

    @BeforeTest
    public void beforeTest() throws DatabaseServiceException, SQLException {

        testDbConfig = getDuckDBDatabaseConfiguration();

        testTable = getDatabaseTestTable("duckdb", DEFAULT_DUCKDB_TEST_TABLE);

        DatabaseService.DBType.registerDatabase(DuckDBDatabaseService.DB_NAME, DuckDBDatabaseService.getInstance());
    }

    @Test
    public void testGetDatabaseUrl() {
        DuckDBDatabaseService duckDBDatabaseService = (DuckDBDatabaseService) DatabaseService
                .get(DuckDBDatabaseService.DB_NAME);
        String dbUrl = duckDBDatabaseService.getDatabaseUrl(testDbConfig);

        Assert.assertNotNull(dbUrl);
        Assert.assertEquals(dbUrl, "jdbc:duckdb:tests/resources/test_db.duckdb");
    }

    @Test
    public void testGetConnection() throws DatabaseServiceException, SQLException {

        DuckDBDatabaseService duckDBDatabaseService = (DuckDBDatabaseService) DatabaseService
                .get(DuckDBDatabaseService.DB_NAME);
        try (Connection conn = duckDBDatabaseService.getConnection(testDbConfig)) {
            Assert.assertNotNull(conn);
        }
    }

    @Test
    public void testGetDatabaseUrlWithSpaces() throws DatabaseServiceException, SQLException, IOException {
        Path tempDir = Files.createTempDirectory("duckdb path with spaces");
        Path dbFile = tempDir.resolve("my data.duckdb");
        try {
            Files.copy(Path.of(DEFAULT_DUCKDB_DB_NAME), dbFile);
            DatabaseConfiguration spacedConfig = new DatabaseConfiguration();
            spacedConfig.setDatabaseName(dbFile.toString());
            spacedConfig.setDatabaseType(DuckDBDatabaseService.DB_NAME);

            DuckDBDatabaseService duckDBDatabaseService = (DuckDBDatabaseService) DatabaseService
                    .get(DuckDBDatabaseService.DB_NAME);

            Assert.assertEquals(duckDBDatabaseService.getDatabaseUrl(spacedConfig), "jdbc:duckdb:" + dbFile);

            try (Connection conn = duckDBDatabaseService.getConnection(spacedConfig);
                    Statement stmt = conn.createStatement();
                    ResultSet resultSet = stmt.executeQuery("SELECT count(*) FROM " + testTable)) {
                Assert.assertTrue(resultSet.next());
                Assert.assertTrue(resultSet.getInt(1) > 0);
            }
        } finally {
            Files.deleteIfExists(dbFile);
            Files.deleteIfExists(tempDir);
        }
    }

    /*
     * A semicolon would let the path append JDBC options such as duckdb.read_only=false, which take precedence over the
     * properties supplied to the driver
     */
    @Test
    public void testGetConnectionWithSemicolon() throws IOException {
        Path dbFile = Files.createTempFile("test_db", ";duckdb.read_only=false");
        try {
            DatabaseConfiguration semicolonConfig = new DatabaseConfiguration();
            semicolonConfig.setDatabaseName(dbFile.toString());
            semicolonConfig.setDatabaseType(DuckDBDatabaseService.DB_NAME);

            assertThrows(IllegalArgumentException.class,
                    () -> DuckDBDatabaseService.getInstance().getConnection(semicolonConfig));
        } finally {
            Files.deleteIfExists(dbFile);
        }
    }

    /*
     * Read-only mode still allows writes outside the database, so external file access is disabled
     */
    @Test
    public void testExternalAccessDisabled() throws DatabaseServiceException, SQLException, IOException {
        Path outputFile = Files.createTempFile("duckdb", ".csv");
        Files.delete(outputFile);
        try {
            DuckDBDatabaseService duckDBDatabaseService = (DuckDBDatabaseService) DatabaseService
                    .get(DuckDBDatabaseService.DB_NAME);
            try (Connection conn = duckDBDatabaseService.getConnection(testDbConfig);
                    Statement stmt = conn.createStatement()) {
                assertThrows(SQLException.class,
                        () -> stmt.execute("COPY (SELECT * FROM " + testTable + ") TO '" + outputFile + "'"));
            }
            Assert.assertFalse(Files.exists(outputFile));
        } finally {
            Files.deleteIfExists(outputFile);
        }
    }

    /*
     * We don't allow loading extensions because that executes arbitrary code
     */
    @Test(expectedExceptions = IllegalArgumentException.class)
    public void testGetConnectionWithExtensions() throws DatabaseServiceException {
        DatabaseConfiguration testDbConfigWithExtensions = new DatabaseConfiguration();
        testDbConfigWithExtensions.setDatabaseName("test_db.duckdb?allow_unsigned_extensions=true");
        testDbConfigWithExtensions.setDatabaseType(DuckDBDatabaseService.DB_NAME);

        DuckDBDatabaseService duckDBDatabaseService = (DuckDBDatabaseService) DatabaseService
                .get(DuckDBDatabaseService.DB_NAME);
        duckDBDatabaseService.getConnection(testDbConfigWithExtensions);
    }

    /*
     * We don't allow loading a remote DuckDB file to make remote code execution harder
     */
    @Test(expectedExceptions = IllegalArgumentException.class)
    public void testGetConnectionWithRemoteFile() throws DatabaseServiceException {
        DatabaseConfiguration testDbConfigWithExtensions = new DatabaseConfiguration();
        testDbConfigWithExtensions
                .setDatabaseName("https://github.com/duckdb/duckdb/raw/main/test/sqlite_scanner/sqlite.db");
        testDbConfigWithExtensions.setDatabaseType(DuckDBDatabaseService.DB_NAME);

        DuckDBDatabaseService duckDBDatabaseService = (DuckDBDatabaseService) DatabaseService
                .get(DuckDBDatabaseService.DB_NAME);
        duckDBDatabaseService.getConnection(testDbConfigWithExtensions);
    }

    @Test
    public void testTestConnection() throws DatabaseServiceException {
        DuckDBDatabaseService duckDBDatabaseService = (DuckDBDatabaseService) DatabaseService
                .get(DuckDBDatabaseService.DB_NAME);

        boolean result = duckDBDatabaseService.testConnection(testDbConfig);
        Assert.assertTrue(result);
    }

    @Test
    public void testConnect() throws DatabaseServiceException {

        DuckDBDatabaseService duckDBDatabaseService = (DuckDBDatabaseService) DatabaseService
                .get(DuckDBDatabaseService.DB_NAME);
        DatabaseInfo databaseInfo = duckDBDatabaseService.connect(testDbConfig);
        Assert.assertNotNull(databaseInfo);
    }

    @Test
    public void testExecuteQuery() throws DatabaseServiceException {
        DuckDBDatabaseService duckDBDatabaseService = (DuckDBDatabaseService) DatabaseService
                .get(DuckDBDatabaseService.DB_NAME);
        DatabaseInfo databaseInfo = duckDBDatabaseService.testQuery(testDbConfig, "SELECT * FROM " + testTable);

        Assert.assertNotNull(databaseInfo);
    }

    @Test
    public void testBuildLimitQuery() {
        DuckDBDatabaseService duckDBDatabaseService = (DuckDBDatabaseService) DatabaseService
                .get(DuckDBDatabaseService.DB_NAME);
        String limitQuery = duckDBDatabaseService.buildLimitQuery(100, 0, "SELECT * FROM " + testTable);
        Assert.assertNotNull(limitQuery);
        Assert.assertEquals(limitQuery,
                "SELECT * FROM (SELECT * FROM " + testTable + ") data LIMIT " + 100 + " OFFSET " + 0 + ";");
    }

    @Test
    public void testGetRows() throws DatabaseServiceException {
        DuckDBDatabaseService duckDBDatabaseService = (DuckDBDatabaseService) DatabaseService
                .get(DuckDBDatabaseService.DB_NAME);
        List<DatabaseRow> dbRows = duckDBDatabaseService.getRows(testDbConfig, "SELECT * FROM " + testTable);

        Assert.assertNotNull(dbRows);
    }

    @Test
    public void testGetInstance() {
        DuckDBDatabaseService instance = DuckDBDatabaseService.getInstance();
        Assert.assertNotNull(instance);
    }

    @Test
    public void testGetColumns() throws DatabaseServiceException {
        List<DatabaseColumn> dbColumns;

        DuckDBDatabaseService duckDBDatabaseService = (DuckDBDatabaseService) DatabaseService
                .get(DuckDBDatabaseService.DB_NAME);

        dbColumns = duckDBDatabaseService.getColumns(testDbConfig, "SELECT * FROM " + testTable);

        Assert.assertNotNull(dbColumns);
    }
}
