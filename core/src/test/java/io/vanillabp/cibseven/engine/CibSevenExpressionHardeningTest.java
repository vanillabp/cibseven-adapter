package io.vanillabp.cibseven.engine;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import org.cibseven.bpm.engine.ProcessEngine;
import org.cibseven.bpm.engine.ProcessEngineException;
import org.cibseven.bpm.engine.impl.cfg.AbstractProcessEnginePlugin;
import org.cibseven.bpm.engine.impl.cfg.ProcessEngineConfigurationImpl;
import org.cibseven.bpm.engine.impl.cfg.StandaloneInMemProcessEngineConfiguration;
import org.cibseven.bpm.impl.juel.ExpressionAccessPolicy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.vanillabp.integration.test.utils.CapturedOutput;
import io.vanillabp.integration.test.utils.SuppressOutputExtension;

/**
 * The security keys of CIB seven 3.0 against a real engine on H2: what each default lets
 * through and what it refuses, what a key opens, how the keys are checked, and that a plugin
 * may not change what the keys set. The same on a booted application is
 * {@code CibSevenExpressionHardeningIT} (Spring Boot) and
 * {@code CibSevenExpressionHardeningTest} (Quarkus).
 */
@ExtendWith(SuppressOutputExtension.class)
public class CibSevenExpressionHardeningTest {

  private static final String ALLOW_LIST_KEY = "vanillabp.adapters.cs.execution-allow-list";

  /** The part of a message which names the blocked script task. */
  private static final String SCRIPT_USE = "script language 'juel' at 'Script'";

  private static final String SHELL_MODEL = """
      <?xml version="1.0" encoding="UTF-8"?>
      <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
          xmlns:camunda="http://camunda.org/schema/1.0/bpmn" id="d" targetNamespace="t">
        <bpmn:process id="ShellProcess" isExecutable="true" camunda:historyTimeToLive="P1D">
          <bpmn:startEvent id="Start" />
          <bpmn:sequenceFlow id="f1" sourceRef="Start" targetRef="Shell" />
          <bpmn:serviceTask id="Shell" camunda:type="shell">
            <bpmn:extensionElements>
              <camunda:field name="command" stringValue="true" />
            </bpmn:extensionElements>
          </bpmn:serviceTask>
          <bpmn:sequenceFlow id="f2" sourceRef="Shell" targetRef="End" />
          <bpmn:endEvent id="End" />
        </bpmn:process>
      </bpmn:definitions>
      """;

  private static final String EXTERNAL_MODEL = SHELL_MODEL
      .replace("ShellProcess", "ExternalProcess")
      .replace("camunda:type=\"shell\"", "camunda:type=\"external\" camunda:topic=\"work\"")
      .replace("<camunda:field name=\"command\" stringValue=\"true\" />", "");

  private static final String SCRIPT_MODEL = """
      <?xml version="1.0" encoding="UTF-8"?>
      <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
          xmlns:camunda="http://camunda.org/schema/1.0/bpmn" id="d" targetNamespace="t">
        <bpmn:process id="ScriptProcess" isExecutable="true" camunda:historyTimeToLive="P1D">
          <bpmn:startEvent id="Start" />
          <bpmn:sequenceFlow id="f1" sourceRef="Start" targetRef="Script" />
          <bpmn:scriptTask id="Script" scriptFormat="juel" camunda:resultVariable="result">
            <bpmn:script>${'done'}</bpmn:script>
          </bpmn:scriptTask>
          <bpmn:sequenceFlow id="f2" sourceRef="Script" targetRef="Wait" />
          <bpmn:userTask id="Wait" />
          <bpmn:sequenceFlow id="f3" sourceRef="Wait" targetRef="End" />
          <bpmn:endEvent id="End" />
        </bpmn:process>
      </bpmn:definitions>
      """;

  /** A condition in a script language on the flow to the user task. */
  private static final String CONDITION_MODEL = """
      <?xml version="1.0" encoding="UTF-8"?>
      <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
          xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
          xmlns:camunda="http://camunda.org/schema/1.0/bpmn" id="d" targetNamespace="t">
        <bpmn:process id="ConditionProcess" isExecutable="true" camunda:historyTimeToLive="P1D">
          <bpmn:startEvent id="Start" />
          <bpmn:sequenceFlow id="f1" sourceRef="Start" targetRef="Choice" />
          <bpmn:exclusiveGateway id="Choice" default="ToEnd" />
          <bpmn:sequenceFlow id="ToWait" sourceRef="Choice" targetRef="Wait">
            <bpmn:conditionExpression xsi:type="bpmn:tFormalExpression" language="juel">${true}</bpmn:conditionExpression>
          </bpmn:sequenceFlow>
          <bpmn:sequenceFlow id="ToEnd" sourceRef="Choice" targetRef="End" />
          <bpmn:userTask id="Wait" />
          <bpmn:sequenceFlow id="f2" sourceRef="Wait" targetRef="End" />
          <bpmn:endEvent id="End" />
        </bpmn:process>
      </bpmn:definitions>
      """;

  /** A listener with a script on the user task. */
  private static final String LISTENER_MODEL = """
      <?xml version="1.0" encoding="UTF-8"?>
      <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
          xmlns:camunda="http://camunda.org/schema/1.0/bpmn" id="d" targetNamespace="t">
        <bpmn:process id="ListenerProcess" isExecutable="true" camunda:historyTimeToLive="P1D">
          <bpmn:startEvent id="Start" />
          <bpmn:sequenceFlow id="f1" sourceRef="Start" targetRef="Wait" />
          <bpmn:userTask id="Wait">
            <bpmn:extensionElements>
              <camunda:executionListener event="start">
                <camunda:script scriptFormat="juel">${execution.setVariable('result', 'heard')}</camunda:script>
              </camunda:executionListener>
            </bpmn:extensionElements>
          </bpmn:userTask>
          <bpmn:sequenceFlow id="f2" sourceRef="Wait" targetRef="End" />
          <bpmn:endEvent id="End" />
        </bpmn:process>
      </bpmn:definitions>
      """;

  /** An expression of the shape the adapter way writes, and one which reaches for the engine. */
  private static final String EXPRESSION_MODEL = """
      <?xml version="1.0" encoding="UTF-8"?>
      <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
          xmlns:camunda="http://camunda.org/schema/1.0/bpmn" id="d" targetNamespace="t">
        <bpmn:process id="ExpressionProcess" isExecutable="true" camunda:historyTimeToLive="P1D">
          <bpmn:startEvent id="Start" />
          <bpmn:sequenceFlow id="f1" sourceRef="Start" targetRef="Expression" />
          <bpmn:serviceTask id="Expression" camunda:expression="%s" camunda:resultVariable="result" />
          <bpmn:sequenceFlow id="f2" sourceRef="Expression" targetRef="Wait" />
          <bpmn:userTask id="Wait" />
          <bpmn:sequenceFlow id="f3" sourceRef="Wait" targetRef="End" />
          <bpmn:endEvent id="End" />
        </bpmn:process>
      </bpmn:definitions>
      """;

  private static final String ADAPTER_WAY = "${items[1].itemId == 'b' &amp;&amp; amount &gt; 100 &amp;&amp; now() != null &amp;&amp; items.size() == 2}";

  private static final String ENGINE_SERVICES = "${execution.processEngineServices.runtimeService != null}";

  /** Changes the allow list before the engine is built. */
  public static class AllowListPlugin extends AbstractProcessEnginePlugin {

    @Override
    public void preInit(
        final ProcessEngineConfigurationImpl configuration) {
      configuration.setExecutionAllowList("external,shell");
    }

  }

  private static void withEngine(
      final String database,
      final CibSevenEngineProperties properties,
      final Consumer<ProcessEngine> test) {

    withEngine(database, properties, false, test);

  }

  /**
   * @param keepTables Whether the tables stay when the engine closes, so that a second engine
   *     finds what the first one deployed
   */
  private static void withEngine(
      final String database,
      final CibSevenEngineProperties properties,
      final boolean keepTables,
      final Consumer<ProcessEngine> test) {

    final var configuration = new StandaloneInMemProcessEngineConfiguration();
    configuration.setJdbcUrl("jdbc:h2:mem:%s;DB_CLOSE_DELAY=-1".formatted(database));
    if (keepTables) {
      configuration.setDatabaseSchemaUpdate(ProcessEngineConfigurationImpl.DB_SCHEMA_UPDATE_TRUE);
    }
    configuration.setJobExecutorActivate(false);
    CibSevenExpressionHardening.applyTo("cs", configuration, properties);
    final var engine = configuration.buildProcessEngine();
    try {
      test.accept(engine);
    } finally {
      engine.close();
    }

  }

  private static void deploy(
      final ProcessEngine engine,
      final String model) {

    engine
        .getRepositoryService()
        .createDeployment()
        .addString("model.bpmn", model)
        .deploy();

  }

  private static Object startAndReadResult(
      final ProcessEngine engine,
      final String processId,
      final Map<String, Object> variables) {

    final var instance = engine
        .getRuntimeService()
        .startProcessInstanceByKey(processId, variables);
    return engine
        .getRuntimeService()
        .getVariable(instance.getId(), "result");

  }

  private static String messagesOf(
      final Throwable failure) {

    final var text = new StringBuilder();
    for (var current = failure; current != null; current = current.getCause() == current
        ? null
        : current.getCause()) {
      text.append(current.getMessage()).append('\n');
    }
    return text.toString();

  }

  @Test
  @DisplayName("Without a key the engine gets the adapter's defaults")
  public void theDefaultsAreTheAdapterWay() {

    final var configuration = new StandaloneInMemProcessEngineConfiguration();
    configuration.setExpressionHardeningMode("report");

    CibSevenExpressionHardening.applyTo("cs", configuration, new CibSevenEngineProperties());

    assertEquals("enforce", configuration.getExpressionHardeningMode());
    assertEquals(Set.of("external"), configuration.getExecutionAllowList());
    assertTrue(configuration.isEnableFilterExpressionWhitelist());
    // the engine splits the text at ';'. An empty list must give no entry at all, not one
    // blank entry
    assertEquals(Set.of(), configuration.getAllowedFilterExpressions());
    final var denied = configuration
        .getExpressionAccessPolicy()
        .getDeniedEntries();
    assertTrue(denied.containsAll(CibSevenExpressionHardening.ADAPTER_DENIED_EXPRESSION_ACCESS), denied::toString);
    assertTrue(denied.containsAll(List.of(ExpressionAccessPolicy.DEFAULT_DENIED_EXPRESSION_ACCESS.split(","))),
        denied::toString);

  }

  @Test
  @DisplayName("An empty allow list allows nothing, although the engine reads an empty list as no check")
  public void anEmptyAllowListAllowsNothing() {

    assertEquals(CibSevenExpressionHardening.NOTHING_ALLOWED, CibSevenExpressionHardening.executionAllowListFor(List
        .of()));
    final var properties = new CibSevenEngineProperties();
    properties.setExecutionAllowList(List.of());

    withEngine("hardening-empty-allow-list", properties, engine -> {
      final var external = assertThrows(RuntimeException.class, () -> deploy(engine, EXTERNAL_MODEL));
      assertTrue(messagesOf(external).contains("'external' at 'Shell'"), () -> messagesOf(external));
    });

  }

  @Test
  @DisplayName("A shell task ends the deployment, and the message names the element and the key")
  public void aShellTaskIsRefused() {

    withEngine("hardening-shell-refused", new CibSevenEngineProperties(), engine -> {
      final var failure = assertThrows(RuntimeException.class, () -> deploy(engine, SHELL_MODEL));
      final var message = messagesOf(failure);
      assertTrue(message.contains(
          "The BPMN process 'ShellProcess' uses what the engine of CIB seven adapter 'cs' does not allow: task type 'shell' at 'Shell'"),
          message);
      assertTrue(message.contains("add its name to '"
          + ALLOW_LIST_KEY
          + "' (now [external])"), message);
      // an external task is what VanillaBP itself uses, so it deploys
      assertDoesNotThrow(() -> deploy(engine, EXTERNAL_MODEL));
    });

  }

  @Test
  @DisplayName("The key opens the shell task, and so does the mode 'report'")
  public void theKeyOpensTheShellTask() {

    final var allowed = new CibSevenEngineProperties();
    allowed.setExecutionAllowList(List.of("external", "shell"));
    withEngine("hardening-shell-allowed", allowed, engine -> assertDoesNotThrow(() -> deploy(engine, SHELL_MODEL)));

    final var reported = new CibSevenEngineProperties();
    reported.setExpressionHardeningMode("report");
    withEngine("hardening-shell-reported", reported, engine -> assertDoesNotThrow(() -> deploy(engine, SHELL_MODEL)));

  }

  /** Starts the workflow of each script model and says what it did. */
  private static void runEachScript(
      final ProcessEngine engine) {

    assertEquals("done", startAndReadResult(engine, "ScriptProcess", Map.of()));
    startAndReadResult(engine, "ConditionProcess", Map.of());
    // the condition chose the flow to the user task, not the default flow to the end
    assertEquals(1, engine
        .getTaskService()
        .createTaskQuery()
        .processDefinitionKey("ConditionProcess")
        .count());
    assertEquals("heard", startAndReadResult(engine, "ListenerProcess", Map.of()));

  }

  @ParameterizedTest(name = "{0}")
  @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
      "script task | SCRIPT | 'ScriptProcess' | script language 'juel' at 'Script'", "condition   | CONDITION | 'ConditionProcess' | script language 'juel' at the conditionExpression of 'ToWait' in line", "listener    | LISTENER | 'ListenerProcess' | script language 'juel' at the executionListener of 'Wait' in line"
  })
  @DisplayName("A script ends a new deployment, and the message names the element, the language and the key")
  public void aScriptIsRefused(
      final String kind,
      final String model,
      final String process,
      final String use) {

    withEngine("hardening-script-refused", new CibSevenEngineProperties(), engine -> {
      final var failure = assertThrows(RuntimeException.class, () -> deploy(engine, modelOf(model)));
      final var message = messagesOf(failure);
      assertTrue(message.contains("The BPMN process "
          + process
          + " uses what the engine of CIB seven adapter 'cs' does not allow: "
          + use), message);
      assertTrue(message.contains("add its name to '"
          + ALLOW_LIST_KEY
          + "' (now [external])"), message);
    });

  }

  private static String modelOf(
      final String name) {

    return switch (name) {
      case "SCRIPT" -> SCRIPT_MODEL;
      case "CONDITION" -> CONDITION_MODEL;
      default -> LISTENER_MODEL;
    };

  }

  @Test
  @DisplayName("With the language in the allow list each script deploys and runs, and nothing is warned")
  public void theKeyOpensTheScripts(
      final CapturedOutput output) {

    final var alreadyLogged = output
        .getAll()
        .length();
    final var properties = new CibSevenEngineProperties();
    properties.setExecutionAllowList(List.of("external", "juel"));

    withEngine("hardening-script-allowed", properties, engine -> {
      deploy(engine, SCRIPT_MODEL);
      deploy(engine, CONDITION_MODEL);
      deploy(engine, LISTENER_MODEL);
      runEachScript(engine);
    });
    assertFalse(output.getAll().substring(alreadyLogged).contains(SCRIPT_USE));

  }

  @Test
  @DisplayName("In the mode 'report' each script deploys and runs, with a WARN which names the key")
  public void theModeReportOnlyWarns(
      final CapturedOutput output) {

    final var alreadyLogged = output
        .getAll()
        .length();
    final var properties = new CibSevenEngineProperties();
    properties.setExpressionHardeningMode("report");

    withEngine("hardening-script-reported", properties, engine -> {
      deploy(engine, SCRIPT_MODEL);
      deploy(engine, CONDITION_MODEL);
      deploy(engine, LISTENER_MODEL);
      runEachScript(engine);
    });
    final var warning = output
        .getAll()
        .substring(alreadyLogged)
        .lines()
        .filter(line -> line.contains(SCRIPT_USE))
        .findFirst()
        .orElse("");
    assertTrue(warning.contains("WARN"), warning);
    assertTrue(warning.contains("The mode 'report' of 'vanillabp.adapters.cs.expression-hardening-mode'"), warning);
    assertTrue(warning.contains("add its name to '"
        + ALLOW_LIST_KEY
        + "'"), warning);

  }

  @Test
  @DisplayName("In the mode 'off' each script deploys and runs, and nothing is said")
  public void theModeOffSaysNothing(
      final CapturedOutput output) {

    final var alreadyLogged = output
        .getAll()
        .length();
    final var properties = new CibSevenEngineProperties();
    properties.setExpressionHardeningMode("off");

    withEngine("hardening-script-off", properties, engine -> {
      deploy(engine, SCRIPT_MODEL);
      deploy(engine, CONDITION_MODEL);
      deploy(engine, LISTENER_MODEL);
      runEachScript(engine);
    });
    assertFalse(output.getAll().substring(alreadyLogged).contains(SCRIPT_USE));

  }

  @Test
  @DisplayName("A model already in the engine stays readable with a WARN, and its script fails when it runs")
  public void aDeployedScriptIsOnlyWarned(
      final CapturedOutput output) {

    final var alreadyLogged = output
        .getAll()
        .length();
    final var opened = new CibSevenEngineProperties();
    opened.setExecutionAllowList(List.of("external", "juel"));
    withEngine("hardening-script-deployed", opened, true, engine -> deploy(engine, SCRIPT_MODEL));

    // the same tables, now with the defaults. The new engine has an empty cache, so it parses
    // the model again when the workflow starts
    withEngine("hardening-script-deployed", new CibSevenEngineProperties(), true, engine -> {
      final var failure = assertThrows(ProcessEngineException.class,
          () -> startAndReadResult(engine, "ScriptProcess", Map.of()));
      assertTrue(messagesOf(failure).contains("'juel' is not allowed by the executionAllowList"),
          () -> messagesOf(failure));
    });
    final var warning = output
        .getAll()
        .substring(alreadyLogged)
        .lines()
        .filter(line -> line.contains("is already deployed and uses what the engine does not allow: "
            + SCRIPT_USE))
        .findFirst()
        .orElse("");
    assertTrue(warning.contains("WARN"), warning);

  }

  @Test
  @DisplayName("An expression of the adapter way works, and one which reaches for the engine's services fails")
  public void theDenyListKeepsExpressionsAwayFromTheEngine() {

    // the list is transient, so the engine keeps it in memory and needs no serialization
    // format for it
    final var variables = org.cibseven.bpm.engine.variable.Variables
        .createVariables()
        .putValue("amount", 120)
        .putValueTyped("items", org.cibseven.bpm.engine.variable.Variables
            .objectValue(List.of(Map.of("itemId", "a"), Map.of("itemId", "b")), true)
            .create());

    withEngine("hardening-expressions", new CibSevenEngineProperties(), engine -> {
      deploy(engine, EXPRESSION_MODEL.formatted(ADAPTER_WAY));
      assertEquals(Boolean.TRUE, startAndReadResult(engine, "ExpressionProcess", variables));

      deploy(engine, EXPRESSION_MODEL.formatted(ENGINE_SERVICES));
      final var failure = assertThrows(ProcessEngineException.class,
          () -> startAndReadResult(engine, "ExpressionProcess", variables));
      assertTrue(messagesOf(failure)
          .contains("denied by deniedExpressionAccess entry "
              + "'org.cibseven.bpm.engine.delegate.ProcessEngineServicesAware#getProcessEngineServices'"),
          () -> messagesOf(failure));
    });

  }

  @Test
  @DisplayName("The adapter's own deny entries can be removed with '-entry'")
  public void theAdaptersEntriesCanBeRemoved() {

    final var properties = new CibSevenEngineProperties();
    properties
        .setDeniedExpressionAccess(CibSevenExpressionHardening.ADAPTER_DENIED_EXPRESSION_ACCESS
            .stream()
            .map(entry -> "-"
                + entry)
            .toList());

    withEngine("hardening-expressions-opened", properties, engine -> {
      deploy(engine, EXPRESSION_MODEL.formatted(ENGINE_SERVICES));
      assertEquals(Boolean.TRUE, startAndReadResult(engine, "ExpressionProcess", Map.of()));
    });

  }

  @Test
  @DisplayName("The adapter handles the removal of its own entries and passes everything else on")
  public void theDenyEntriesTheEngineGets() {

    assertEquals(
        String.join(",", CibSevenExpressionHardening.ADAPTER_DENIED_EXPRESSION_ACCESS),
        CibSevenExpressionHardening.deniedExpressionAccessFor(List.of()));
    assertEquals(
        "org.cibseven.bpm.engine.delegate.ProcessEngineServicesAware#getProcessEngineServices,"
            + "org.cibseven.bpm.engine.delegate.ProcessEngineServicesAware#getProcessEngine,"
            + "-java.lang.Runtime,java.lang.System",
        CibSevenExpressionHardening
            .deniedExpressionAccessFor(List
                .of("-org.cibseven.bpm.engine.ProcessEngineServices", "-java.lang.Runtime", "java.lang.System")));

  }

  /** Saves a filter for "my tasks", as the tasklist does, and runs it. */
  private static void runAFilterForMyTasks(
      final ProcessEngine engine) {

    final var filterService = engine.getFilterService();
    final var filter = filterService
        .newTaskFilter("my tasks")
        .setQuery(engine
            .getTaskService()
            .createTaskQuery()
            .taskAssigneeExpression("${currentUser()}"));
    filterService.saveFilter(filter);
    engine.getIdentityService().setAuthenticatedUserId("demo");
    try {
      filterService.list(filter.getId());
    } finally {
      engine.getIdentityService().clearAuthentication();
    }

  }

  @Test
  @DisplayName("Without the key a filter may hold no expression, with it the listed ones")
  public void filterExpressionsNeedTheKey() {

    withEngine("hardening-filter-refused", new CibSevenEngineProperties(), engine -> {
      final var failure = assertThrows(ProcessEngineException.class, () -> runAFilterForMyTasks(engine));
      assertTrue(messagesOf(failure).contains("currentUser()"), () -> messagesOf(failure));
    });

    final var properties = new CibSevenEngineProperties();
    properties.setAllowedFilterExpressions(List.of("${currentUser()}"));
    withEngine("hardening-filter-allowed", properties,
        engine -> assertDoesNotThrow(() -> runAFilterForMyTasks(engine)));

  }

  @Test
  @DisplayName("Every broken key is named in one message which says what to write")
  public void brokenKeysAreNamedTogether() {

    final var properties = new CibSevenEngineProperties();
    properties.setExpressionHardeningMode("strict");
    properties.setExecutionAllowList(List.of("-groovy", "java script"));
    properties.setDeniedExpressionAccess(List.of("-java.lang.System"));
    properties.setAllowedFilterExpressions(List.of("${now()};${currentUser()}"));

    final var failure = assertThrows(CibSevenStartupExplanation.class,
        () -> CibSevenExpressionHardening.validate("cs", properties));
    final var message = failure.getMessage();
    assertTrue(
        message.contains(
            "'vanillabp.adapters.cs.expression-hardening-mode' is 'strict'. Write 'off', 'report' or 'enforce'."),
        message);
    assertTrue(message.contains("'"
        + ALLOW_LIST_KEY
        + "' has the entry '-groovy'. The list names what is allowed"), message);
    assertTrue(message.contains("'"
        + ALLOW_LIST_KEY
        + "' has the entry 'java script'. An entry is one name without blanks"), message);
    assertTrue(
        message.contains(
            "'vanillabp.adapters.cs.denied-expression-access' removes 'java.lang.System', which is no default"),
        message);
    assertTrue(
        message
            .contains("'vanillabp.adapters.cs.allowed-filter-expressions' has the entry '${now()};${currentUser()}'"),
        message);

    final var invalidEntry = new CibSevenEngineProperties();
    invalidEntry.setDeniedExpressionAccess(List.of("java..lang"));
    final var invalid = assertThrows(CibSevenStartupExplanation.class,
        () -> CibSevenExpressionHardening.validate("cs", invalidEntry));
    assertTrue(
        invalid.getMessage().contains(
            "'vanillabp.adapters.cs.denied-expression-access': Invalid deniedExpressionAccess entry 'java..lang'"),
        invalid.getMessage());

  }

  @Test
  @DisplayName("A plugin which changes the allow list ends the start")
  public void aPluginMayNotChangeTheKeys() {

    final var configuration = new StandaloneInMemProcessEngineConfiguration();
    configuration.setJdbcUrl("jdbc:h2:mem:hardening-plugin;DB_CLOSE_DELAY=-1");
    configuration.setJobExecutorActivate(false);
    CibSevenExpressionHardening.applyTo("cs", configuration, new CibSevenEngineProperties());
    configuration.getProcessEnginePlugins().add(new AllowListPlugin());
    CibSevenAdapterSettingsGuard.watch("cs", configuration, false, CibSevenExpressionHardening.withWatchedSettings(List
        .of()));

    final var failure = assertThrows(IllegalStateException.class, configuration::buildProcessEngine);
    assertTrue(failure.getMessage().contains("'executionAllowList': the adapter set 'external', and the plugin "
        + AllowListPlugin.class.getName()
        + " changed it to 'external,shell' in preInit"),
        failure.getMessage());

  }

}
