package dev.cloudeko.openfga;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.protobuf.Descriptors.FileDescriptor;
import com.google.protobuf.GeneratorNames;
import dev.cloudeko.openfga.openfga.v1.OpenfgaServiceProto;
import io.vertx.core.buffer.Buffer;
import io.vertx.core.json.JsonObject;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NativeMetadataTest {

  private static final String FOLDER = "/META-INF/native-image/dev.cloudeko/cloudeko-openfga/";

  private static JsonObject metadata() throws IOException {
    try (InputStream file = NativeMetadataTest.class.getResourceAsStream(FOLDER + "reachability-metadata.json")) {
      return new JsonObject(Buffer.buffer(file.readAllBytes()));
    }
  }

  private static void collect(FileDescriptor file, Set<FileDescriptor> files) {
    if (file.getPackage().equals("openfga.v1") && files.add(file)) {
      file.getDependencies().forEach(dependency -> collect(dependency, files));
    }
  }

  @Test
  @DisplayName("Lists the validator of each message, because a native image skips the rules of a validator it lacks")
  void listValidators() throws IOException {
    Set<FileDescriptor> files = new HashSet<>();
    collect(OpenfgaServiceProto.getDescriptor(), files);
    List<String> validators = files.stream().flatMap(file -> file.getMessageTypes().stream())
        .map(message -> GeneratorNames.getBytecodeClassName(message) + "Validator")
        .filter(type -> getClass().getResource("/" + type.replace('.', '/') + ".class") != null).toList();

    assertThat(metadata().getJsonArray("reflection").stream().map(entry -> ((JsonObject) entry).getString("type"))
        .filter(type -> type.endsWith("Validator"))).isNotEmpty().containsExactlyInAnyOrderElementsOf(
            validators);
  }

  @Test
  @DisplayName("Lists the classes that protobuf calls by reflection")
  void listMessages() {
    assertThat(NativeMetadataTest.class.getResource(FOLDER + "protobuf/reachability-metadata.json")).isNotNull();
    assertThat(NativeMetadataTest.class.getResource(FOLDER + "schema/reachability-metadata.json")).isNotNull();
  }
}
