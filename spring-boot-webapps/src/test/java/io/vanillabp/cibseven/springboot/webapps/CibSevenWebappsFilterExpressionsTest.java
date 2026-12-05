package io.vanillabp.cibseven.springboot.webapps;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.cibseven.bpm.engine.ProcessEngine;
import org.cibseven.bpm.engine.impl.ExpressionWhitelistValidator;
import org.cibseven.bpm.engine.impl.cfg.ProcessEngineConfigurationImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;

import io.vanillabp.integration.test.utils.SuppressOutputExtension;

/**
 * With this module the tasklist's filter expressions are allowed, where the application does
 * not set <code>allowed-filter-expressions</code>. Where it sets the key, also to an empty
 * list, the engine gets exactly that.
 */
@ExtendWith(SuppressOutputExtension.class)
@SuppressOutputExtension.SuppressBackgroundOutput
public class CibSevenWebappsFilterExpressionsTest {

  private static Set<String> allowedFilterExpressions(
      final String database,
      final String... more) {

    final var arguments = new ArrayList<>(List
        .of(
            "--spring.datasource.url=jdbc:h2:mem:%s;DB_CLOSE_DELAY=-1".formatted(database),
            "--server.port=0"));
    arguments.addAll(List.of(more));
    try (var application = new SpringApplicationBuilder(TestApplication.class)
        .web(WebApplicationType.SERVLET)
        .run(arguments.toArray(String[]::new))) {
      return Set
          .copyOf(((ProcessEngineConfigurationImpl) application
              .getBean(ProcessEngine.class)
              .getProcessEngineConfiguration()).getAllowedFilterExpressions());
    }

  }

  @Test
  @DisplayName("Without the key the engine allows the expressions of its own list")
  public void withoutTheKeyTheTasklistsExpressionsAreAllowed() {

    assertEquals(
        ExpressionWhitelistValidator.DEFAULT_ALLOWED_EXPRESSIONS,
        allowedFilterExpressions("c7-webapps-filter-default"));

  }

  @Test
  @DisplayName("A key the application sets wins, also an empty one")
  public void theApplicationsKeyWins() {

    assertEquals(
        Set.of("${currentUser()}"),
        allowedFilterExpressions(
            "c7-webapps-filter-one",
            "--vanillabp.adapters.cibseven.allowed-filter-expressions=${currentUser()}"));
    assertEquals(
        Set.of(),
        allowedFilterExpressions("c7-webapps-filter-none",
            "--vanillabp.adapters.cibseven.allowed-filter-expressions="));

  }

}
