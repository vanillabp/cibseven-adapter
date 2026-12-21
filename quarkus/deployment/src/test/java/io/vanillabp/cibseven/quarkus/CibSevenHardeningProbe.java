package io.vanillabp.cibseven.quarkus;

import org.cibseven.bpm.engine.ProcessEngine;
import org.cibseven.bpm.engine.impl.cfg.ProcessEngineConfigurationImpl;
import org.cibseven.bpm.engine.impl.persistence.entity.ExecutionEntity;

/**
 * What the tests of the security keys ask an engine on Quarkus: whether it deploys a shell
 * task, and what the adapter's own expression manager answers.
 */
final class CibSevenHardeningProbe {

  static final String SHELL_MODEL = """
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

  /** An expression which reaches for the engine's services through the execution. */
  static final String ENGINE_SERVICES = "${execution.processEngineServices != null}";

  private CibSevenHardeningProbe() {
  }

  static void deployShellTask(
      final ProcessEngine engine) {

    engine
        .getRepositoryService()
        .createDeployment()
        .addString("hardening-shell.bpmn", SHELL_MODEL)
        .deploy();

  }

  /** Evaluates an expression with the expression manager the adapter gave the engine. */
  static Object evaluate(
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

  static String messagesOf(
      final Throwable failure) {

    final var text = new StringBuilder();
    for (var current = failure; current != null; current = current.getCause() == current
        ? null
        : current.getCause()) {
      text.append(current.getMessage()).append('\n');
    }
    return text.toString();

  }

}
