package dev.cloudeko.openfga.handler;

import dev.cloudeko.aip.aip158.PageTokenCodec;
import dev.cloudeko.openfga.openfga.v1.ListStoresRequest;
import dev.cloudeko.openfga.openfga.v1.ListStoresResponse;
import dev.cloudeko.openfga.storage.PageQuery;
import dev.cloudeko.openfga.storage.StoresBackend;
import io.vertx.core.Future;
import io.vertx.grpc.common.ServiceMethod;
import java.util.List;

public final class ListStoresHandler extends UnaryHandler<ListStoresRequest, ListStoresResponse> {

  public static final ServiceMethod<ListStoresRequest, ListStoresResponse> SERVICE_METHOD = method("ListStores",
      ListStoresRequest.newBuilder());

  private final StoresBackend stores;
  private final PageTokenCodec tokens;

  public ListStoresHandler(StoresBackend stores, PageTokenCodec tokens) {
    this.stores = stores;
    this.tokens = tokens;
  }

  @Override
  Future<ListStoresResponse> execute(ListStoresRequest request) {
    PageQuery query = new PageQuery(tokens, request.getPageSize().getValue(), request.getContinuationToken(),
        "ListStores", request.getName());
    return stores.list(List.of(), request.getName(), query).map(page -> ListStoresResponse.newBuilder()
        .addAllStores(page.items()).setContinuationToken(page.nextPageToken()).build());
  }
}
