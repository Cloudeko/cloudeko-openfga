package dev.cloudeko.openfga;

import static dev.cloudeko.openfga.database.RunningDatabase.TIMEOUT;

import dev.cloudeko.openfga.openfga.v1.TupleKey;
import dev.cloudeko.openfga.openfga.v1.WriteRequest;
import dev.cloudeko.openfga.openfga.v1.WriteRequestWrites;
import java.util.List;
import java.util.concurrent.TimeoutException;
import java.util.stream.Stream;

final class TestStore {

  private final OpenFgaFixture fixture;
  private final String id;
  private String model = "";

  TestStore(OpenFgaFixture fixture, String id) {
    this.fixture = fixture;
    this.id = id;
  }

  String id() {
    return id;
  }

  String model() {
    return model;
  }

  String writeModel(String dsl) throws TimeoutException {
    model = fixture.client().writeAuthorizationModel(fixture.model(id, dsl)).await(TIMEOUT)
        .getAuthorizationModelId();
    return model;
  }

  void write(String... tuples) throws TimeoutException {
    write(Stream.of(tuples).map(fixture::tuple).toList());
  }

  void write(List<TupleKey> tuples) throws TimeoutException {
    fixture.client().write(WriteRequest.newBuilder().setStoreId(id).setWrites(WriteRequestWrites.newBuilder()
        .addAllTupleKeys(tuples)).build()).await(TIMEOUT);
  }
}
