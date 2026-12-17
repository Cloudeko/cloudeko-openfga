/**
 * The OpenFGA service on Vert.x and a SQL database. The JAR contains cel-java, protoc-gen-validate, RE2/J and the
 * Google API annotations under {@code dev.cloudeko.openfga.shaded}, so that they need no modules of their own.
 */
module dev.cloudeko.openfga {
  requires transitive com.google.protobuf;
  requires transitive dev.cloudeko.data;
  requires transitive io.vertx.core;
  requires transitive io.vertx.grpc.client;
  requires transitive io.vertx.grpc.common;
  requires transitive io.vertx.grpc.server;
  requires transitive io.vertx.sql.client;
  requires com.google.common;
  requires dev.cloudeko.aip.api;
  requires dev.cloudeko.data.protobuf;
  requires dev.cloudeko.schema.protobuf;
  requires com.google.protobuf.util;

  exports dev.cloudeko.openfga;
  exports dev.cloudeko.openfga.openfga.v1;

  opens dev.cloudeko.openfga.schema.v1 to com.google.protobuf;
}
