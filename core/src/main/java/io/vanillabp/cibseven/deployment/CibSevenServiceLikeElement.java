package io.vanillabp.cibseven.deployment;

import java.util.stream.Stream;

import org.cibseven.bpm.model.bpmn.BpmnModelInstance;
import org.cibseven.bpm.model.bpmn.instance.BaseElement;
import org.cibseven.bpm.model.bpmn.instance.BusinessRuleTask;
import org.cibseven.bpm.model.bpmn.instance.EndEvent;
import org.cibseven.bpm.model.bpmn.instance.FlowElement;
import org.cibseven.bpm.model.bpmn.instance.IntermediateThrowEvent;
import org.cibseven.bpm.model.bpmn.instance.MessageEventDefinition;
import org.cibseven.bpm.model.bpmn.instance.SendTask;
import org.cibseven.bpm.model.bpmn.instance.ServiceTask;
import org.cibseven.bpm.model.bpmn.instance.Task;
import org.cibseven.bpm.model.bpmn.instance.ThrowEvent;

/**
 * An element which CIB seven runs like a service task: a service, send or business rule task,
 * and an event which throws a message. A <code>&#64;WorkflowTask</code> method can serve each of
 * them.
 * <p>
 * A task names its implementation on itself. An event names it on its
 * <code>bpmn:messageEventDefinition</code>. That is the only difference, and this class hides it.
 * Everything else reads {@link #element()} for the id and {@link #implementation()} for the
 * attributes.
 *
 * @param element The task or the event, which is what a workflow stops at
 * @param implementation The element which has the <code>camunda:</code> attributes of the
 *          implementation
 * @param kind What a message calls the element, for example <code>message throw event</code>
 */
record CibSevenServiceLikeElement(
                                  FlowElement element,
                                  BaseElement implementation,
                                  String kind) {

  /**
   * The elements of one process which the engine runs like a service task, the ones inside of
   * subprocesses included.
   *
   * @param model The BPMN model
   * @param bpmnProcessId The process id as the model knows it
   * @return The elements, tasks first
   */
  static Stream<CibSevenServiceLikeElement> of(
      final BpmnModelInstance model,
      final String bpmnProcessId) {

    final var tasks = Stream
        .of(ServiceTask.class, SendTask.class, BusinessRuleTask.class)
        .flatMap(type -> model.getModelElementsByType(type).stream())
        .map(Task.class::cast)
        .map(task -> new CibSevenServiceLikeElement(task, task, "task"));
    return Stream
        .of(
            tasks,
            eventsThrowingAMessage(model, IntermediateThrowEvent.class, "message throw event"),
            eventsThrowingAMessage(model, EndEvent.class, "message end event"))
        .flatMap(elements -> elements)
        .filter(serviceLike -> bpmnProcessId
            .equals(CibSevenDeploymentService.owningProcessId(serviceLike.element())));

  }

  private static <T extends ThrowEvent> Stream<CibSevenServiceLikeElement> eventsThrowingAMessage(
      final BpmnModelInstance model,
      final Class<T> type,
      final String kind) {

    return model
        .getModelElementsByType(type)
        .stream()
        .flatMap(event -> event
            .getEventDefinitions()
            .stream()
            .filter(MessageEventDefinition.class::isInstance)
            .map(definition -> new CibSevenServiceLikeElement(event, definition, kind)));

  }

  /**
   * Whether this is an event. An event may stand in a model without any implementation. Then the
   * workflow passes it and nothing is sent, so no method is missing. A task without an
   * implementation is a mistake.
   *
   * @return Whether the element is an event
   */
  boolean isEvent() {

    return element instanceof ThrowEvent;

  }

  /**
   * The kind as the first word of a sentence.
   *
   * @return The kind with a capital letter
   */
  String kindAtTheBeginning() {

    return Character.toUpperCase(kind.charAt(0)) + kind.substring(1);

  }

}
