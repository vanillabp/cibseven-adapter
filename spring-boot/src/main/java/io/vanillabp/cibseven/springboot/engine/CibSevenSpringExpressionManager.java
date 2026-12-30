package io.vanillabp.cibseven.springboot.engine;

import java.util.Map;

import org.cibseven.bpm.engine.spring.SpringExpressionManager;
import org.springframework.context.ApplicationContext;

import io.vanillabp.cibseven.wiring.CibSevenTaskELResolver;
import io.vanillabp.cibseven.wiring.CibSevenTaskRegistry;
import io.vanillabp.integration.adapter.spi.workflowtask.WorkflowTaskInvoker;
import jakarta.el.CompositeELResolver;
import jakarta.el.ELResolver;

/**
 * Camunda's Spring-bean-aware expression manager extended by VanillaBP's
 * {@link CibSevenTaskELResolver}. The engine asks its process variables first and VanillaBP
 * last. A top-level EL name which nothing before answers reaches a wired
 * <code>&#64;WorkflowTask</code> method.
 * <p>
 * The Spring beans are asked in between, but only where the application consented with
 * <code>vanillabp.adapters.&lt;id&gt;.beans-in-expressions</code>. A model which names a bean
 * runs on this engine only, so nobody gets there without saying so. Version 1 always asked the
 * beans, in the same place.
 */
public class CibSevenSpringExpressionManager extends SpringExpressionManager {

  private final CibSevenTaskRegistry taskRegistry;

  private final WorkflowTaskInvoker workflowTaskInvoker;

  private final boolean beansInExpressions;

  /**
   * Adds this adapter's resolver behind the ones of the engine. With the beans in reach, a bean
   * answers a name before a task does, and the start refuses a task definition which a bean
   * would hide (see decision 46 in the Camunda 7 adapter's {@code DECISIONS.md}). Without them, the
   * name of a bean is refused where nothing else answers it.
   *
   * @param applicationContext The application's context, which holds the beans
   * @param beansInExpressions Whether an expression reaches the beans of the application
   * @param taskRegistry What the resolver built here looks a task up in
   * @param workflowTaskInvoker Where the application's method is called
   */
  public CibSevenSpringExpressionManager(
      final ApplicationContext applicationContext,
      final boolean beansInExpressions,
      final CibSevenTaskRegistry taskRegistry,
      final WorkflowTaskInvoker workflowTaskInvoker) {

    // null means every bean of the context, and a map means the beans in it and no other
    super(applicationContext, beansInExpressions
        ? null
        : Map.of());
    this.beansInExpressions = beansInExpressions;
    this.taskRegistry = taskRegistry;
    this.workflowTaskInvoker = workflowTaskInvoker;

  }

  @Override
  protected ELResolver createElResolver() {

    final var compositeResolver = (CompositeELResolver) super.createElResolver();
    compositeResolver.add(new CibSevenTaskELResolver(
        taskRegistry, workflowTaskInvoker, name -> !beansInExpressions && applicationContext.containsBean(name)));
    return compositeResolver;

  }

}
