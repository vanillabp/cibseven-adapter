package io.vanillabp.cibseven.quarkus.additionalkeys;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.function.Supplier;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

import io.smallrye.config.ConfigValidationException;
import io.smallrye.config.PropertiesConfigSource;
import io.smallrye.config.SmallRyeConfig;
import io.smallrye.config.SmallRyeConfigBuilder;
import io.vanillabp.cibseven.engine.CibSevenAdditionalKeys;
import io.vanillabp.cibseven.quarkus.runtime.CibSevenQuarkusAdditionalKeys;
import io.vanillabp.cibseven.quarkus.runtime.VanillaBpCibSevenProperties;
import io.vanillabp.integration.test.utils.SuppressOutputExtension;

/**
 * The check for unknown keys of SmallRye accepts exactly the keys a fork declares, once
 * {@link CibSevenQuarkusAdditionalKeys} took part in building the configuration. A key next to
 * them which nobody declares is still reported.
 * <p>
 * The test builds the configuration the way Quarkus builds it at runtime, with the mapping of this
 * adapter, instead of booting an application. A booted application of this adapter does not run
 * the check for unknown keys below <code>vanillabp</code> at all, see decision 72 in the
 * Camunda 7 adapter's DECISIONS.md.
 */
@ExtendWith(SuppressOutputExtension.class)
public class CibSevenAdditionalKeysUnknownCheckTest {

  private static final String TYPO = CibSevenAdditionalKeysApplication.KEY
      + "-typo";

  /**
   * Builds the configuration with the mapping of the adapter, with or without the builder of the
   * additional keys, while the class loader of the thread names the fork's class.
   */
  private static SmallRyeConfig configurationOf(
      final Path folder,
      final boolean withTheBuilder,
      final Map<String, String> keys) throws IOException {

    final var services = folder.resolve("META-INF/services/"
        + CibSevenAdditionalKeys.class.getName());
    Files.createDirectories(services.getParent());
    Files.writeString(services, CibSevenExclusiveAcquisitionKeys.class.getName()
        + "\n");
    final var thread = Thread.currentThread();
    final var before = thread.getContextClassLoader();
    try (var classLoader = new URLClassLoader(new URL[]{
        folder.toUri().toURL()
    }, before)) {
      thread.setContextClassLoader(classLoader);
      final var builder = new SmallRyeConfigBuilder()
          .withMapping(VanillaBpCibSevenProperties.class)
          .withSources(new PropertiesConfigSource(keys, "test", 100));
      if (withTheBuilder) {
        new CibSevenQuarkusAdditionalKeys().configBuilder(builder);
      }
      return builder.build();
    } finally {
      thread.setContextClassLoader(before);
    }

  }

  private static String messageOf(
      final Supplier<SmallRyeConfig> configuration) {

    return assertThrows(ConfigValidationException.class, configuration::get).getMessage();

  }

  @Test
  @DisplayName("a declared key is accepted, and an undeclared key next to it is still reported")
  public void onlyTheDeclaredKeyIsAccepted(
      @TempDir final Path folder) {

    final var message = messageOf(() -> {
      try {
        return configurationOf(folder, true, Map.of(CibSevenAdditionalKeysApplication.KEY, "true", TYPO, "true"));
      } catch (IOException e) {
        throw new IllegalStateException(e);
      }
    });
    assertTrue(message.contains(TYPO
        + " in"), message);
    assertFalse(message.contains(CibSevenAdditionalKeysApplication.KEY
        + " in"), message);

  }

  @Test
  @DisplayName("a declared key alone builds, and the value is there to read")
  public void aDeclaredKeyAloneBuilds(
      @TempDir final Path folder) {

    final var configuration = assertDoesNotThrow(() -> configurationOf(
        folder, true, Map.of(CibSevenAdditionalKeysApplication.KEY, "true")));
    assertEquals("true", configuration.getValue(CibSevenAdditionalKeysApplication.KEY, String.class));

  }

  @Test
  @DisplayName("without the builder the declared key is reported like any unknown key")
  public void withoutTheBuilderTheDeclaredKeyIsReported(
      @TempDir final Path folder) {

    final var message = messageOf(() -> {
      try {
        return configurationOf(folder, false, Map.of(CibSevenAdditionalKeysApplication.KEY, "true"));
      } catch (IOException e) {
        throw new IllegalStateException(e);
      }
    });
    assertTrue(message.contains(CibSevenAdditionalKeysApplication.KEY
        + " in"), message);

  }

}
