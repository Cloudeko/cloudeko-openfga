# Create the tables

Cloudeko OpenFGA keeps its data in five tables of your database: `openfga_store`, `openfga_authorization_model`,
`openfga_tuple`, `openfga_changelog` and `openfga_assertion`. The `cloudeko-openfga` JAR contains the migrations that create
them, under `cloudeko/openfga/migration`, one folder per version. [Cloudeko Schema](https://github.com/cloudeko/cloudeko-schema) generates
these migrations from the protobuf messages in `cloudeko/openfga/v1/schema.proto`.

## Before you begin

- Add `cloudeko-openfga` to your dependencies. For more information, refer to [Get started](../get-started.md).
- Add Flyway and the Flyway module of your database, such as `flyway-database-postgresql`.

## Create the tables with Flyway

1. Find the folder name of your database:

   | Database   | Folder       |
   | ---------- | ------------ |
   | PostgreSQL | `postgresql` |
   | MariaDB    | `mariadb`    |
   | SQL Server | `sqlserver`  |
   | SQLite     | `sqlite`     |

2. Run the migrations of that folder with their own history table:

   ```java
   Flyway.configure()
       .dataSource("jdbc:postgresql://localhost:5432/app", "app", "secret")
       .locations("classpath:cloudeko/openfga/migration/**/postgresql")
       .table("openfga_schema_history")
       .baselineOnMigrate(true)
       .load()
       .migrate();
   ```

   The separate history table keeps the versions of Cloudeko OpenFGA apart from the versions of your migrations. Both use
   timestamps, and Flyway refuses a version that is older than the last one it applied.

   `baselineOnMigrate(true)` lets Flyway create that history table in a database that already has tables. The
   baseline version is `1`, which is older than every migration of Cloudeko OpenFGA, so Flyway still applies them all.

3. Run the migrations each time that your application starts, before you serve the service. Flyway applies only the
   migrations that a new version of Cloudeko OpenFGA adds.

## Create the tables with another tool

1. Extract the SQL files of your database from the `cloudeko-openfga` JAR:

   ```sh
   unzip -j cloudeko-openfga-0.1.0-SNAPSHOT.jar 'cloudeko/openfga/migration/*/postgresql/*.sql' -d migrations
   ```

2. Add the files to your migration tool in the order of their names. Each name is a version, such as
   `V20261111115453.sql`.

> [!CAUTION]
> Do not edit the files. A later version of Cloudeko OpenFGA adds migrations that expect the tables as these files create
> them.

> [!NOTE]
> Every table, primary key and index of Cloudeko OpenFGA starts with `openfga_`, so the tables can share a database with
> the tables of your application.

## Verify

Query the tuple table. It exists and is empty:

```sql
SELECT count(*) FROM openfga_tuple;
```

```txt output
 count
-------
     0
```

## Next steps

- [Serve the service](serve-the-service.md)
- [Tables](../reference/tables.md)
