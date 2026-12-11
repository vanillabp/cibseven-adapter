package io.vanillabp.cibseven.springboot.webapps;

import org.cibseven.bpm.engine.impl.ExpressionWhitelistValidator;
import org.cibseven.bpm.engine.impl.cfg.ProcessEngineConfigurationImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.vanillabp.cibseven.engine.CibSevenEngineCustomizer;
import io.vanillabp.cibseven.engine.CibSevenEngineProperties;
import io.vanillabp.cibseven.engine.CibSevenExpressionHardening;
import io.vanillabp.cibseven.springboot.VanillaBpCibSevenProperties;

/**
 * Allows the expressions which the tasklist of CIB seven's web applications writes into its
 * filters, where the application does not set
 * <code>vanillabp.adapters.&lt;id&gt;.allowed-filter-expressions</code> itself.
 * <p>
 * The adapter allows no expression in a task query or a filter by default, because VanillaBP
 * writes no such query. The tasklist does: a filter like "my tasks" holds
 * <code>${currentUser()}</code>. So this module, which brings the tasklist, puts in the
 * engine's own list ({@link ExpressionWhitelistValidator#DEFAULT_ALLOWED_EXPRESSIONS}). An
 * application which sets the key, also to an empty list, gets exactly what it wrote. See
 * decision 13 in the repository's DECISIONS.md.
 */
public class CibSevenWebappsFilterExpressions implements CibSevenEngineCustomizer {

  private static final Logger log = LoggerFactory.getLogger(CibSevenWebappsFilterExpressions.class);

  private final VanillaBpCibSevenProperties properties;

  /**
   * One per application.
   *
   * @param properties The adapter's keys, to find out whether the application set the list
   */
  public CibSevenWebappsFilterExpressions(
      final VanillaBpCibSevenProperties properties) {

    this.properties = properties;

  }

  @Override
  public void customize(
      final String adapterId,
      final ProcessEngineConfigurationImpl configuration) {

    final CibSevenEngineProperties keys = properties
        .getAdapters()
        .get(adapterId);
    if ((keys != null) && keys.hasAllowedFilterExpressions()) {
      return;
    }
    configuration
        .setAllowedFilterExpressions(String.join(";", ExpressionWhitelistValidator.DEFAULT_ALLOWED_EXPRESSIONS));
    log
        .info(
            """
                CibSeven[{}]: task queries and filters may use the expressions the tasklist of the web \
                applications writes, like '${currentUser()}'. Set '{}' to allow others.""",
            adapterId,
            CibSevenExpressionHardening.propertyKeyOf(adapterId,
                CibSevenExpressionHardening.ALLOWED_FILTER_EXPRESSIONS_KEY));

  }

}
