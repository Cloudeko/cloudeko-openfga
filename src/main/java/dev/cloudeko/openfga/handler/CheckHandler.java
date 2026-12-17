package dev.cloudeko.openfga.handler;

import com.google.protobuf.Struct;
import dev.cloudeko.openfga.OpenFgaException;
import dev.cloudeko.openfga.OpenFgaServiceOptions;
import dev.cloudeko.openfga.check.CheckResult;
import dev.cloudeko.openfga.check.LocalChecker;
import dev.cloudeko.openfga.check.ResolveCheckRequest;
import dev.cloudeko.openfga.common.ContextValidator;
import dev.cloudeko.openfga.model.TypeSystem;
import dev.cloudeko.openfga.model.TypeSystemResolver;
import dev.cloudeko.openfga.openfga.v1.CheckRequest;
import dev.cloudeko.openfga.openfga.v1.CheckRequestTupleKey;
import dev.cloudeko.openfga.openfga.v1.CheckResponse;
import dev.cloudeko.openfga.openfga.v1.ErrorCode;
import dev.cloudeko.openfga.openfga.v1.TupleKey;
import dev.cloudeko.openfga.storage.CombinedTupleReader;
import dev.cloudeko.openfga.storage.TupleReader;
import dev.cloudeko.openfga.tuple.InvalidTupleException;
import dev.cloudeko.openfga.tuple.KeyValidator;
import dev.cloudeko.openfga.tuple.RelationshipTuple;
import dev.cloudeko.openfga.tuple.WriteValidator;
import io.vertx.core.Future;
import io.vertx.grpc.common.ServiceMethod;
import java.util.List;

public final class CheckHandler extends UnaryHandler<CheckRequest, CheckResponse> {

  public static final ServiceMethod<CheckRequest, CheckResponse> SERVICE_METHOD = method("Check",
      CheckRequest.newBuilder());

  private final TypeSystemResolver resolver;
  private final TupleReader reader;
  private final OpenFgaServiceOptions options;

  public CheckHandler(TypeSystemResolver resolver, TupleReader reader, OpenFgaServiceOptions options) {
    this.resolver = resolver;
    this.reader = reader;
    this.options = options;
  }

  @Override
  Future<CheckResponse> execute(CheckRequest request) {
    return resolver.resolve(request.getStoreId(), request.getAuthorizationModelId())
        .compose(types -> check(request.getStoreId(), request.getTupleKey(),
            request.getContextualTuples().getTupleKeysList(), request.getContext(), types))
        .map(allowed -> CheckResponse.newBuilder().setAllowed(allowed).build());
  }

  Future<Boolean> check(String store, CheckRequestTupleKey tuple, List<TupleKey> contextual, Struct context,
      TypeSystem types) {
    TupleKey key = TupleKey.newBuilder().setObject(tuple.getObject()).setRelation(tuple.getRelation())
        .setUser(tuple.getUser()).build();
    RelationshipTuple checked;
    try {
      checked = RelationshipTuple.parse(key);
      new KeyValidator(types).validate(checked);
    } catch (InvalidTupleException invalid) {
      throw new OpenFgaException(ErrorCode.validation_error, "invalid relation: " + invalid.getMessage());
    }
    try {
      new ContextValidator().validate(context);
    } catch (IllegalArgumentException invalid) {
      throw new OpenFgaException(ErrorCode.validation_error, "invalid context: " + invalid.getMessage());
    }
    WriteValidator validator = new WriteValidator(types);
    for (TupleKey tupleKey : contextual) {
      try {
        validator.validate(tupleKey);
      } catch (OpenFgaException invalid) {
        throw new OpenFgaException(ErrorCode.invalid_tuple, invalid.getMessage());
      }
    }
    LocalChecker checker = new LocalChecker(types, new CombinedTupleReader(reader, contextual),
        options.resolveNodeLimit());
    return checker.check(new ResolveCheckRequest(store, checked, context)).map(CheckResult::allowed);
  }
}
