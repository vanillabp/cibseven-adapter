package io.vanillabp.cibseven.it;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import org.cibseven.bpm.engine.ProcessEngine;
import org.cibseven.bpm.engine.impl.cfg.ProcessEngineConfigurationImpl;
import org.cibseven.bpm.engine.impl.persistence.entity.ExecutionEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;

import io.vanillabp.cibseven.engine.CibSevenExpressionHardening;
import io.vanillabp.cibseven.engine.CibSevenStartupExplanation;
import io.vanillabp.integration.test.utils.SuppressOutputExtension;

/**
 * The security keys of CIB seven 3.0 on a booted Spring Boot application, which deploys the
 * whole test module under the adapter's defaults. That the module's own models work under the
 * defaults is what every other IT of this module shows. This one shows what the defaults
 * refuse, that a key opens it, and that the adapter's own expression manager applies the deny
 * list. What each default does to a bare engine is {@code CibSevenExpressionHardeningTest}
 * (core).
 */
@ExtendWith(SuppressOutputExtension.class)
@SuppressOutputExtension.SuppressBackgroundOutput
public class CibSevenExpressionHardeningIT {

  private static final String SHELL_MODEL = """
      <?xml version="1.0" encoding="UTF-8"?>
      <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
          xmlns:camunda="http://camunda.org/schema/1.0/bpmn" id="d" targetNamespace="t">
        <bpmn:process id="HardeningShellProcess" isExecutable="true">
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

  private static void withApplication(
      final String database,
      final Consumer<ProcessEngine> test,
      final String... more) {

    final var arguments = new ArrayList<>(List
        .of("--spring.datasource.url=jdbc:h2:mem:%s;DB_CLOSE_DELAY=-1".formatted(database)));
    arguments.addAll(List.of(more));
    try (var application = new SpringApplicationBuilder(TestApplication.class)
        .web(WebApplicationType.NONE)
        .run(arguments.toArray(String[]::new))) {
      test.accept(application.getBean(ProcessEngine.class));
    }

  }

  private static void deployShellTask(
      final ProcessEngine engine) {

    engine
        .getRepositoryService()
        .createDeployment()
        .addString("hardening-shell.bpmn", SHELL_MODEL)
        .deploy();

  }

  /**
   * Evaluates an expression with the expression manager the adapter gave the engine, the one
   * which also resolves task definitions, and Spring beans where a key allows it.
   */
  private static Object evaluate(
      final ProcessEngine engine,
      final String text) {

    final var configuration = (ProcessEngineConfigurationImpl) engine.getProcessEngineConfiguration();
    final var expression = configuration
        .getExpressionManager()
        .createExpression(text);
    return configuration
        .getCommandExecutorTxRequired()
        .execute(commandContext -> expression.getValue(new ExecutionEntity()));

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
  @DisplayName("Under the defaults the engine gets the adapter way, refuses a shell task and keeps expressions away from its services")
  public void theDefaultsRefuseWhatVanillaBpDoesNotUse() {

    withApplication("c7-hardening-defaults", engine -> {
      final var configuration = (ProcessEngineConfigurationImpl) engine.getProcessEngineConfiguration();
      assertEquals("enforce", configuration.getExpressionHardeningMode());
      // the test configuration opens 'javascript' for the script task of task-matrix.bpmn,
      // which every start of this application deploys
      assertEquals(Set.of("external", "javascript"), configuration.getExecutionAllowList());
      assertEquals(Set.of(), configuration.getAllowedFilterExpressions());

      final var shell = assertThrows(RuntimeException.class, () -> deployShellTask(engine));
      assertTrue(
          messagesOf(shell).contains("task type 'shell' at 'Shell'. VanillaBP binds a task to a Java method"),
          () -> messagesOf(shell));
      assertTrue(messagesOf(shell).contains("add its name to 'vanillabp.adapters.c7.execution-allow-list'"),
          () -> messagesOf(shell));

      final var denied = assertThrows(RuntimeException.class,
          () -> evaluate(engine, "${execution.processEngineServices != null}"));
      assertTrue(messagesOf(denied).contains(
          "denied by deniedExpressionAccess entry 'org.cibseven.bpm.engine.delegate.ProcessEngineServicesAware#getProcessEngineServices'"),
          () -> messagesOf(denied));
    });

  }

  @Test
  @DisplayName("The keys open the shell task and the engine's services")
  public void theKeysOpenWhatTheyName() {

    withApplication("c7-hardening-opened", engine -> {
      assertDoesNotThrow(() -> deployShellTask(engine));
      assertEquals(Boolean.TRUE, evaluate(engine, "${execution.processEngineServices != null}"));
    },
        "--vanillabp.adapters.c7.execution-allow-list=external,javascript,shell",
        "--vanillabp.adapters.c7.denied-expression-access=%s"
            .formatted(String
                .join(",", CibSevenExpressionHardening.ADAPTER_DENIED_EXPRESSION_ACCESS
                    .stream()
                    .map(entry -> "-"
                        + entry)
                    .toList())));

  }

  @Test
  @DisplayName("The key for Spring beans opens the beans, and the deny list still holds for what they are")
  public void theDenyListHoldsForBeansAsWell() {

    withApplication("c7-hardening-beans", engine -> {
      assertEquals(Boolean.TRUE, evaluate(engine, "${repeatedDeliveryProbe.handlerInvocations() == 0}"),
          "a bean of the application is reached");

      // the deny list looks at the object an expression meets, whatever name led there
      final var denied = assertThrows(RuntimeException.class,
          () -> evaluate(engine, "${CibSeven_ProcessEngine_c7.runtimeService != null}"));
      assertTrue(messagesOf(denied).contains("denied by deniedExpressionAccess entry"), () -> messagesOf(denied));

      // but a single service of the engine is a bean like any other, and no entry names its type
      assertEquals(Boolean.TRUE, evaluate(engine, "${CibSeven_RuntimeService_c7 != null}"));
    }, "--vanillabp.adapters.c7.beans-in-expressions=true");

  }

  @Test
  @DisplayName("Switching the hardening off does not open the beans")
  public void withoutTheHardeningTheBeansStayClosed() {

    final var failure = assertThrows(RuntimeException.class,
        () -> withApplication("c7-hardening-off", engine -> {
        },
            "--vanillabp.adapters.c7.expression-hardening-mode=off",
            "--spring.profiles.active=bean-expression",
            "--vanillabp.workflow-modules.c7-it.adapters.c7.resources-location=classpath*:c7-it/bean-expression/v1"));

    assertTrue(messagesOf(failure).contains("names the bean 'visitorsBook'"), () -> messagesOf(failure));
    assertTrue(messagesOf(failure).contains("'vanillabp.adapters.c7.beans-in-expressions: true'"),
        () -> messagesOf(failure));

  }

  @Test
  @DisplayName("A broken key ends the start with the adapter's explanation, which names the key")
  public void aBrokenKeyEndsTheStart() {

    final var failure = assertThrows(RuntimeException.class,
        () -> withApplication("c7-hardening-broken", engine -> {
        }, "--vanillabp.adapters.c7.expression-hardening-mode=strict"));

    // the failure analyzer shows the message first only if it is the adapter's explanation
    assertNotNull(CibSevenStartupExplanation.in(failure), () -> messagesOf(failure));
    assertTrue(messagesOf(failure).contains("'vanillabp.adapters.c7.expression-hardening-mode' is 'strict'"),
        () -> messagesOf(failure));

  }

}
