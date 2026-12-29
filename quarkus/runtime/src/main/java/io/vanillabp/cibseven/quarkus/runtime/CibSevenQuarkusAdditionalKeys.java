package io.vanillabp.cibseven.quarkus.runtime;

import java.util.Map;
import java.util.Set;

import org.eclipse.microprofile.config.ConfigProvider;

import io.quarkus.runtime.configuration.ConfigBuilder;
import io.smallrye.config.SmallRyeConfigBuilder;
import io.vanillabp.cibseven.engine.CibSevenAdditionalKeys;
import io.vanillabp.cibseven.engine.CibSevenAdditionalSettings;

/**
 * Reads the {@link CibSevenAdditionalKeys} on Quarkus, and makes the check for unknown keys
 * accept them.
 * <p>
 * Quarkus ends the start for every key below <code>vanillabp</code> which no
 * {@code @ConfigMapping} covers. An additional key has no mapping, because its name is known only
 * at runtime, and the sync copies the mapping unchanged into every adapter for a
 * fork of Camunda 7. So this class is also a {@link ConfigBuilder}, which the deployment
 * module registers for the configuration of static init and for the runtime configuration. It
 * tells the configuration to leave exactly the declared names alone, as
 * <code>vanillabp.adapters.*.&lt;name&gt;</code>. A key next to them which nobody declares
 * still ends the start. The engine producer then reads each declared key as text.
 * <p>
 * Without the builder a declared key ends the start, see
 * {@code CibSevenAdditionalKeysUnknownCheckTest}. Decision 72 in the Camunda 7 adapter's DECISIONS.md
 * says why a fork declares keys this way.
 * <p>
 * The pattern holds for every adapter id, whatever its type. The declared keys are part of
 * {@code CibSevenConfigurationKeys}, so the platform ends the start where one stands below the id
 * of another adapter type.
 */
public final class CibSevenQuarkusAdditionalKeys implements ConfigBuilder {

  /**
   * Quarkus builds the class while it builds the configuration of the running application.
   */
  public CibSevenQuarkusAdditionalKeys() {

  }

  @Override
  public SmallRyeConfigBuilder configBuilder(
      final SmallRyeConfigBuilder builder) {

    for (final var name : declaredNames()) {
      builder.withMappingIgnore("vanillabp.adapters.*.%s".formatted(name));
    }
    return builder;

  }

  /**
   * Reads the values of one adapter id from the configuration of the running application.
   *
   * @param adapterId The adapter id whose engine is being built
   * @return The values, not checked yet
   */
  static CibSevenAdditionalSettings read(
      final String adapterId) {

    final var implementations = CibSevenAdditionalSettings.load(classLoader());
    if (implementations.isEmpty()) {
      return CibSevenAdditionalSettings.none(adapterId);
    }
    final var config = ConfigProvider.getConfig();
    final var prefix = "vanillabp.adapters.%s.".formatted(adapterId);
    return CibSevenAdditionalSettings
        .read(adapterId, implementations, fullKey -> config
            .getOptionalValue(
                "vanillabp.adapters.%s.%s".formatted(segmentOf(adapterId), fullKey.substring(prefix.length())),
                String.class));

  }

  /**
   * The keys of the engine's Quarkus extension which the declared keys replace.
   *
   * @return For each replaced key below <code>quarkus.&lt;name&gt;.</code> the name of the key
   *         which replaces it
   */
  static Map<String, String> replacedExtensionKeys() {

    return CibSevenAdditionalSettings.replacedExtensionKeysOf(CibSevenAdditionalSettings.load(classLoader()));

  }

  /** The names of the keys a fork declares, below an adapter id. */
  static Set<String> declaredNames() {

    return CibSevenAdditionalSettings.namesOf(CibSevenAdditionalSettings.load(classLoader()));

  }

  /** An adapter id as one step of a key: in quotes where it holds a dot. */
  private static String segmentOf(
      final String adapterId) {

    return adapterId.contains(".")
        ? "\"%s\"".formatted(adapterId)
        : adapterId;

  }

  private static ClassLoader classLoader() {

    final var contextClassLoader = Thread
        .currentThread()
        .getContextClassLoader();
    return contextClassLoader != null
        ? contextClassLoader
        : CibSevenQuarkusAdditionalKeys.class.getClassLoader();

  }

}
