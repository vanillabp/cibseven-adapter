package io.vanillabp.cibseven.engine;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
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
 * Tells the developer about a model which uses what the key <code>execution-allow-list</code>
 * does not allow, and names the key.
 * <p>
 * The engine checks the allow list in two places. A task type (<code>camunda:type</code>
 * <code>shell</code>, <code>mail</code> or <code>external</code>) is checked when a model is
 * deployed. A script language is checked only when a workflow reaches the script. The
 * engine's message then says that "an administrator can add it to the list". A developer
 * using VanillaBP does not know which list that is.
 * <ul>
 *   <li>A task type the list does not allow ends the deployment, as the engine would end it.
 *       This message names the element and the key.</li>
 *   <li>A script language the list does not allow gets a WARN when the model is parsed. The
 *       model still deploys, because the engine would deploy it too, and a model may hold a
 *       script which no workflow ever reaches. A workflow which reaches it fails there.</li>
 * </ul>
 * In the mode <code>report</code> or <code>off</code> nothing is blocked, so this listener says
 * nothing. A model parsed again later, for example after the engine's cache dropped it, is
 * never refused: the engine keeps such a model readable as well.
 */
public final class CibSevenExecutionAllowListGuide extends AbstractBpmnParseListener {

  private static final Logger log = LoggerFactory.getLogger(CibSevenExecutionAllowListGuide.class);

  /** The task types whose use the engine checks against the allow list. */
  private static final Set<String> CHECKED_TASK_TYPES = Set.of("shell", "mail", "external");

  /** The elements whose attribute <code>language</code> makes a condition a script. */
  private static final Set<String> CONDITION_ELEMENTS = Set.of("conditionExpression", "condition");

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
    if ((configuration == null) || !ProcessEngineConfigurationImpl.EXPRESSION_HARDENING_MODE_ENFORCE
        .equals(configuration.getExpressionHardeningMode())) {
      return;
    }
    final var allowed = configuration.getExecutionAllowList();
    final var taskTypes = new LinkedHashMap<String, String>();
    final var scriptLanguages = new LinkedHashMap<String, String>();
    collect(processElement, taskTypes, scriptLanguages);
    taskTypes.values().removeIf(type -> allowed.contains(type));
    scriptLanguages.values().removeIf(language -> allowed.contains(language));

    final var processId = processElement.attribute("id");
    final var key = CibSevenExpressionHardening
        .propertyKeyOf(adapterId, CibSevenExpressionHardening.EXECUTION_ALLOW_LIST_KEY);
    if (!taskTypes.isEmpty() && isANewDeployment()) {
      // the engine collects the errors of a parse and throws them together at the end. An
      // exception of another type would be replaced by that one, so this message would be lost
      throw new BpmnParseException(
          """
              The BPMN process '%s' uses task types which the engine of CIB seven adapter '%s' does \
              not allow: %s. VanillaBP binds a task to a Java method and needs none of them, except \
              'external' for a task the application marks as implemented externally. If the model \
              really needs one, add its name to '%s' (now %s)."""
              .formatted(processId, adapterId, describe(taskTypes), key, allowed), processElement);
    }
    if (!scriptLanguages.isEmpty()) {
      log
          .warn(
              """
                  CibSeven[{}]: the BPMN process '{}' has scripts in languages which the engine does \
                  not allow: {}. A workflow which reaches one of them fails there. VanillaBP binds a \
                  task to a Java method and needs no script. If the model really needs one, add the \
                  language to '{}' (now {}).""",
              adapterId,
              processId,
              describe(scriptLanguages),
              key,
              allowed);
    }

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
   * Walks the model and notes each task type and each script language, keyed by the id of the
   * element which uses it.
   */
  private static void collect(
      final Element element,
      final Map<String, String> taskTypes,
      final Map<String, String> scriptLanguages) {

    final var type = element.attributeNS(BpmnParse.CAMUNDA_BPMN_EXTENSIONS_NS, "type");
    if ((type != null) && CHECKED_TASK_TYPES.contains(type.trim().toLowerCase(Locale.ROOT))) {
      taskTypes.put(idOf(element), type.trim().toLowerCase(Locale.ROOT));
    }
    final var scriptFormat = element.attribute("scriptFormat");
    if ((scriptFormat != null) && !scriptFormat.isBlank()) {
      scriptLanguages.put(idOf(element), scriptFormat.trim().toLowerCase(Locale.ROOT));
    }
    final var language = element.attribute("language");
    if ((language != null) && !language.isBlank() && CONDITION_ELEMENTS.contains(element.getTagName())) {
      scriptLanguages.put(idOf(element), language.trim().toLowerCase(Locale.ROOT));
    }
    for (final var child : element.elements()) {
      collect(child, taskTypes, scriptLanguages);
    }

  }

  private static String idOf(
      final Element element) {

    final var id = element.attribute("id");
    return id != null
        ? id
        : "%s in line %d".formatted(element.getTagName(), element.getLine());

  }

  private static String describe(
      final Map<String, String> uses) {

    final var text = new StringBuilder();
    uses
        .forEach((
            element,
            name) -> text
                .append(text.isEmpty()
                    ? ""
                    : ", ")
                .append("'%s' at '%s'".formatted(name, element)));
    return text.toString();

  }

}
