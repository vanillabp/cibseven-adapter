package io.vanillabp.cibseven.springboot.webapps;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.context.properties.ConfigurationPropertiesBindHandlerAdvisor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.SimpleCommandLinePropertySource;
import org.springframework.core.io.ClassPathResource;

import io.vanillabp.cibseven.springboot.webapps.CibSevenWebappsProperties.AdminUser;
import io.vanillabp.cibseven.springboot.webapps.CibSevenWebappsProperties.Webapps;
import io.vanillabp.integration.processservice.SpringBootMigrationAdapterAutoConfiguration;
import io.vanillabp.integration.test.utils.ConfigurationSections;
import io.vanillabp.integration.test.utils.SuppressOutputExtension;

/**
 * The webapps overlay keeps the keys which other property sources set below a section
 * written as <code>{}</code>. Spring Boot reads such a section as an empty value at its own
 * name. The platform binds every type of VanillaBP as a section, so the keys below it are
 * still read. That only works while each type of VanillaBP in the overlay is a section and
 * not a single value, which the first test checks.
 */
@ExtendWith(SuppressOutputExtension.class)
public class EmptyWebappsSectionTest {

  private static final String SECTIONS = "empty-webapps-section/sections.yaml";

  @EnableConfigurationProperties(CibSevenWebappsProperties.class)
  static class OverlayOnly {

  }

  /**
   * A context which binds the overlay as {@code @ConfigurationProperties}, with the advisor
   * bean of the platform's auto-configuration. The whole auto-configuration would need an
   * engine to start, and the binding is all this test is about.
   */
  private static ApplicationContextRunner overlayContext(
      final String... commandLine) {

    return new ApplicationContextRunner()
        .withInitializer(context -> {
          final var sources = context
              .getEnvironment()
              .getPropertySources();
          try {
            for (final var document : new YamlPropertySourceLoader().load(SECTIONS, new ClassPathResource(SECTIONS))) {
              sources.addFirst(document);
            }
          } catch (IOException e) {
            throw new IllegalStateException(e);
          }
          sources.addFirst(new SimpleCommandLinePropertySource(commandLine));
        })
        .withBean(
            "vanillaBpEmptySectionsKeepTheirKeys",
            ConfigurationPropertiesBindHandlerAdvisor.class,
            SpringBootMigrationAdapterAutoConfiguration::vanillaBpEmptySectionsKeepTheirKeys)
        .withUserConfiguration(OverlayOnly.class);

  }

  @Test
  @DisplayName("No type of VanillaBP in the webapps overlay is bound as a single value")
  public void noTypeOfVanillaBpIsASingleValue() {

    final var found = ConfigurationSections.singleValuesOfVanillaBp(CibSevenWebappsProperties.class);
    assertTrue(found.isEmpty(), ConfigurationSections.describeSingleValues(found));

    // a walk which stops early would find nothing and look as if the overlay kept the rule
    final var sections = ConfigurationSections.sectionsOf(CibSevenWebappsProperties.class);
    assertTrue(sections.contains(Webapps.class), sections.toString());
    assertTrue(sections.contains(AdminUser.class), sections.toString());

  }

  @Test
  @DisplayName("The webapps keys set beside an empty section are kept")
  public void theKeysBesideAnEmptySectionAreKept() {

    overlayContext(
        "--vanillabp.adapters.cibseven.webapps.enabled=false",
        "--vanillabp.adapters.second.webapps.admin-user.id=admin")
        .run(context -> {

          assertNull(context.getStartupFailure(), "context should start");
          final var overlay = context.getBean(CibSevenWebappsProperties.class);
          // the adapter section is {}
          assertFalse(
              overlay
                  .webappsOf("cibseven")
                  .isEnabled());
          // the webapps section is {}
          final var adminUser = overlay
              .webappsOf("second")
              .getAdminUser();
          assertEquals("admin", adminUser == null
              ? null
              : adminUser.getId());

        });

  }

  @Test
  @DisplayName("A section of nothing but {} still names the id, with the default webapps keys")
  public void aSectionOfNothingButEmptyBraces() {

    overlayContext().run(context -> {

      assertNull(context.getStartupFailure(), "context should start");
      final var overlay = context.getBean(CibSevenWebappsProperties.class);
      assertTrue(
          overlay
              .getAdapters()
              .containsKey("third"),
          "the id of a section of nothing but {} should be bound");
      assertTrue(
          overlay
              .webappsOf("third")
              .isEnabled());
      assertNull(
          overlay
              .webappsOf("third")
              .getAdminUser());

    });

  }

}
