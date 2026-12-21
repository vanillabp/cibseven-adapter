package io.vanillabp.cibseven.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.cibseven.bpm.engine.BpmnParseException;
import org.cibseven.bpm.engine.impl.bpmn.parser.AbstractBpmnParseListener;
import org.cibseven.bpm.engine.impl.bpmn.parser.BpmnParse;
import org.cibseven.bpm.engine.impl.cfg.ProcessEngineConfigurationImpl;
import org.cibseven.bpm.engine.impl.cmd.DeployCmd;
import org.cibseven.bpm.engine.impl.context.Context;
import org.cibseven.bpm.engine.impl.persistence.entity.ProcessDefinitionEntity;
import org.cibseven.bpm.engine.impl.util.xml.Element;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Refuses a new model which uses what the key <code>execution-allow-list</code> does not allow,
 * and names the element and the key.
 * <p>
 * The engine checks the allow list in two places. A task type (<code>camunda:type</code>
 * <code>shell</code>, <code>mail</code> or <code>external</code>) is checked when a model is
 * deployed. A script language is checked only when a workflow reaches the script, so a model
 * with a blocked script would deploy and fail later. The engine's message then says that "an
 * administrator can add it to the list". A developer using VanillaBP does not know which list
 * that is. So this listener checks both when the model is parsed:
 * <ul>
 *   <li>In the mode <code>enforce</code> a new deployment which uses a blocked task type or
 *       script language ends with a message which names each element, the name and the key.
 *       A model which is already in the engine and parsed again, for example after the
 *       engine's cache dropped it, cannot be changed any more. It gets a WARN and stays
 *       readable.</li>
 *   <li>In the mode <code>report</code> nothing is blocked. The same uses get a WARN.</li>
 *   <li>In the mode <code>off</code> this listener says nothing.</li>
 * </ul>
 * A model carries a script in these places, which are the places where the engine reads one:
 * a script task (with the script inline or in <code>camunda:resource</code>), a
 * <code>camunda:script</code> in an execution listener, a task listener or an input or output
 * parameter, and a condition with the attribute <code>language</code>: on a sequence flow, on
 * a conditional event, and the completion condition of a multi-instance activity.
 */
public final class CibSevenExecutionAllowListGuide extends AbstractBpmnParseListener {

  private static final Logger log = LoggerFactory.getLogger(CibSevenExecutionAllowListGuide.class);

  /** The task types whose use the engine checks against the allow list. */
  private static final Set<String> CHECKED_TASK_TYPES = Set.of("shell", "mail", "external");

  /** The elements whose attribute <code>language</code> makes a condition a script. */
  private static final Set<String> CONDITION_ELEMENTS = Set.of("conditionExpression", "condition",
      "completionCondition");

  private final String adapterId;

  /**
   * One per engine.
   *
   * @param adapterId The adapter id whose engine parses the models
   */
  public CibSevenExecutionAllowListGuide(
      final String adapterId) {

    this.adapterId = adapterId;

  }

  @Override
  public void parseProcess(
      final Element processElement,
      final ProcessDefinitionEntity processDefinition) {

    final var configuration = Context.getProcessEngineConfiguration();
    if (configuration == null) {
      return;
    }
    final var mode = configuration.getExpressionHardeningMode();
    final var allowed = configuration.getExecutionAllowList();
    // the engine reads an empty list as "no check"
    if (ProcessEngineConfigurationImpl.EXPRESSION_HARDENING_MODE_OFF.equals(mode) || (allowed == null) || allowed
        .isEmpty()) {
      return;
    }
    final var processId = processElement.attribute("id");
    final var blocked = new ArrayList<String>();
    collect(processElement, null, processId, allowed, blocked);
    if (blocked.isEmpty()) {
      return;
    }

    final var key = CibSevenExpressionHardening
        .propertyKeyOf(adapterId, CibSevenExpressionHardening.EXECUTION_ALLOW_LIST_KEY);
    final var uses = String.join(", ", blocked);
    if (ProcessEngineConfigurationImpl.EXPRESSION_HARDENING_MODE_REPORT.equals(mode)) {
      log
          .warn(
              """
                  CibSeven[{}]: the BPMN process '{}' uses what the engine does not allow: {}. The \
                  mode 'report' of '{}' lets it deploy and run. In the mode 'enforce' its deployment \
                  is refused. VanillaBP binds a task to a Java method and needs no script. If the \
                  model really needs one of them, add its name to '{}' (now {}).""",
              adapterId,
              processId,
              uses,
              CibSevenExpressionHardening.propertyKeyOf(adapterId, CibSevenExpressionHardening.MODE_KEY),
              key,
              allowed);
      return;
    }
    if (isANewDeployment()) {
      // the engine collects the errors of a parse and throws them together at the end. An
      // exception of another type would be replaced by that one, so this message would be lost
      throw new BpmnParseException(
          """
              The BPMN process '%s' uses what the engine of CIB seven adapter '%s' does not allow: \
              %s. VanillaBP binds a task to a Java method and needs no script and none of these \
              task types, except 'external' for a task the application marks as implemented \
              externally. If the model really needs one of them, add its name to '%s' (now %s)."""
              .formatted(processId, adapterId, uses, key, allowed), processElement);
    }
    log
        .warn(
            """
                CibSeven[{}]: the BPMN process '{}' is already deployed and uses what the engine does \
                not allow: {}. A new deployment of it would be refused, and a workflow which reaches \
                one of these elements fails there. If the model really needs one of them, add its \
                name to '{}' (now {}).""",
            adapterId,
            processId,
            uses,
            key,
            allowed);

  }

  /**
   * Whether the model is parsed because it is being deployed. The engine parses a model again
   * when its cache dropped it, and such a model must stay readable.
   */
  private static boolean isANewDeployment() {

    final var invocation = Context.getCommandInvocationContext();
    return (invocation != null) && (invocation.getCommand() instanceof DeployCmd);

  }

  /**
   * Walks the model and notes each task type and each script language which the list does not
   * allow, together with the element which uses it.
   *
   * @param element The element to look at, and below it
   * @param parent The element around it, or null for the process
   * @param owner The id of the nearest element around it which has an id
   * @param allowed The names the allow list allows
   * @param blocked Where each blocked use is noted
   */
  private static void collect(
      final Element element,
      final Element parent,
      final String owner,
      final Set<String> allowed,
      final List<String> blocked) {

    final var type = nameOf(element.attributeNS(BpmnParse.CAMUNDA_BPMN_EXTENSIONS_NS, "type"));
    if ((type != null) && CHECKED_TASK_TYPES.contains(type) && !allowed.contains(type)) {
      blocked.add("task type '%s' at %s".formatted(type, placeOf(element, parent, owner)));
    }
    var language = nameOf(element.attribute("scriptFormat"));
    if ((language == null) && CONDITION_ELEMENTS.contains(element.getTagName())) {
      language = nameOf(element.attribute("language"));
    }
    if ((language != null) && !allowed.contains(language)) {
      blocked.add("script language '%s' at %s".formatted(language, placeOf(element, parent, owner)));
    }
    final var id = element.attribute("id");
    for (final var child : element.elements()) {
      collect(child, element, id != null
          ? id
          : owner, allowed, blocked);
    }

  }

  /** The name as the engine compares it with the allow list, or null if there is none. */
  private static String nameOf(
      final String attribute) {

    return (attribute == null) || attribute.isBlank()
        ? null
        : attribute.trim().toLowerCase(Locale.ROOT);

  }

  /**
   * Where a use is, in words a developer finds in the model: the element's id, or for an
   * element without one (a listener's script, a condition) its kind, the id of the element it
   * belongs to and its line.
   */
  private static String placeOf(
      final Element element,
      final Element parent,
      final String owner) {

    final var id = element.attribute("id");
    if (id != null) {
      return "'%s'".formatted(id);
    }
    // a 'camunda:script' says less than the listener or parameter which holds it
    final var kind = "script".equals(element.getTagName()) && (parent != null)
        ? parent.getTagName()
        : element.getTagName();
    return "the %s of '%s' in line %d".formatted(kind, owner, element.getLine());

  }

}
