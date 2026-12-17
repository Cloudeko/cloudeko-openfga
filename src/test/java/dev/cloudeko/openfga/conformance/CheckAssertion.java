package dev.cloudeko.openfga.conformance;

import com.google.protobuf.Struct;
import dev.cloudeko.openfga.openfga.v1.CheckRequestTupleKey;
import dev.cloudeko.openfga.openfga.v1.TupleKey;
import java.util.List;

public record CheckAssertion(CheckRequestTupleKey tuple, List<TupleKey> contextualTuples, Struct context,
    boolean expectation, int errorCode) implements Assertion {

  public CheckAssertion {
    tuple = tuple == null ? CheckRequestTupleKey.getDefaultInstance() : tuple;
    contextualTuples = contextualTuples == null ? List.of() : List.copyOf(contextualTuples);
    context = context == null ? Struct.getDefaultInstance() : context;
  }
}
