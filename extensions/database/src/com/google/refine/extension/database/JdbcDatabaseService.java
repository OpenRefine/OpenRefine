/*
 * Copyright (c) 2026, OpenRefine contributors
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

package com.google.refine.extension.database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import java.util.function.Function;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.refine.extension.database.model.DatabaseColumn;
import com.google.refine.extension.database.model.DatabaseInfo;
import com.google.refine.extension.database.model.DatabaseRow;

public abstract class JdbcDatabaseService extends DatabaseService {

    protected final Logger logger;
    private final Function<DatabaseConfiguration, String> urlBuilder;

    protected JdbcDatabaseService(String loggerName, Function<DatabaseConfiguration, String> urlBuilder) {
        this.logger = LoggerFactory.getLogger(Objects.requireNonNull(loggerName, "loggerName"));
        this.urlBuilder = Objects.requireNonNull(urlBuilder, "urlBuilder");
    }

    protected Properties getConnectionProperties(DatabaseConfiguration dbConfig) {
        Properties props = new Properties();
        if (dbConfig.getDatabaseUser() != null) {
            props.setProperty("user", dbConfig.getDatabaseUser());
        }
        if (dbConfig.getDatabasePassword() != null) {
            props.setProperty("password", dbConfig.getDatabasePassword());
        }
        return props;
    }

    @Override
    public Connection getConnection(DatabaseConfiguration dbConfig) throws DatabaseServiceException {
        try {
            String dbUrl = urlBuilder.apply(dbConfig);
            Properties props = getConnectionProperties(dbConfig);
            Connection connection = props.isEmpty()
                    ? DriverManager.getConnection(dbUrl)
                    : DriverManager.getConnection(dbUrl, props);
            logger.debug("*** Acquired New connection for ::{} **** ", dbUrl);
            return connection;
        } catch (SQLException e) {
            logger.error("SQLException::Couldn't get a Connection!", e);
            throw new DatabaseServiceException(e);
        }
    }

    @Override
    public boolean testConnection(DatabaseConfiguration dbConfig) throws DatabaseServiceException {
        try (Connection conn = getConnection(dbConfig)) {
            return conn != null;
        } catch (SQLException e) {
            throw new DatabaseServiceException(e);
        }
    }

    @Override
    public DatabaseInfo connect(DatabaseConfiguration dbConfig) throws DatabaseServiceException {
        try (Connection connection = getConnection(dbConfig)) {
            return getDatabaseInfo(connection);
        } catch (SQLException e) {
            logger.error("SQLException::Couldn't connect!", e);
            throw new DatabaseServiceException(e);
        }
    }

    @Override
    public DatabaseInfo executeQuery(DatabaseConfiguration dbConfig, String query) throws DatabaseServiceException {
        try (Connection connection = getConnection(dbConfig);
                Statement statement = connection.createStatement();
                ResultSet queryResult = statement.executeQuery(query)) {
            DatabaseInfo dbInfo = new DatabaseInfo();
            dbInfo.setColumns(getColumnsList(queryResult));
            dbInfo.setRows(getRows(queryResult));
            return dbInfo;
        } catch (SQLException e) {
            logger.error("SQLException::Couldn't execute query!", e);
            throw new DatabaseServiceException(e);
        }
    }

    @Override
    public DatabaseInfo testQuery(DatabaseConfiguration dbConfig, String query) throws DatabaseServiceException {
        return executeQuery(dbConfig, query);
    }

    @Override
    public List<DatabaseColumn> getColumnsList(DatabaseConfiguration dbConfig, String query)
            throws DatabaseServiceException {
        try (Connection connection = getConnection(dbConfig);
                Statement statement = connection.createStatement();
                ResultSet queryResult = statement.executeQuery(query)) {
            return getColumnsList(queryResult);
        } catch (SQLException e) {
            logger.error("SQLException::Couldn't get columns!", e);
            throw new DatabaseServiceException(e);
        }
    }

    @Override
    public List<DatabaseRow> getRows(DatabaseConfiguration dbConfig, String query) throws DatabaseServiceException {
        try (Connection connection = getConnection(dbConfig);
                Statement statement = connection.createStatement();
                ResultSet queryResult = statement.executeQuery(query)) {
            return getRows(queryResult);
        } catch (SQLException e) {
            logger.error("SQLException::Couldn't get rows!", e);
            throw new DatabaseServiceException(e);
        }
    }
}
