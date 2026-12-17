package dev.cloudeko.openfga.database;

import dev.cloudeko.data.Driver;
import dev.cloudeko.data.sqlite.SqliteDriver;
import io.vertx.core.Vertx;
import io.vertx.jdbcclient.JDBCConnectOptions;
import io.vertx.jdbcclient.JDBCPool;
import io.vertx.sqlclient.Pool;
import io.vertx.sqlclient.PoolOptions;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class SqliteTestDatabase implements TestDatabase {

  @Override
  public String name() {
    return "SQLite";
  }

  private final String url;

  public SqliteTestDatabase() {
    try {
      Path file = Files.createTempFile("openfga", ".db");
      file.toFile().deleteOnExit();
      this.url = "jdbc:sqlite:" + file;
    } catch (IOException failed) {
      throw new UncheckedIOException(failed);
    }
  }

  @Override
  public Location start() {
    return new Location(url, null, null);
  }

  @Override
  public String migrations() {
    return "sqlite";
  }

  @Override
  public Driver driver() {
    return new SqliteDriver();
  }

  @Override
  public Pool pool(Vertx vertx) {
    return JDBCPool.pool(vertx, new JDBCConnectOptions().setJdbcUrl(url), new PoolOptions().setMaxSize(1));
  }
}
