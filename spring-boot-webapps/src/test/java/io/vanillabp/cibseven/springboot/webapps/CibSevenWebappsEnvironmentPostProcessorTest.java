package io.vanillabp.cibseven.springboot.webapps;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.mock.env.MockEnvironment;

import io.vanillabp.integration.test.utils.SuppressOutputExtension;

/**
 * Camunda's engine auto-configuration must not run next to VanillaBP's engines. The post
 * processor decides that, before any bean is created.
 */
@ExtendWith(SuppressOutputExtension.class)
public class CibSevenWebappsEnvironmentPostProcessorTest {

  private final CibSevenWebappsEnvironmentPostProcessor postProcessor = new CibSevenWebappsEnvironmentPostProcessor();

  @Test
  @DisplayName("Camunda's engine auto-configuration is switched off by default")
  public void switchedOffByDefault() {

    final var environment = new MockEnvironment();

    postProcessor.postProcessEnvironment(environment, null);

    assertEquals(
        "false",
        environment.getProperty(CibSevenWebappsEnvironmentPostProcessor.ENGINE_ENABLED_KEY));
    // the adapter's check for keys of version 1 skips a source named like this. Named in
    // another way, the default would end the start where the adapter of a fork of Camunda 7
    // runs next to this module
    assertTrue(environment
        .getPropertySources()
        .contains(CibSevenWebappsEnvironmentPostProcessor.PROPERTY_SOURCE_NAME));
    assertTrue(CibSevenWebappsEnvironmentPostProcessor.PROPERTY_SOURCE_NAME.matches("vanillabp-[a-z0-9]+-webapps"));

  }

  @Test
  @DisplayName("An application switching it off itself is left alone")
  public void applicationMayDisableItItself() {

    final var environment = new MockEnvironment()
        .withProperty(CibSevenWebappsEnvironmentPostProcessor.ENGINE_ENABLED_KEY, "false");

    postProcessor.postProcessEnvironment(environment, null);

    final var added = environment
        .getPropertySources()
        .get(CibSevenWebappsEnvironmentPostProcessor.PROPERTY_SOURCE_NAME);
    assertTrue(
        (added == null) || !added.containsProperty(CibSevenWebappsEnvironmentPostProcessor.ENGINE_ENABLED_KEY),
        "nothing has to be added when the application said it already");

  }

  @Test
  @DisplayName("Switching it on fails the start, naming the property and the reason")
  public void switchingItOnFails() {

    final var environment = new MockEnvironment()
        .withProperty(CibSevenWebappsEnvironmentPostProcessor.ENGINE_ENABLED_KEY, "true");

    final var exception = assertThrows(
        IllegalStateException.class,
        () -> postProcessor.postProcessEnvironment(environment, null));

    assertTrue(exception.getMessage().contains(CibSevenWebappsEnvironmentPostProcessor.ENGINE_ENABLED_KEY),
        exception::getMessage);
    assertTrue(exception.getMessage().contains("second engine"), exception::getMessage);
    assertTrue(
        exception.getMessage().contains("vanillabp.adapters.<id>"),
        exception::getMessage);

  }

}
