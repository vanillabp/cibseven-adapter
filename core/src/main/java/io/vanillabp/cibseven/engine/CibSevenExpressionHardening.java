package io.vanillabp.cibseven.engine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

import org.cibseven.bpm.engine.impl.cfg.ProcessEngineConfigurationImpl;
import org.cibseven.bpm.impl.juel.ExpressionAccessPolicy;
import org.cibseven.bpm.impl.juel.ExpressionHardeningMode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The security settings of CIB seven 3.0 for expressions, scripts and task types, for both
 * platforms. Every setting has a key at <code>vanillabp.adapters.&lt;id&gt;.*</code>, and every
 * default allows only what VanillaBP itself uses. Leaving that path needs a key which says so.
 * Decision 13 in the repository's DECISIONS.md says why each default is what it is.
 * <ul>
 *   <li><code>expression-hardening-mode</code>: <code>off</code>, <code>report</code> or
 *       <code>enforce</code>. Default <code>enforce</code>. It decides what happens when an
 *       expression breaks the deny list or a model uses something the allow list does not
 *       name.</li>
 *   <li><code>execution-allow-list</code>: the task types and script languages the engine may
 *       run. Default <code>[external]</code>. An empty list allows nothing.</li>
 *   <li><code>denied-expression-access</code>: entries added to the deny list. The deny list
 *       starts with the engine's defaults and the adapter's own entries
 *       ({@link #ADAPTER_DENIED_EXPRESSION_ACCESS}). An entry <code>-name</code> removes a
 *       default of either.</li>
 *   <li><code>filter-expression-whitelist-enabled</code>: whether an expression in a task query
 *       or a filter may only be one of <code>allowed-filter-expressions</code>. Default
 *       <code>true</code>.</li>
 *   <li><code>allowed-filter-expressions</code>: the expressions such a query may use. Default
 *       none, so a query may only hold plain values. The module of CIB seven's web applications
 *       allows the engine's list, because its tasklist writes those expressions.</li>
 * </ul>
 * The adapter sets these settings itself, so {@link CibSevenAdapterSettingsGuard} watches
 * them as well, although they have keys. See decision 13 in the repository's DECISIONS.md.
 */
public final class CibSevenExpressionHardening {

  private static final Logger log = LoggerFactory.getLogger(CibSevenExpressionHardening.class);

  /** The key of the mode. */
  public static final String MODE_KEY = "expression-hardening-mode";

  /** The key of the allow list. */
  public static final String EXECUTION_ALLOW_LIST_KEY = "execution-allow-list";

  /** The key of the entries added to the deny list. */
  public static final String DENIED_EXPRESSION_ACCESS_KEY = "denied-expression-access";

  /** The key which switches the check of query expressions. */
  public static final String FILTER_EXPRESSION_WHITELIST_ENABLED_KEY = "filter-expression-whitelist-enabled";

  /** The key of the expressions a query may use. */
  public static final String ALLOWED_FILTER_EXPRESSIONS_KEY = "allowed-filter-expressions";

  /** The mode the adapter starts with, the engine's own default. */
  public static final String DEFAULT_MODE = ProcessEngineConfigurationImpl.EXPRESSION_HARDENING_MODE_ENFORCE;

  /**
   * The allow list the adapter starts with. VanillaBP itself uses no external tasks. The entry
   * is there for a task which something else serves: the application marks it with the property
   * {@code implemented-externally: true}, and that property is the consent, task by task (see
   * <a href="https://github.com/vanillabp/adapter-platform-integration/wiki/Workflow-tasks#a-task-something-else-serves">A task something else serves</a>). The adapter refuses every external task
   * without the mark while it deploys.
   */
  public static final List<String> DEFAULT_EXECUTION_ALLOW_LIST = List.of("external");

  /**
   * What the adapter adds to the engine's deny list. A task is wired by the name of its task
   * definition, and a condition reads the attributes of the workflow aggregate. Neither needs
   * the engine's services. Through them an expression could start, change or delete any
   * workflow. The type entry denies every object which implements
   * {@code ProcessEngineServices}, the engine included, wherever an expression meets one. The
   * two member entries stop <code>execution.processEngineServices</code> and
   * <code>execution.processEngine</code> before the call, for an execution, a task and a case
   * execution alike.
   */
  public static final List<String> ADAPTER_DENIED_EXPRESSION_ACCESS = List
      .of(
          "org.cibseven.bpm.engine.ProcessEngineServices",
          "org.cibseven.bpm.engine.delegate.ProcessEngineServicesAware#getProcessEngineServices",
          "org.cibseven.bpm.engine.delegate.ProcessEngineServicesAware#getProcessEngine");

  /**
   * What the engine gets when the allow list is empty. The engine reads an empty allow list
   * as "check nothing", which would allow every task type and every script language. For
   * this adapter an empty list means "allow nothing". So the engine gets one entry which no
   * task type and no script language has. The check stays on and refuses everything. The
   * word is also what an application writes on Quarkus, where an empty value counts as no
   * value. Switching the check off is <code>expression-hardening-mode: off</code>.
   */
  public static final String NOTHING_ALLOWED = "none";

  private CibSevenExpressionHardening() {
    // static helper
  }

  /**
   * The key spelled out for one adapter id, for a message.
   *
   * @param adapterId The adapter id
   * @param key One of the keys of this class
   * @return {@code vanillabp.adapters.<id>.<key>}
   */
  public static String propertyKeyOf(
      final String adapterId,
      final String key) {

    return "vanillabp.adapters.%s.%s".formatted(adapterId, key);

  }

  /**
   * Checks the keys of one adapter id. Every problem found is in the one message, so a
   * developer fixes them all with one restart.
   *
   * @param adapterId The adapter id
   * @param properties The adapter id's engine settings
   * @throws CibSevenStartupExplanation If a key holds a value the engine would refuse
   */
  public static void validate(
      final String adapterId,
      final CibSevenEngineProperties properties) {

    final var problems = new ArrayList<String>();
    modeProblem(adapterId, properties.getExpressionHardeningMode()).ifPresent(problems::add);
    problems.addAll(allowListProblems(adapterId, properties.getExecutionAllowList()));
    deniedAccessProblem(adapterId, properties.getDeniedExpressionAccess()).ifPresent(problems::add);
    problems.addAll(filterExpressionProblems(adapterId, properties.getAllowedFilterExpressions()));
    if (problems.isEmpty()) {
      return;
    }
    throw new CibSevenStartupExplanation(
        """
            CIB seven adapter '%s' cannot start its engine, because these security keys hold values \
            the engine does not accept:
            %s"""
            .formatted(adapterId, String.join("\n", problems)), """
                Fix the values named above. Each line says what to write.""", null);

  }

  /**
   * Applies the keys to an engine which is about to be built. It is called for every adapter
   * id, so the engine's own defaults never decide. It checks the keys first.
   *
   * @param adapterId The adapter id whose engine is being built
   * @param configuration The engine configuration, before the engine is built
   * @param properties The adapter id's engine settings
   * @throws CibSevenStartupExplanation If a key holds a value the engine would refuse
   */
  public static void applyTo(
      final String adapterId,
      final ProcessEngineConfigurationImpl configuration,
      final CibSevenEngineProperties properties) {

    validate(adapterId, properties);

    configuration.setExpressionHardeningMode(properties.getExpressionHardeningMode().trim());
    configuration.setExecutionAllowList(executionAllowListFor(properties.getExecutionAllowList()));
    configuration.setDeniedExpressionAccess(deniedExpressionAccessFor(properties.getDeniedExpressionAccess()));
    configuration.setEnableFilterExpressionWhitelist(properties.isFilterExpressionWhitelistEnabled());
    // the engine replaces its list with this one. An empty text gives an empty list, so a
    // query may then hold plain values only
    configuration.setAllowedFilterExpressions(String.join(";", properties.getAllowedFilterExpressions()));

    // a script runs only when a workflow reaches it, and that is when the engine checks its
    // language. This listener names the blocked languages already when a model is parsed
    final var postListeners = configuration.getCustomPostBPMNParseListeners() == null
        ? new ArrayList<org.cibseven.bpm.engine.impl.bpmn.parser.BpmnParseListener>()
        : new ArrayList<>(configuration.getCustomPostBPMNParseListeners());
    postListeners.add(new CibSevenExecutionAllowListGuide(adapterId));
    configuration.setCustomPostBPMNParseListeners(postListeners);

    if (opensAnything(properties)) {
      log
          .info(
              """
                  CibSeven[{}]: the engine's security settings differ from the adapter's defaults: \
                  mode '{}', allowed task types and script languages {}, added deny entries {}, \
                  check of query expressions {}, allowed query expressions {}.""",
              adapterId,
              properties.getExpressionHardeningMode(),
              properties.getExecutionAllowList(),
              properties.getDeniedExpressionAccess(),
              properties.isFilterExpressionWhitelistEnabled()
                  ? "on"
                  : "off",
              properties.getAllowedFilterExpressions());
    }

  }

  /**
   * The settings of this class which {@link CibSevenAdapterSettingsGuard} watches, added to the
   * ones a platform passes.
   *
   * @param platformSettings The settings only the platform has
   * @return Both lists in one
   */
  public static List<CibSevenAdapterSettingsGuard.Setting> withWatchedSettings(
      final Collection<CibSevenAdapterSettingsGuard.Setting> platformSettings) {

    final var settings = new ArrayList<>(platformSettings);
    settings
        .add(CibSevenAdapterSettingsGuard.Setting
            .value("expressionHardeningMode", ProcessEngineConfigurationImpl::getExpressionHardeningMode));
    settings
        .add(CibSevenAdapterSettingsGuard.Setting
            .value("executionAllowList", configuration -> sorted(configuration.getExecutionAllowList())));
    settings
        .add(CibSevenAdapterSettingsGuard.Setting
            .value("deniedExpressionAccess", ProcessEngineConfigurationImpl::getDeniedExpressionAccess));
    settings
        .add(CibSevenAdapterSettingsGuard.Setting
            .value("enableFilterExpressionWhitelist",
                ProcessEngineConfigurationImpl::isEnableFilterExpressionWhitelist));
    settings
        .add(CibSevenAdapterSettingsGuard.Setting
            .value("allowedFilterExpressions", configuration -> sorted(configuration.getAllowedFilterExpressions())));
    return settings;

  }

  /**
   * A set of the engine as one text, sorted, so the guard's message shows the entries and two
   * equal sets compare equal.
   */
  private static String sorted(
      final Collection<String> entries) {

    return entries == null
        ? ""
        : String.join(",", new java.util.TreeSet<>(entries));

  }

  /**
   * The allow list as the engine takes it: names joined by commas. An empty list becomes
   * {@link #NOTHING_ALLOWED}, see there.
   *
   * @param entries The names of the key
   * @return The text for {@code setExecutionAllowList}
   */
  static String executionAllowListFor(
      final List<String> entries) {

    if (entries.isEmpty()) {
      return NOTHING_ALLOWED;
    }
    return String.join(",", entries);

  }

  /**
   * The deny entries as the engine takes them. The adapter's own entries are added, unless
   * the key removes one of them with <code>-entry</code>. Such a removal is not passed on,
   * because the engine accepts the removal of its own defaults only.
   *
   * @param entries The entries of the key
   * @return The text for {@code setDeniedExpressionAccess}
   */
  static String deniedExpressionAccessFor(
      final List<String> entries) {

    final var result = new LinkedHashSet<>(ADAPTER_DENIED_EXPRESSION_ACCESS);
    final var passedOn = new ArrayList<String>();
    for (final var raw : entries) {
      final var entry = raw.trim();
      if (entry.startsWith("-") && ADAPTER_DENIED_EXPRESSION_ACCESS.contains(entry.substring(1).trim())) {
        result.remove(entry.substring(1).trim());
      } else {
        passedOn.add(entry);
      }
    }
    final var all = new ArrayList<>(result);
    all.addAll(passedOn);
    return String.join(",", all);

  }

  private static boolean opensAnything(
      final CibSevenEngineProperties properties) {

    return !DEFAULT_MODE.equalsIgnoreCase(properties.getExpressionHardeningMode()) || !DEFAULT_EXECUTION_ALLOW_LIST
        .equals(properties.getExecutionAllowList()) || !properties.getDeniedExpressionAccess().isEmpty() || !properties
            .isFilterExpressionWhitelistEnabled() || !properties.getAllowedFilterExpressions().isEmpty();

  }

  private static java.util.Optional<String> modeProblem(
      final String adapterId,
      final String mode) {

    final var allowed = List
        .of(
            ProcessEngineConfigurationImpl.EXPRESSION_HARDENING_MODE_OFF,
            ProcessEngineConfigurationImpl.EXPRESSION_HARDENING_MODE_REPORT,
            ProcessEngineConfigurationImpl.EXPRESSION_HARDENING_MODE_ENFORCE);
    if ((mode != null) && allowed.contains(mode.trim().toLowerCase(Locale.ROOT))) {
      return java.util.Optional.empty();
    }
    return java.util.Optional
        .of("  - '%s' is '%s'. Write 'off', 'report' or 'enforce'. 'enforce' is the default."
            .formatted(propertyKeyOf(adapterId, MODE_KEY), mode));

  }

  private static List<String> allowListProblems(
      final String adapterId,
      final List<String> entries) {

    final var key = propertyKeyOf(adapterId, EXECUTION_ALLOW_LIST_KEY);
    final var problems = new ArrayList<String>();
    for (final var entry : entries) {
      if ((entry == null) || entry.isBlank()) {
        problems
            .add("  - '%s' has an empty entry. Remove it. An empty list allows nothing.".formatted(key));
      } else if (entry.startsWith("-") || entry.contains("*")) {
        problems
            .add("""
                  - '%s' has the entry '%s'. The list names what is allowed, so write the name alone, \
                for example 'groovy'. To forbid something, leave it out of the list.""".formatted(key, entry));
      } else
        if (!entry.strip().equals(entry) || entry.chars().anyMatch(Character::isWhitespace) || entry.contains(",")) {
          problems
              .add("""
                    - '%s' has the entry '%s'. An entry is one name without blanks or commas, for example \
                  'external' or 'groovy'.""".formatted(key, entry));
        }
    }
    return problems;

  }

  private static java.util.Optional<String> deniedAccessProblem(
      final String adapterId,
      final List<String> entries) {

    final var key = propertyKeyOf(adapterId, DENIED_EXPRESSION_ACCESS_KEY);
    for (final var raw : entries) {
      final var entry = raw == null
          ? ""
          : raw.trim();
      if (entry.isEmpty() || entry.contains(",")) {
        return java.util.Optional
            .of("  - '%s' has the entry '%s'. Each entry is one name, without commas.".formatted(key, raw));
      }
      if (entry.startsWith("-")) {
        final var removed = entry.substring(1).trim();
        if (!ADAPTER_DENIED_EXPRESSION_ACCESS.contains(removed) && !Arrays
            .asList(ExpressionAccessPolicy.DEFAULT_DENIED_EXPRESSION_ACCESS.split(","))
            .contains(removed)) {
          return java.util.Optional
              .of("""
                    - '%s' removes '%s', which is no default. Only a default can be removed. The \
                  engine's defaults are %s, and the adapter adds %s."""
                  .formatted(key, removed, ExpressionAccessPolicy.DEFAULT_DENIED_EXPRESSION_ACCESS,
                      String.join(",", ADAPTER_DENIED_EXPRESSION_ACCESS)));
        }
      }
    }
    try {
      ExpressionAccessPolicy.create(deniedExpressionAccessFor(entries), ExpressionHardeningMode.ENFORCE);
      return java.util.Optional.empty();
    } catch (final IllegalArgumentException invalid) {
      return java.util.Optional
          .of("""
                - '%s': %s. An entry is a type or package ('java.lang.Runtime'), a member \
              ('com.example.Admin#delete'), a name ('getClass') or a function ('lang:import')."""
              .formatted(key, invalid.getMessage()));
    }

  }

  private static List<String> filterExpressionProblems(
      final String adapterId,
      final List<String> entries) {

    final var key = propertyKeyOf(adapterId, ALLOWED_FILTER_EXPRESSIONS_KEY);
    final var problems = new ArrayList<String>();
    for (final var entry : entries) {
      if ((entry == null) || entry.isBlank() || entry.contains(";")) {
        problems
            .add("""
                  - '%s' has the entry '%s'. Each entry is one expression without ';', for example \
                '${currentUser()}'. An empty list allows plain values only.""".formatted(key, entry));
      }
    }
    return problems;

  }

}
