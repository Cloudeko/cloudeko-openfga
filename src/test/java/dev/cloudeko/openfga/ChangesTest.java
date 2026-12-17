package dev.cloudeko.openfga;

import static dev.cloudeko.database.filter.Filter.eq;
import static dev.cloudeko.openfga.database.RunningDatabase.TIMEOUT;
import static org.assertj.core.api.Assertions.assertThat;

import com.google.protobuf.Int32Value;
import com.google.protobuf.Timestamp;
import dev.cloudeko.data.Table;
import dev.cloudeko.openfga.openfga.v1.OpenFGAServiceGrpcClient;
import dev.cloudeko.openfga.openfga.v1.ReadChangesRequest;
import dev.cloudeko.openfga.openfga.v1.ReadChangesResponse;
import dev.cloudeko.openfga.openfga.v1.TupleChange;
import dev.cloudeko.openfga.openfga.v1.TupleKeyWithoutCondition;
import dev.cloudeko.openfga.openfga.v1.TupleOperation;
import dev.cloudeko.openfga.openfga.v1.WriteRequest;
import dev.cloudeko.openfga.openfga.v1.WriteRequestDeletes;
import dev.cloudeko.openfga.schema.v1.Tables;
import io.vertx.grpc.common.GrpcStatus;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@OpenFgaTest
class ChangesTest {

  private static final long MOMENT = 10;

  private OpenFgaFixture fixture;
  private OpenFGAServiceGrpcClient fga;
  private TestStore store;

  @BeforeEach
  void open(OpenFgaFixture fixture) throws TimeoutException {
    this.fixture = fixture;
    this.fga = fixture.client();
    this.store = fixture.store(Documents.MODEL);
    store.write("doc:1#viewer@user:anne", "folder:1#viewer@user:anne");
    fga.write(WriteRequest.newBuilder().setStoreId(store.id()).setDeletes(WriteRequestDeletes.newBuilder()
        .addTupleKeys(TupleKeyWithoutCondition.newBuilder().setObject("doc:1").setRelation("viewer")
            .setUser("user:anne")))
        .build()).await(TIMEOUT);
  }

  private ReadChangesResponse changes(String type, String token) throws TimeoutException {
    return fga.readChanges(ReadChangesRequest.newBuilder().setStoreId(store.id()).setType(type)
        .setPageSize(Int32Value.of(2)).setContinuationToken(token).build()).await(TIMEOUT);
  }

  private String text(TupleChange change) {
    return change.getOperation().name() + " " + fixture.text(change.getTupleKey());
  }

  @Test
  void readsTheChangesInTheOrderTheyCommitted() throws TimeoutException {
    List<String> read = new ArrayList<>();
    ReadChangesResponse page = changes("", "");
    page.getChangesList().forEach(change -> read.add(text(change)));
    ReadChangesResponse next = changes("", page.getContinuationToken());
    next.getChangesList().forEach(change -> read.add(text(change)));
    assertThat(read).containsExactly("TUPLE_OPERATION_WRITE doc:1#viewer@user:anne",
        "TUPLE_OPERATION_WRITE folder:1#viewer@user:anne", "TUPLE_OPERATION_DELETE doc:1#viewer@user:anne");
    assertThat(changes("", next.getContinuationToken()).getContinuationToken())
        .isEqualTo(next.getContinuationToken());
  }

  @Test
  void recordsADeleteOfAnotherWriter() throws TimeoutException {
    Table<Tables.Tuple> tuples = fixture.table(Tables.Tuple.getDefaultInstance());
    tuples.execute(tuples.delete().where(eq("store", store.id()))).await(TIMEOUT);
    assertThat(changes("folder", "").getChangesList()).extracting(this::text).containsExactly(
        "TUPLE_OPERATION_WRITE folder:1#viewer@user:anne", "TUPLE_OPERATION_DELETE folder:1#viewer@user:anne");
  }

  @Test
  void readsTheChangesOfAType() throws TimeoutException {
    assertThat(changes("folder", "").getChangesList()).extracting(this::text)
        .containsExactly("TUPLE_OPERATION_WRITE folder:1#viewer@user:anne");
  }

  @Test
  void readsTheChangesAfterAStartTime() throws TimeoutException {
    fixture.vertx().timer(MOMENT).await(TIMEOUT);
    Instant start = Instant.now();
    fixture.vertx().timer(MOMENT).await(TIMEOUT);
    store.write("doc:2#viewer@user:beth");
    assertThat(fga.readChanges(ReadChangesRequest.newBuilder().setStoreId(store.id()).setStartTime(Timestamp
        .newBuilder().setSeconds(start.getEpochSecond()).setNanos(start.getNano())).build()).await(TIMEOUT)
        .getChangesList()).extracting(this::text).containsExactly("TUPLE_OPERATION_WRITE doc:2#viewer@user:beth");
  }

  @Test
  void refusesAStartTimeInTheFuture() {
    fixture.assertStatus(GrpcStatus.INVALID_ARGUMENT, () -> fga.readChanges(ReadChangesRequest.newBuilder()
        .setStoreId(store.id()).setStartTime(Timestamp.newBuilder().setSeconds(Instant.now().plusSeconds(60)
            .getEpochSecond()))
        .build()));
  }

  @Test
  void timesEachChange() throws TimeoutException {
    assertThat(changes("", "").getChangesList()).allSatisfy(change -> assertThat(change.getTimestamp().getSeconds())
        .isPositive());
    assertThat(changes("", "").getChanges(0).getOperation()).isEqualTo(TupleOperation.TUPLE_OPERATION_WRITE);
  }

  @Test
  void refusesATokenOfAnotherType() throws TimeoutException {
    String token = changes("doc", "").getContinuationToken();
    fixture.assertStatus(GrpcStatus.INVALID_ARGUMENT, () -> fga.readChanges(ReadChangesRequest.newBuilder()
        .setStoreId(store.id()).setType("folder").setContinuationToken(token).build()));
  }
}
