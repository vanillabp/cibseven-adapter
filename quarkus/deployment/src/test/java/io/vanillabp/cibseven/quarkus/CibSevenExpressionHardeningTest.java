package io.vanillabp.cibseven.quarkus;

import java.util.Set;

import org.cibseven.bpm.engine.impl.cfg.ProcessEngineConfigurationImpl;
import org.jboss.shrinkwrap.api.ShrinkWrap;
import org.jboss.shrinkwrap.api.spec.JavaArchive;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.test.QuarkusExtensionTest;
import io.vanillabp.cibseven.quarkus.runtime.CibSevenQuarkusEngineRegistry;
import io.vanillabp.cibseven.quarkus.sample.TestAggregate;
import io.vanillabp.cibseven.quarkus.sample.TestAggregatePersistence;
import io.vanillabp.cibseven.quarkus.sample.TestWorkflowService;
import io.vanillabp.integration.test.utils.SuppressOutputExtension;
import jakarta.inject.Inject;

/**
 * The security keys of CIB seven 3.0 on Quarkus, under the adapter's defaults: the engine gets
 * the adapter way, refuses a shell task, and the adapter's own expression manager keeps
 * expressions away from the engine's services. The same with the keys set is
 * {@code CibSevenExpressionHardeningOpenedTest}. What each default does to a bare engine is
 * {@code CibSevenExpressionHardeningTest} in the core.
 */
@ExtendWith(SuppressOutputExtension.class)
@SuppressOutputExtension.SuppressBackgroundOutput
public class CibSevenExpressionHardeningTest {

  @RegisterExtension
  static final QuarkusExtensionTest extensionTest = new QuarkusExtensionTest()
      .setArchiveProducer(() -> ShrinkWrap
          .create(JavaArchive.class)
          .addClass(TestAggregate.class)
          .addClass(TestAggregatePersistence.class)
          .addClass(TestWorkflowService.class)
          .addClass(CibSevenHardeningProbe.class)
          .addAsResource("application.yaml")
          .addAsResource("c7-test/processes/test-process.bpmn", "c7-test/processes/test-process.bpmn")
          .addAsResource("workflow-module-descriptor/workflow-module", "META-INF/workflow-module"))
      .overrideRuntimeConfigKey("quarkus.datasource.jdbc.url", "jdbc:h2:mem:c7-hardening-defaults;DB_CLOSE_DELAY=-1");

  @Inject
  CibSevenQuarkusEngineRegistry engineRegistry;

  @Test
  @DisplayName("Under the defaults the engine refuses a shell task and keeps expressions away from its services")
  public void theDefaultsRefuseWhatVanillaBpDoesNotUse() {

    final var engine = engineRegistry
        .engineFor("c7")
        .getProcessEngine();
    final var configuration = (ProcessEngineConfigurationImpl) engine.getProcessEngineConfiguration();
    Assertions.assertEquals("enforce", configuration.getExpressionHardeningMode());
    Assertions.assertEquals(Set.of("external"), configuration.getExecutionAllowList());
    Assertions.assertEquals(Set.of(), configuration.getAllowedFilterExpressions());

    final var shell = Assertions.assertThrows(RuntimeException.class,
        () -> CibSevenHardeningProbe.deployShellTask(engine));
    final var shellMessage = CibSevenHardeningProbe.messagesOf(shell);
    Assertions
        .assertTrue(
            shellMessage.contains("add its name to 'vanillabp.adapters.c7.execution-allow-list' (now [external])"),
            shellMessage);

    final var denied = Assertions.assertThrows(RuntimeException.class,
        () -> CibSevenHardeningProbe.evaluate(engine, CibSevenHardeningProbe.ENGINE_SERVICES));
    final var deniedMessage = CibSevenHardeningProbe.messagesOf(denied);
    Assertions
        .assertTrue(deniedMessage.contains(
            "denied by deniedExpressionAccess entry 'org.cibseven.bpm.engine.delegate.ProcessEngineServicesAware#getProcessEngineServices'"),
            deniedMessage);

  }

}
