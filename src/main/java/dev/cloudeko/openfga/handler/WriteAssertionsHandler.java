package dev.cloudeko.openfga.handler;

import dev.cloudeko.openfga.OpenFgaException;
import dev.cloudeko.openfga.common.ContextValidator;
import dev.cloudeko.openfga.model.TypeSystem;
import dev.cloudeko.openfga.model.TypeSystemResolver;
import dev.cloudeko.openfga.openfga.v1.Assertion;
import dev.cloudeko.openfga.openfga.v1.ErrorCode;
import dev.cloudeko.openfga.openfga.v1.TupleKey;
import dev.cloudeko.openfga.openfga.v1.WriteAssertionsRequest;
import dev.cloudeko.openfga.openfga.v1.WriteAssertionsResponse;
import dev.cloudeko.openfga.storage.AssertionsBackend;
import dev.cloudeko.openfga.tuple.InvalidTupleException;
import dev.cloudeko.openfga.tuple.KeyValidator;
import dev.cloudeko.openfga.tuple.RelationshipTuple;
import dev.cloudeko.openfga.tuple.WriteValidator;
import io.vertx.core.Future;
import io.vertx.grpc.common.ServiceMethod;

public final class WriteAssertionsHandler extends UnaryHandler<WriteAssertionsRequest, WriteAssertionsResponse> {

  public static final ServiceMethod<WriteAssertionsRequest, WriteAssertionsResponse> SERVICE_METHOD = method(
      "WriteAssertions", WriteAssertionsRequest.newBuilder());

  private final TypeSystemResolver resolver;
  private final AssertionsBackend assertions;

  public WriteAssertionsHandler(TypeSystemResolver resolver, AssertionsBackend assertions) {
    this.resolver = resolver;
    this.assertions = assertions;
  }

  @Override
  Future<WriteAssertionsResponse> execute(WriteAssertionsRequest request) {
    return resolver.resolve(request.getStoreId(), request.getAuthorizationModelId())
        .compose(types -> execute(request, types));
  }

  private Future<WriteAssertionsResponse> execute(WriteAssertionsRequest request, TypeSystem types) {
    KeyValidator keys = new KeyValidator(types);
    WriteValidator writes = new WriteValidator(types);
    ContextValidator contexts = new ContextValidator();
    for (Assertion assertion : request.getAssertionsList()) {
      TupleKey key = TupleKey.newBuilder().setObject(assertion.getTupleKey().getObject())
          .setRelation(assertion.getTupleKey().getRelation()).setUser(assertion.getTupleKey().getUser()).build();
      try {
        keys.validate(RelationshipTuple.parse(key));
        contexts.validate(assertion.getContext());
      } catch (InvalidTupleException | IllegalArgumentException invalid) {
        throw new OpenFgaException(ErrorCode.validation_error, invalid.getMessage());
      }
      assertion.getContextualTuplesList().forEach(contextual -> writes.validate(contextual));
    }
    return assertions.write(request.getStoreId(), types.modelId(), request.getAssertionsList())
        .map(WriteAssertionsResponse.getDefaultInstance());
  }
}
