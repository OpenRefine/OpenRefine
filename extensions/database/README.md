This project is an OpenRefine extension for importing database data using JDBC.
For exporting to a database, other code can be found under folder `OpenRefine/main/src/com/google/refine/exporters/sql`

## JDBC architecture

The extension relies on JDBC 4 driver auto-discovery. Drivers are registered by
their standard service-provider metadata; the extension does not call
`Class.forName` or maintain a second driver registry. Common connection and
query lifecycle code is implemented by `JdbcConnectionManager` and
`JdbcDatabaseService`. Vendor classes only provide the URL policy and retain
small compatibility facades for the historical connection-manager APIs.

## Adding support for other database vendors

1. Add the driver as a reviewed, pinned dependency in `pom.xml` and ensure
   its JDBC service-provider metadata is present.
2. Add a small `JdbcDatabaseService` subclass with a stable database type and
   URL policy, then register it in `DatabaseService.DBType`.
3. Add the type and its defaults to
   `module/scripts/index/database-source-ui.js`.
4. Add focused tests for URL construction, connection validation, metadata,
   and query behavior.

Supporting arbitrary JDBC drivers would be a modest implementation change if
the driver is installed as a trusted extension: expose a registration API
containing a driver dependency, URL factory, and display metadata, then use
the existing shared JDBC service. It is not safe to accept a driver class,
driver JAR, or unrestricted JDBC URL from project input. A JDBC driver is
executable code and can read local files, make arbitrary network connections,
load native libraries, or alter data. URL properties can also enable
driver-specific features such as local-file access. Keep drivers
administrator-installed and allowlist URL schemes/properties; arbitrary
drivers therefore represent a significant additional security risk when
controlled by an untrusted user, but not a fundamentally new risk beyond
the existing database credentials and query access when controlled by a
trusted administrator.
