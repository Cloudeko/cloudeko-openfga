package dev.cloudeko.openfga;

import dev.cloudeko.openfga.database.MariaDbTestDatabase;
import dev.cloudeko.openfga.database.PostgresTestDatabase;
import dev.cloudeko.openfga.database.RunningDatabase;
import dev.cloudeko.openfga.database.SqlServerTestDatabase;
import dev.cloudeko.openfga.database.SqliteTestDatabase;
import dev.cloudeko.openfga.database.TestDatabase;
import java.util.List;
import java.util.concurrent.TimeoutException;
import java.util.stream.Stream;
import org.junit.jupiter.api.extension.ClassTemplateInvocationContext;
import org.junit.jupiter.api.extension.ClassTemplateInvocationContextProvider;
import org.junit.jupiter.api.extension.Extension;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolutionException;
import org.junit.jupiter.api.extension.ParameterResolver;

final class OpenFgaExtension implements ClassTemplateInvocationContextProvider {

  private static final ExtensionContext.Namespace NAMESPACE = ExtensionContext.Namespace.create(
      OpenFgaExtension.class);

  private static final List<TestDatabase> DATABASES = List.of(new PostgresTestDatabase(), new MariaDbTestDatabase(),
      new SqlServerTestDatabase(), new SqliteTestDatabase());

  @Override
  public boolean supportsClassTemplate(ExtensionContext context) {
    return context.getRequiredTestClass().isAnnotationPresent(OpenFgaTest.class);
  }

  @Override
  public Stream<ClassTemplateInvocationContext> provideClassTemplateInvocationContexts(ExtensionContext context) {
    return DATABASES.stream().map(Invocation::new);
  }

  private record Invocation(TestDatabase database) implements ClassTemplateInvocationContext {

    @Override
    public String getDisplayName(int invocationIndex) {
      return database.name();
    }

    @Override
    public List<Extension> getAdditionalExtensions() {
      return List.of(new Resolver(database));
    }
  }

  private record Resolver(TestDatabase database) implements ParameterResolver {

    @Override
    public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
      return parameter.getParameter().getType() == OpenFgaFixture.class;
    }

    @Override
    public OpenFgaFixture resolveParameter(ParameterContext parameter, ExtensionContext context) {
      RunningDatabase running = context.getRoot().getStore(NAMESPACE).computeIfAbsent(database.name(),
          name -> database.open(), RunningDatabase.class);
      return context.getStore(NAMESPACE).computeIfAbsent(OpenFgaFixture.class, type -> fixture(running),
          OpenFgaFixture.class);
    }

    private static OpenFgaFixture fixture(RunningDatabase running) {
      try {
        return new OpenFgaFixture(running);
      } catch (TimeoutException timedOut) {
        throw new ParameterResolutionException("The database did not empty in " + RunningDatabase.TIMEOUT
            .toSeconds() + " s", timedOut);
      }
    }
  }
}
