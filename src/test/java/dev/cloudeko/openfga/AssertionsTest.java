package dev.cloudeko.openfga;

import static dev.cloudeko.openfga.database.RunningDatabase.TIMEOUT;
import static org.assertj.core.api.Assertions.assertThat;

import dev.cloudeko.openfga.openfga.v1.Assertion;
import dev.cloudeko.openfga.openfga.v1.AssertionTupleKey;
import dev.cloudeko.openfga.openfga.v1.OpenFGAServiceGrpcClient;
import dev.cloudeko.openfga.openfga.v1.ReadAssertionsRequest;
import dev.cloudeko.openfga.openfga.v1.WriteAssertionsRequest;
import io.vertx.grpc.common.GrpcStatus;
import java.util.List;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@OpenFgaTest
class AssertionsTest {

  private OpenFgaFixture fixture;
  private OpenFGAServiceGrpcClient fga;
  private TestStore store;

  @BeforeEach
  void open(OpenFgaFixture fixture) throws TimeoutException {
    this.fixture = fixture;
    this.fga = fixture.client();
    this.store = fixture.store(Documents.MODEL);
  }

  private Assertion assertion(String user, String relation, String object, boolean expectation) {
    return Assertion.newBuilder().setTupleKey(AssertionTupleKey.newBuilder().setUser(user).setRelation(relation)
        .setObject(object)).setExpectation(expectation).build();
  }

  private WriteAssertionsRequest write(List<Assertion> assertions) {
    return WriteAssertionsRequest.newBuilder().setStoreId(store.id()).setAuthorizationModelId(store.model())
        .addAllAssertions(assertions).build();
  }

  private List<Assertion> read() throws TimeoutException {
    return fga.readAssertions(ReadAssertionsRequest.newBuilder().setStoreId(store.id())
        .setAuthorizationModelId(store.model()).build()).await(TIMEOUT).getAssertionsList();
  }

  @Test
  void readsTheAssertionsInPlaceOfThoseBefore() throws TimeoutException {
    assertThat(read()).isEmpty();
    fga.writeAssertions(write(List.of(assertion("user:anne", "viewer", "doc:1", true)))).await(TIMEOUT);
    List<Assertion> assertions = List.of(assertion("user:beth", "reader", "doc:1", false),
        assertion("user:anne", "viewer", "doc:2", true).toBuilder().addContextualTuples(fixture.tuple(
            "doc:2#viewer@user:anne")).build());
    fga.writeAssertions(write(assertions)).await(TIMEOUT);
    assertThat(read()).containsExactlyElementsOf(assertions);
  }

  @Test
  void refusesAnAssertionThatTheModelDoesNotAllow() {
    fixture.assertStatus(GrpcStatus.INVALID_ARGUMENT, () -> fga.writeAssertions(write(List.of(assertion(
        "user:anne", "viewers", "doc:1", true)))));
  }
}
