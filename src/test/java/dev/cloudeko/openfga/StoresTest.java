package dev.cloudeko.openfga;

import static dev.cloudeko.openfga.database.RunningDatabase.TIMEOUT;
import static org.assertj.core.api.Assertions.assertThat;

import com.google.protobuf.Int32Value;
import com.google.protobuf.util.Timestamps;
import dev.cloudeko.openfga.openfga.v1.CreateStoreRequest;
import dev.cloudeko.openfga.openfga.v1.CreateStoreResponse;
import dev.cloudeko.openfga.openfga.v1.DeleteStoreRequest;
import dev.cloudeko.openfga.openfga.v1.GetStoreRequest;
import dev.cloudeko.openfga.openfga.v1.GetStoreResponse;
import dev.cloudeko.openfga.openfga.v1.ListStoresRequest;
import dev.cloudeko.openfga.openfga.v1.ListStoresResponse;
import dev.cloudeko.openfga.openfga.v1.OpenFGAServiceGrpcClient;
import dev.cloudeko.openfga.openfga.v1.Store;
import dev.cloudeko.openfga.openfga.v1.UpdateStoreRequest;
import dev.cloudeko.openfga.openfga.v1.UpdateStoreResponse;
import io.vertx.grpc.common.GrpcStatus;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@OpenFgaTest
class StoresTest {

  private OpenFgaFixture fixture;
  private OpenFGAServiceGrpcClient fga;

  @BeforeEach
  void open(OpenFgaFixture fixture) {
    this.fixture = fixture;
    this.fga = fixture.client();
  }

  private CreateStoreResponse create(String name) throws TimeoutException {
    return fga.createStore(CreateStoreRequest.newBuilder().setName(name).build()).await(TIMEOUT);
  }

  private GetStoreResponse get(String id) throws TimeoutException {
    return fga.getStore(GetStoreRequest.newBuilder().setStoreId(id).build()).await(TIMEOUT);
  }

  @Test
  void createsAndGetsAStore() throws TimeoutException {
    CreateStoreResponse created = create("documents");
    GetStoreResponse store = get(created.getId());
    assertThat(created.getId()).matches("[0-9A-HJKMNP-TV-Z]{26}");
    assertThat(created.getUpdatedAt()).isEqualTo(created.getCreatedAt());
    assertThat(store.getName()).isEqualTo("documents");
    assertThat(store.getCreatedAt()).isEqualTo(created.getCreatedAt());
  }

  @Test
  void listsTheStoresPageByPage() throws TimeoutException {
    List<String> ids = List.of(create("first").getId(), create("second").getId(), create("third").getId());
    List<String> listed = new ArrayList<>();
    String token = "";
    do {
      ListStoresResponse page = fga.listStores(ListStoresRequest.newBuilder().setPageSize(Int32Value.of(2))
          .setContinuationToken(token).build()).await(TIMEOUT);
      page.getStoresList().forEach(store -> listed.add(store.getId()));
      token = page.getContinuationToken();
    } while (!token.isEmpty());
    assertThat(listed).containsExactlyElementsOf(ids);
  }

  @Test
  void listsTheStoresOfAName() throws TimeoutException {
    create("first");
    String second = create("second").getId();
    assertThat(
        fga.listStores(ListStoresRequest.newBuilder().setName("second").build()).await(TIMEOUT).getStoresList())
        .extracting(Store::getId).containsExactly(second);
  }

  @Test
  void renamesAStore() throws TimeoutException {
    String id = create("documents").getId();
    fga.updateStore(UpdateStoreRequest.newBuilder().setStoreId(id).setName("records").build()).await(TIMEOUT);
    assertThat(get(id).getName()).isEqualTo("records");
  }

  @Test
  void movesTheUpdateTimeOfARenamedStore() throws TimeoutException {
    CreateStoreResponse created = create("documents");
    fixture.vertx().timer(10).await(TIMEOUT);
    UpdateStoreResponse renamed = fga.updateStore(UpdateStoreRequest.newBuilder().setStoreId(created.getId())
        .setName("records").build()).await(TIMEOUT);
    assertThat(Timestamps.compare(renamed.getUpdatedAt(), created.getUpdatedAt())).isPositive();
    assertThat(renamed.getCreatedAt()).isEqualTo(created.getCreatedAt());
  }

  @Test
  void deletesAStore() throws TimeoutException {
    String id = create("documents").getId();
    fga.deleteStore(DeleteStoreRequest.newBuilder().setStoreId(id).build()).await(TIMEOUT);
    fga.deleteStore(DeleteStoreRequest.newBuilder().setStoreId(id).build()).await(TIMEOUT);
    fixture.assertStatus(GrpcStatus.NOT_FOUND, () -> fga.getStore(GetStoreRequest.newBuilder().setStoreId(id)
        .build()));
    assertThat(fga.listStores(ListStoresRequest.getDefaultInstance()).await(TIMEOUT).getStoresList()).isEmpty();
    fixture.assertStatus(GrpcStatus.NOT_FOUND, () -> fga.updateStore(UpdateStoreRequest.newBuilder().setStoreId(id)
        .setName("records").build()));
  }

  @ParameterizedTest
  @ValueSource(strings = { "", "ab", "a name that is longer than the sixty four characters that a store name may have" })
  void refusesANameThatOpenFgaDoesNotAllow(String name) {
    fixture.assertStatus(GrpcStatus.INVALID_ARGUMENT, () -> fga.createStore(CreateStoreRequest.newBuilder()
        .setName(name).build()));
  }

  @ParameterizedTest
  @ValueSource(strings = { "", "unknown", "01ARZ3NDEKTSV4RRFFQ69G5FA" })
  void refusesAStoreIdThatIsNotAUlid(String id) {
    fixture.assertStatus(GrpcStatus.INVALID_ARGUMENT, () -> fga.getStore(GetStoreRequest.newBuilder().setStoreId(id)
        .build()));
  }
}
