package dev.cloudeko.openfga.database;

import dev.cloudeko.data.Driver;
import dev.cloudeko.data.postgres.PostgresDriver;
import io.vertx.core.Vertx;
import io.vertx.pgclient.PgBuilder;
import io.vertx.pgclient.PgConnectOptions;
import io.vertx.sqlclient.Pool;
import org.testcontainers.postgresql.PostgreSQLContainer;

public final class PostgresTestDatabase implements TestDatabase {

  @Override
  public String name() {
    return "PostgreSQL";
  }

  private static final PostgreSQLContainer CONTAINER = new PostgreSQLContainer(
      System.getProperty("cloudeko.openfga.test.postgres.image", "postgres:17-alpine"));

  @Override
  public Location start() {
    CONTAINER.start();
    return new Location(CONTAINER.getJdbcUrl(), CONTAINER.getUsername(), CONTAINER.getPassword());
  }

  @Override
  public String migrations() {
    return "postgresql";
  }

  @Override
  public Driver driver() {
    return new PostgresDriver();
  }

  @Override
  public Pool pool(Vertx vertx) {
    return PgBuilder.pool().connectingTo(new PgConnectOptions().setHost(CONTAINER.getHost())
        .setPort(CONTAINER.getMappedPort(5432)).setDatabase(CONTAINER.getDatabaseName())
        .setUser(CONTAINER.getUsername()).setPassword(CONTAINER.getPassword())).using(vertx).build();
  }
}
