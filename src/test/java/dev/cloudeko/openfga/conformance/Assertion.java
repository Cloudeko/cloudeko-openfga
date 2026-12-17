package dev.cloudeko.openfga.conformance;

import com.google.protobuf.Struct;
import dev.cloudeko.openfga.openfga.v1.TupleKey;
import java.util.List;

public sealed interface Assertion permits CheckAssertion, ListObjectsAssertion, ListUsersAssertion {

  List<TupleKey> contextualTuples();

  Struct context();

  int errorCode();

  default boolean fails() {
    return errorCode() != 0;
  }
}
