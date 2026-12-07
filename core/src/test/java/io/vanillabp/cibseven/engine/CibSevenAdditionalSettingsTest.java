package io.vanillabp.cibseven.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.cibseven.bpm.engine.impl.cfg.ProcessEngineConfigurationImpl;
import org.cibseven.bpm.engine.impl.cfg.StandaloneProcessEngineConfiguration;
import org.cibseven.bpm.engine.impl.jobexecutor.DefaultJobExecutor;
import org.cibseven.bpm.engine.impl.jobexecutor.JobExecutor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

import io.vanillabp.integration.test.utils.SuppressOutputExtension;

/**
 * The keys a fork adds with {@link CibSevenAdditionalKeys}, without a platform: how they are
 * found, read, checked and applied, and what a fork cannot declare. Whether Spring Boot and Quarkus
 * pass them on is {@code CibSevenAdditionalKeysTest} of each platform.
 */
@ExtendWith(SuppressOutputExtension.class)
public class CibSevenAdditionalSettingsTest {

  private static final String ADAPTER_ID = "c7";

  private static final String EXCLUSIVE = "job-executor.acquire-exclusive-over-process-hierarchies";

  private static final String KEY = "vanillabp.adapters.c7."
      + EXCLUSIVE;

  private static CibSevenAdditionalSettings settingsOf(
      final Map<String, String> texts,
      final CibSevenAdditionalKeys... implementations) {

    return CibSevenAdditionalSettings
        .read(ADAPTER_ID, List.of(implementations), key -> Optional.ofNullable(texts.get(key)));

  }

  @Test
  @DisplayName("a value is read under its full key and reaches the engine")
  public void aValueReachesTheEngine() {

    final var settings = settingsOf(Map.of(KEY, "true"), new CibSevenExclusiveAcquisitionKeys());
    assertEquals(List.of(), settings.problems());
    final var configuration = new StandaloneProcessEngineConfiguration();
    settings.applyTo(configuration, new DefaultJobExecutor());
    assertTrue(configuration.isJobExecutorAcquireExclusiveOverProcessHierarchies());

  }

  @Test
  @DisplayName("a key which is not set keeps the default of the implementation")
  public void aKeyNotSetKeepsTheDefault() {

    final var configuration = new StandaloneProcessEngineConfiguration();
    configuration.setJobExecutorAcquireExclusiveOverProcessHierarchies(true);
    // an empty text is not set, because Quarkus cannot tell it from a missing key
    final var settings = settingsOf(Map.of(KEY, " "), new CibSevenExclusiveAcquisitionKeys());
    assertFalse(settings.isSet(EXCLUSIVE));
    settings.applyTo(configuration, new DefaultJobExecutor());
    assertFalse(configuration.isJobExecutorAcquireExclusiveOverProcessHierarchies());

  }

  @Test
  @DisplayName("each type is parsed, and a value which does not parse names its key and what to write")
  public void eachTypeIsParsed() {

    final var keys = new KeysOfEveryType();
    final var good = settingsOf(
        Map.of(
            "vanillabp.adapters.c7.flag", "FALSE",
            "vanillabp.adapters.c7.count", " 42 ",
            "vanillabp.adapters.c7.big", "5000000000",
            "vanillabp.adapters.c7.text", "a text"),
        keys);
    assertEquals(List.of(), good.problems());
    assertEquals(Optional.of(false), good.booleanOf("flag"));
    assertEquals(Optional.of(42), good.integerOf("count"));
    assertEquals(Optional.of(5_000_000_000L), good.longOf("big"));
    assertEquals(Optional.of("a text"), good.textOf("text"));

    final var wrong = settingsOf(
        Map.of(
            "vanillabp.adapters.c7.flag", "yes",
            "vanillabp.adapters.c7.count", "5000000000",
            "vanillabp.adapters.c7.big", "many"),
        keys);
    assertEquals(
        List.of(
            "'vanillabp.adapters.c7.flag' is 'yes'. Write true or false.",
            "'vanillabp.adapters.c7.count' is '5000000000'. Write a whole number between -2147483648 and 2147483647.",
            "'vanillabp.adapters.c7.big' is 'many'. Write a whole number between -9223372036854775808 and 9223372036854775807."),
        wrong.problems());
    assertThrows(IllegalStateException.class, () -> wrong.booleanOf("flag"));

  }

  @Test
  @DisplayName("the check of an implementation runs only once its values parse")
  public void theCheckOfAnImplementationRunsOnceItsValuesParse() {

    final var keys = new KeysOfEveryType();
    assertEquals(
        List.of("'vanillabp.adapters.c7.count' is -1. Write 1 or more."),
        settingsOf(Map.of("vanillabp.adapters.c7.count", "-1"), keys).problems());
    assertEquals(
        List.of("'vanillabp.adapters.c7.count' is 'x'. Write a whole number between -2147483648 and 2147483647."),
        settingsOf(Map.of("vanillabp.adapters.c7.count", "x"), keys).problems());

  }

  @Test
  @DisplayName("a wrong additional value joins the one message of the job executor settings")
  public void aWrongValueJoinsTheMessageOfTheJobExecutor() {

    final var properties = new CibSevenJobExecutorProperties();
    properties.setCorePoolSize(0);
    final var settings = settingsOf(Map.of(KEY, "maybe"), new CibSevenExclusiveAcquisitionKeys());
    final var explanation = assertThrows(
        CibSevenStartupExplanation.class,
        () -> CibSevenJobExecutorSettings.validate(ADAPTER_ID, properties, settings));
    assertEquals(
        """
            CIB seven adapter 'c7' could not start its engine, because of these settings:
              - 'vanillabp.adapters.c7.job-executor.core-pool-size' is 0. Write 1 or more.
              - 'vanillabp.adapters.c7.job-executor.acquire-exclusive-over-process-hierarchies' is 'maybe'. Write true or false.
            """,
        explanation.getDescription());

    // without a wrong additional value the message is the one of the job executor
    final var withoutAdditional = assertThrows(
        CibSevenStartupExplanation.class,
        () -> CibSevenJobExecutorSettings.validate(ADAPTER_ID, properties, CibSevenAdditionalSettings.none(
            ADAPTER_ID)));
    assertTrue(withoutAdditional
        .getDescription()
        .contains("because of its job executor settings:"), withoutAdditional.getDescription());

  }

  @Test
  @DisplayName("a wrong additional value alone ends the start as well")
  public void aWrongValueAloneEndsTheStart() {

    final var settings = settingsOf(Map.of(KEY, "maybe"), new CibSevenExclusiveAcquisitionKeys());
    final var explanation = assertThrows(
        CibSevenStartupExplanation.class,
        () -> CibSevenJobExecutorSettings.validate(ADAPTER_ID, new CibSevenJobExecutorProperties(), settings));
    assertTrue(explanation
        .getDescription()
        .contains("'"
            + KEY
            + "' is 'maybe'. Write true or false."),
        explanation.getDescription());

  }

  @Test
  @DisplayName("implementations are found through META-INF/services of the class loader")
  public void implementationsAreFoundThroughTheClassLoader(
      @TempDir final Path folder) throws IOException {

    // the file name is built from the class, so a fork's sync renames it together with the class
    final var services = folder.resolve("META-INF/services/"
        + CibSevenAdditionalKeys.class.getName());
    Files.createDirectories(services.getParent());
    Files.writeString(services, CibSevenExclusiveAcquisitionKeys.class.getName()
        + "\n");
    try (var classLoader = new URLClassLoader(new java.net.URL[]{
        folder.toUri().toURL()
    }, getClass()
        .getClassLoader())) {
      final var implementations = CibSevenAdditionalSettings.load(classLoader);
      assertEquals(1, implementations
          .stream()
          .filter(CibSevenExclusiveAcquisitionKeys.class::isInstance)
          .count());
      assertTrue(CibSevenAdditionalSettings.namesOf(implementations).contains(EXCLUSIVE));
    }
    // a fork registers its own implementation in this module, so the class path of this module
    // may name one. It must not name the test's implementation, which only the folder names
    assertTrue(CibSevenAdditionalSettings
        .load(getClass().getClassLoader())
        .stream()
        .noneMatch(CibSevenExclusiveAcquisitionKeys.class::isInstance));

  }

  @Test
  @DisplayName("a key the adapter reads itself, or a key declared twice, cannot be declared")
  public void aKeyOfTheAdapterCannotBeDeclared() {

    for (final var name : List.of("table-prefix", "job-executor.lock-time", "engine-plugins.xstream.plugin-class")) {
      final var failure = assertThrows(
          IllegalStateException.class,
          () -> CibSevenAdditionalSettings.namesOf(List.of(keysNamed(name))));
      assertTrue(failure
          .getMessage()
          .contains("is a key the adapter reads itself"), failure.getMessage());
    }
    final var twice = assertThrows(
        IllegalStateException.class,
        () -> CibSevenAdditionalSettings
            .namesOf(List.of(new CibSevenExclusiveAcquisitionKeys(), keysNamed(EXCLUSIVE))));
    assertTrue(twice
        .getMessage()
        .contains("is declared by"), twice.getMessage());

  }

  @Test
  @DisplayName("a key names the keys of the starter and of the Quarkus extension it replaces")
  public void aKeyNamesTheKeysItReplaces() {

    final var implementations = List.<CibSevenAdditionalKeys>of(new CibSevenExclusiveAcquisitionKeys());
    assertEquals(Map.of("job-executor-acquire-exclusive-over-process-hierarchies", EXCLUSIVE),
        CibSevenAdditionalSettings.replacedStarterKeysOf(implementations));
    assertEquals(Map.of("generic-config.job-executor-acquire-exclusive-over-process-hierarchies", EXCLUSIVE),
        CibSevenAdditionalSettings.replacedExtensionKeysOf(implementations));
    assertEquals(Map.of(), CibSevenAdditionalSettings.replacedStarterKeysOf(List.of(keysNamed("text"))));

    final var key = CibSevenAdditionalKey.ofString("text");
    assertEquals(List.of("a", "b"), key
        .replacesStarterKey("a")
        .replacesStarterKey("b")
        .replacedStarterKeys());
    assertEquals(List.of(), key.replacedStarterKeys(), "the key it was made from stays as it is");

  }

  @Test
  @DisplayName("an old key which two keys replace ends the start, written with or without dashes")
  public void anOldKeyReplacedTwiceEndsTheStart() {

    final var starterKeyTwice = assertThrows(
        IllegalStateException.class,
        () -> CibSevenAdditionalSettings.replacedStarterKeysOf(List.of(new CibSevenExclusiveAcquisitionKeys(),
            keysOf(CibSevenAdditionalKey
                .ofBoolean("other")
                .replacesStarterKey("jobexecutor-acquire-exclusive-over-process-hierarchies")))));
    assertTrue(starterKeyTwice
        .getMessage()
        .contains("The starter key 'jobexecutor-acquire-exclusive-over-process-hierarchies' is replaced by '"
            + EXCLUSIVE
            + "' of "
            + CibSevenExclusiveAcquisitionKeys.class.getName()
            + " and by 'other' of "),
        starterKeyTwice.getMessage());
    assertTrue(starterKeyTwice
        .getMessage()
        .endsWith("Let only one of them replace it."), starterKeyTwice.getMessage());

    final var extensionKeyTwice = assertThrows(
        IllegalStateException.class,
        () -> CibSevenAdditionalSettings.replacedExtensionKeysOf(List.of(new CibSevenExclusiveAcquisitionKeys(),
            keysOf(CibSevenAdditionalKey
                .ofBoolean("other")
                .replacesExtensionKey("generic-config.job-executor-acquire-exclusive-over-process-hierarchies")))));
    assertTrue(extensionKeyTwice
        .getMessage()
        .contains("The Quarkus extension key 'generic-config.job-executor-acquire-exclusive-over-process-hierarchies' "
            + "is replaced by '"),
        extensionKeyTwice.getMessage());

  }

  @Test
  @DisplayName("a replaced key is written below the prefix of the starter or of the extension")
  public void aReplacedKeyIsWrittenBelowItsPrefix() {

    final var key = CibSevenAdditionalKey.ofBoolean("job-executor.acquire-with-skip-locked");
    final var withStarterPrefix = assertThrows(
        IllegalArgumentException.class,
        () -> key.replacesStarterKey("operaton.bpm.job-executor-acquire-with-skip-locked"));
    assertEquals("The additional key 'job-executor.acquire-with-skip-locked' replaces the starter key "
        + "'operaton.bpm.job-executor-acquire-with-skip-locked'. Write it below '<name>.bpm.', in lower case with "
        + "dashes, such as 'job-executor-acquire-with-skip-locked'.", withStarterPrefix.getMessage());
    assertThrows(IllegalArgumentException.class, () -> key.replacesStarterKey("jobExecutorAcquireWithSkipLocked"));
    final var withExtensionPrefix = assertThrows(
        IllegalArgumentException.class,
        () -> key.replacesExtensionKey("quarkus.operaton.generic-config.job-executor-acquire-with-skip-locked"));
    assertEquals("The additional key 'job-executor.acquire-with-skip-locked' replaces the Quarkus extension key "
        + "'quarkus.operaton.generic-config.job-executor-acquire-with-skip-locked'. Write it below "
        + "'quarkus.<name>.', in lower case with dashes, such as "
        + "'generic-config.job-executor-acquire-with-skip-locked'.", withExtensionPrefix.getMessage());
    assertThrows(IllegalArgumentException.class, () -> key.replacesExtensionKey("generic-config..x"));

  }

  @Test
  @DisplayName("a key needs a name in lower case with dashes and one of four types")
  public void aKeyNeedsAGoodNameAndType() {

    assertThrows(IllegalArgumentException.class, () -> CibSevenAdditionalKey.ofBoolean("jobExecutor.skipLocked"));
    assertThrows(IllegalArgumentException.class, () -> CibSevenAdditionalKey.ofBoolean(".skip"));
    assertThrows(IllegalArgumentException.class, () -> new CibSevenAdditionalKey("skip", Double.class));

  }

  @Test
  @DisplayName("a value is read only under the name and the type it was declared with")
  public void aValueIsReadOnlyAsDeclared() {

    final var settings = settingsOf(Map.of(KEY, "true"), new CibSevenExclusiveAcquisitionKeys());
    assertThrows(IllegalArgumentException.class, () -> settings.booleanOf("job-executor.unknown"));
    assertThrows(IllegalArgumentException.class, () -> settings.textOf(EXCLUSIVE));
    assertEquals(KEY, settings.keyOf(EXCLUSIVE));
    assertEquals(ADAPTER_ID, settings.adapterId());

  }

  private static CibSevenAdditionalKeys keysNamed(
      final String name) {

    return keysOf(CibSevenAdditionalKey.ofString(name));

  }

  private static CibSevenAdditionalKeys keysOf(
      final CibSevenAdditionalKey key) {

    return new CibSevenAdditionalKeys() {

      @Override
      public List<CibSevenAdditionalKey> keys() {
        return List.of(key);
      }

      @Override
      public void applyTo(
          final CibSevenAdditionalSettings settings,
          final ProcessEngineConfigurationImpl configuration,
          final JobExecutor jobExecutor) {
      }

    };

  }

  /** One key of each type, and a check beyond the type. */
  private static final class KeysOfEveryType implements CibSevenAdditionalKeys {

    @Override
    public List<CibSevenAdditionalKey> keys() {
      return List
          .of(
              CibSevenAdditionalKey.ofBoolean("flag"),
              CibSevenAdditionalKey.ofInteger("count"),
              CibSevenAdditionalKey.ofLong("big"),
              CibSevenAdditionalKey.ofString("text"));
    }

    @Override
    public void validate(
        final CibSevenAdditionalSettings settings,
        final List<String> problems) {

      settings
          .integerOf("count")
          .filter(count -> count < 1)
          .ifPresent(count -> problems.add("'%s' is %d. Write 1 or more.".formatted(settings.keyOf("count"), count)));

    }

    @Override
    public void applyTo(
        final CibSevenAdditionalSettings settings,
        final ProcessEngineConfigurationImpl configuration,
        final JobExecutor jobExecutor) {
    }

  }

}
