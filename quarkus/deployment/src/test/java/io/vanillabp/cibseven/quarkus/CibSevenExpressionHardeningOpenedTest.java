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
 * The security keys of CIB seven 3.0 on Quarkus, set to open what the defaults refuse: a shell
 * task deploys, the engine's services are reachable once the adapter's deny entries are
 * removed, and a query may use the listed expression. The defaults are
 * {@code CibSevenExpressionHardeningTest}.
 */
@ExtendWith(SuppressOutputExtension.class)
@SuppressOutputExtension.SuppressBackgroundOutput
public class CibSevenExpressionHardeningOpenedTest {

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
      .overrideRuntimeConfigKey("quarkus.datasource.jdbc.url", "jdbc:h2:mem:c7-hardening-opened;DB_CLOSE_DELAY=-1")
      .overrideRuntimeConfigKey("vanillabp.adapters.c7.execution-allow-list", "external,shell")
      .overrideRuntimeConfigKey("vanillabp.adapters.c7.denied-expression-access",
          "-org.cibseven.bpm.engine.ProcessEngineServices,"
              + "-org.cibseven.bpm.engine.delegate.ProcessEngineServicesAware#getProcessEngineServices,"
              + "-org.cibseven.bpm.engine.delegate.ProcessEngineServicesAware#getProcessEngine")
      // a dollar which the configuration must not expand is escaped
      .overrideRuntimeConfigKey("vanillabp.adapters.c7.allowed-filter-expressions", "\\${currentUser()}");

  @Inject
  CibSevenQuarkusEngineRegistry engineRegistry;

  @Test
  @DisplayName("The keys open the shell task, the engine's services and the listed query expression")
  public void theKeysOpenWhatTheyName() {

    final var engine = engineRegistry
        .engineFor("c7")
        .getProcessEngine();
    final var configuration = (ProcessEngineConfigurationImpl) engine.getProcessEngineConfiguration();
    Assertions.assertEquals(Set.of("external", "shell"), configuration.getExecutionAllowList());
    Assertions.assertEquals(Set.of("${currentUser()}"), configuration.getAllowedFilterExpressions());
    Assertions.assertDoesNotThrow(() -> CibSevenHardeningProbe.deployShellTask(engine));
    Assertions.assertEquals(Boolean.TRUE,
        CibSevenHardeningProbe.evaluate(engine, CibSevenHardeningProbe.ENGINE_SERVICES));

  }

}
