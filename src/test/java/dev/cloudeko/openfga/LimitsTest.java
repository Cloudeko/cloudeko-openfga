package dev.cloudeko.openfga;

import static dev.cloudeko.openfga.database.RunningDatabase.TIMEOUT;
import static org.assertj.core.api.Assertions.assertThat;

import dev.cloudeko.openfga.openfga.v1.ListObjectsRequest;
import dev.cloudeko.openfga.openfga.v1.ListUsersRequest;
import dev.cloudeko.openfga.openfga.v1.Object;
import dev.cloudeko.openfga.openfga.v1.UserTypeFilter;
import java.time.Duration;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@OpenFgaTest
class LimitsTest {

  private OpenFgaFixture fixture;
  private TestStore store;

  @BeforeEach
  void open(OpenFgaFixture fixture) throws TimeoutException {
    this.fixture = fixture;
    this.store = fixture.documents();
  }

  @Test
  void listsObjectsUpToTheMostResults() throws TimeoutException {
    assertThat(fixture.serve(new OpenFgaServiceOptions().withListObjects(2, Duration.ofSeconds(3)))
        .listObjects(ListObjectsRequest.newBuilder().setStoreId(store.id()).setUser("user:anne").setRelation("viewer")
            .setType("doc").build())
        .await(TIMEOUT).getObjectsList()).hasSize(2).isSubsetOf("doc:memo", "doc:plan", "doc:wiki");
  }

  @Test
  void listsUsersUpToTheMostResults() throws TimeoutException {
    assertThat(fixture.serve(new OpenFgaServiceOptions().withListUsers(2, Duration.ofSeconds(3)))
        .listUsers(ListUsersRequest.newBuilder().setStoreId(store.id()).setObject(Object.newBuilder().setType("doc")
            .setId("plan")).setRelation("viewer").addUserFilters(UserTypeFilter.newBuilder().setType("user")).build())
        .await(TIMEOUT).getUsersList()).hasSize(2);
  }
}
