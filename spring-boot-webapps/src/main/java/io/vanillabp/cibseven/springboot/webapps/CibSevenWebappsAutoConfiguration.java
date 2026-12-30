package io.vanillabp.cibseven.springboot.webapps;

import org.cibseven.bpm.spring.boot.starter.property.CamundaBpmProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import io.vanillabp.cibseven.CibSevenAdapter;
import io.vanillabp.cibseven.springboot.engine.CibSevenEngineHolder;
import io.vanillabp.cibseven.springboot.processservice.CibSevenProcessServiceConfiguration;
import io.vanillabp.integration.adapter.spi.AdapterConfigurationKeys;

/**
 * Serves CIB seven's web applications against the engines VanillaBP built. Which of them,
 * the new webclient or the classic ones, says {@link CibSevenWebappsUi}.
 *
 * <p>
 * Two things are needed for that, and neither is obvious.
 * </p>
 *
 * <ol>
 * <li>Camunda's webapp auto-configuration only applies when a {@link CamundaBpmProperties}
 * bean exists. That bean normally comes with Camunda's engine auto-configuration. This
 * module switches that one off, because it would build a second engine (see
 * {@link CibSevenWebappsEnvironmentPostProcessor}). So this module adds the properties
 * bean itself. Its defaults are what the webapps need, including the path
 * <code>/camunda</code>.</li>
 * <li>The webapps find engines through the runtime container, not through beans. So
 * {@link CibSevenWebappsRegistration} registers VanillaBP's engines there.</li>
 * </ol>
 */
@AutoConfiguration(after = CibSevenProcessServiceConfiguration.class)
@ConditionalOnWebApplication(type = Type.SERVLET)
@EnableConfigurationProperties({
    CamundaBpmProperties.class, CibSevenWebappsProperties.class, CibSevenWebappsUiProperties.class
})
public class CibSevenWebappsAutoConfiguration {

  /**
   * Spring Boot builds the class to read the bean method below.
   */
  public CibSevenWebappsAutoConfiguration() {

  }

  /**
   * Registers VanillaBP's engines with the Camunda webapps, so Cockpit, Tasklist and Admin
   * show them. The engines are resolved lazily. They are built while the context
   * refreshes, and this bean is defined before that.
   *
   * @param engines The engines VanillaBP built, one per configured adapter id
   * @param properties Which adapter ids the webapps serve, and who the administrator is
   * @return The registration, which runs when the context is ready
   */
  @Bean
  public CibSevenWebappsRegistration vanillaBpCibSevenWebappsRegistration(
      final ObjectProvider<CibSevenEngineHolder> engines,
      final CibSevenWebappsProperties properties) {

    return new CibSevenWebappsRegistration(engines, properties);

  }

  /**
   * Allows the expressions the tasklist writes into its filters, where the application does
   * not set the list itself.
   *
   * @param properties The adapter's keys
   * @return The customizer, which each engine asks while it is built
   */
  @Bean
  public CibSevenWebappsFilterExpressions vanillaBpCibSevenWebappsFilterExpressions(
      final io.vanillabp.cibseven.springboot.VanillaBpCibSevenProperties properties) {

    return new CibSevenWebappsFilterExpressions(properties);

  }

  /**
   * Names the keys this module reads. They are added to the ones of the adapter, so the platform
   * knows which adapter type reads them.
   *
   * @return The keys below <code>webapps</code>
   */
  @Bean
  public static AdapterConfigurationKeys vanillaBpCibSevenWebappsConfigurationKeys() {

    return AdapterConfigurationKeys
        .of(
            CibSevenAdapter.ADAPTER_TYPE,
            AdapterConfigurationKeys
                .atTheAdapter(
                    "webapps.enabled",
                    "webapps.admin-user.id",
                    "webapps.admin-user.password",
                    "webapps.admin-user.first-name",
                    "webapps.admin-user.last-name",
                    "webapps.admin-user.email"));

  }

}
