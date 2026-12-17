package dev.cloudeko.openfga;

import com.google.protobuf.Descriptors;
import dev.cloudeko.aip.aip158.PageTokenCodec;
import dev.cloudeko.data.Database;
import dev.cloudeko.data.Driver;
import dev.cloudeko.data.protobuf.ProtobufExtension;
import dev.cloudeko.openfga.handler.BatchCheckHandler;
import dev.cloudeko.openfga.handler.CheckHandler;
import dev.cloudeko.openfga.handler.CreateStoreHandler;
import dev.cloudeko.openfga.handler.DeleteStoreHandler;
import dev.cloudeko.openfga.handler.ExpandHandler;
import dev.cloudeko.openfga.handler.GetStoreHandler;
import dev.cloudeko.openfga.handler.ListObjectsHandler;
import dev.cloudeko.openfga.handler.ListStoresHandler;
import dev.cloudeko.openfga.handler.ListUsersHandler;
import dev.cloudeko.openfga.handler.OpenFgaHandler;
import dev.cloudeko.openfga.handler.ReadAssertionsHandler;
import dev.cloudeko.openfga.handler.ReadAuthorizationModelHandler;
import dev.cloudeko.openfga.handler.ReadAuthorizationModelsHandler;
import dev.cloudeko.openfga.handler.ReadChangesHandler;
import dev.cloudeko.openfga.handler.ReadHandler;
import dev.cloudeko.openfga.handler.StreamedListObjectsHandler;
import dev.cloudeko.openfga.handler.UpdateStoreHandler;
import dev.cloudeko.openfga.handler.WriteAssertionsHandler;
import dev.cloudeko.openfga.handler.WriteAuthorizationModelHandler;
import dev.cloudeko.openfga.handler.WriteHandler;
import dev.cloudeko.openfga.listobjects.ListObjectsQuery;
import dev.cloudeko.openfga.listusers.ListUsersQuery;
import dev.cloudeko.openfga.model.TypeSystemResolver;
import dev.cloudeko.openfga.openfga.v1.OpenfgaServiceProto;
import dev.cloudeko.openfga.storage.AssertionsBackend;
import dev.cloudeko.openfga.storage.AuthorizationModelBackend;
import dev.cloudeko.openfga.storage.ChangelogBackend;
import dev.cloudeko.openfga.storage.StoresBackend;
import dev.cloudeko.openfga.storage.TupleBackend;
import dev.cloudeko.openfga.storage.TupleRows;
import io.vertx.core.Handler;
import io.vertx.core.Vertx;
import io.vertx.grpc.common.ServiceMethod;
import io.vertx.grpc.common.ServiceName;
import io.vertx.grpc.server.GrpcServerRequest;
import io.vertx.sqlclient.Pool;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The service on the SQL backends of a database: one handler per method of {@code openfga.v1.OpenFGAService}. Create it
 * with {@link OpenFgaService#create}.
 */
public final class OpenFgaServiceImpl implements OpenFgaService {

  private static final Descriptors.ServiceDescriptor DESCRIPTOR = OpenfgaServiceProto.getDescriptor()
      .findServiceByName(OpenFgaHandler.SERVICE_NAME.name());

  private final List<ServiceMethod<?, ?>> methods = new ArrayList<>();
  private final Map<String, Handler<?>> handlers = new HashMap<>();

  public OpenFgaServiceImpl(Vertx vertx, Pool pool, Driver driver, OpenFgaServiceOptions options) {
    Database database = Database.builder(pool, driver).extension(new ProtobufExtension())
        .pageTokenKey(options.pageTokenKey()).build();
    TupleRows rows = new TupleRows();
    ChangelogBackend changelog = new ChangelogBackend(database, rows);
    StoresBackend stores = new StoresBackend(database);
    AuthorizationModelBackend models = new AuthorizationModelBackend(database);
    TupleBackend tuples = new TupleBackend(database, rows);
    AssertionsBackend assertions = new AssertionsBackend(database);
    PageTokenCodec tokens = new PageTokenCodec(options.pageTokenKey());
    TypeSystemResolver resolver = new TypeSystemResolver(models);
    CheckHandler check = new CheckHandler(resolver, tuples, options);
    ListObjectsQuery listObjects = new ListObjectsQuery(vertx, tuples, options);
    bind(CreateStoreHandler.SERVICE_METHOD, new CreateStoreHandler(stores));
    bind(GetStoreHandler.SERVICE_METHOD, new GetStoreHandler(stores));
    bind(ListStoresHandler.SERVICE_METHOD, new ListStoresHandler(stores, tokens));
    bind(UpdateStoreHandler.SERVICE_METHOD, new UpdateStoreHandler(stores));
    bind(DeleteStoreHandler.SERVICE_METHOD, new DeleteStoreHandler(stores));
    bind(WriteAuthorizationModelHandler.SERVICE_METHOD, new WriteAuthorizationModelHandler(models, options));
    bind(ReadAuthorizationModelHandler.SERVICE_METHOD, new ReadAuthorizationModelHandler(models));
    bind(ReadAuthorizationModelsHandler.SERVICE_METHOD, new ReadAuthorizationModelsHandler(models, tokens));
    bind(WriteHandler.SERVICE_METHOD, new WriteHandler(resolver, tuples, options));
    bind(ReadHandler.SERVICE_METHOD, new ReadHandler(tuples, tokens));
    bind(ReadChangesHandler.SERVICE_METHOD, new ReadChangesHandler(changelog, tokens));
    bind(WriteAssertionsHandler.SERVICE_METHOD, new WriteAssertionsHandler(resolver, assertions));
    bind(ReadAssertionsHandler.SERVICE_METHOD, new ReadAssertionsHandler(resolver, assertions));
    bind(CheckHandler.SERVICE_METHOD, check);
    bind(BatchCheckHandler.SERVICE_METHOD, new BatchCheckHandler(resolver, check, options));
    bind(ExpandHandler.SERVICE_METHOD, new ExpandHandler(resolver, tuples));
    bind(ListObjectsHandler.SERVICE_METHOD, new ListObjectsHandler(resolver, listObjects));
    bind(StreamedListObjectsHandler.SERVICE_METHOD, new StreamedListObjectsHandler(resolver, listObjects));
    bind(ListUsersHandler.SERVICE_METHOD, new ListUsersHandler(resolver, new ListUsersQuery(vertx, tuples, options)));
  }

  @Override
  public ServiceName name() {
    return OpenFgaHandler.SERVICE_NAME;
  }

  @Override
  public Descriptors.ServiceDescriptor descriptor() {
    return DESCRIPTOR;
  }

  @Override
  public List<ServiceMethod<?, ?>> methods() {
    return List.copyOf(methods);
  }

  @Override
  @SuppressWarnings("unchecked")
  public <Req, Resp> Handler<GrpcServerRequest<Req, Resp>> handler(ServiceMethod<Req, Resp> method) {
    Handler<?> handler = handlers.get(method.methodName());
    return handler == null ? OpenFgaService.super.handler(method) : (Handler<GrpcServerRequest<Req, Resp>>) handler;
  }

  private <Req, Resp> void bind(ServiceMethod<Req, Resp> method, Handler<GrpcServerRequest<Req, Resp>> handler) {
    methods.add(method);
    handlers.put(method.methodName(), handler);
  }
}
