package io.vanillabp.cibseven.quarkus;

import org.jboss.shrinkwrap.api.ShrinkWrap;
import org.jboss.shrinkwrap.api.spec.JavaArchive;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.test.QuarkusExtensionTest;
import io.vanillabp.cibseven.quarkus.sample.TestAggregate;
import io.vanillabp.cibseven.quarkus.sample.TestAggregatePersistence;
import io.vanillabp.cibseven.quarkus.sample.TestWorkflowService;
import io.vanillabp.integration.test.utils.SuppressOutputExtension;

/**
 * A security key with a value the engine does not accept ends the start on Quarkus, and the
 * message names the key and what to write.
 */
@ExtendWith(SuppressOutputExtension.class)
@SuppressOutputExtension.SuppressBackgroundOutput
public class CibSevenExpressionHardeningBrokenKeyTest {

  @RegisterExtension
  static final QuarkusExtensionTest extensionTest = new QuarkusExtensionTest()
      .setArchiveProducer(() -> ShrinkWrap
          .create(JavaArchive.class)
          .addClass(TestAggregate.class)
          .addClass(TestAggregatePersistence.class)
          .addClass(TestWorkflowService.class)
          .addAsResource("application.yaml")
          .addAsResource("c7-test/processes/test-process.bpmn", "c7-test/processes/test-process.bpmn")
          .addAsResource("workflow-module-descriptor/workflow-module", "META-INF/workflow-module"))
      .overrideRuntimeConfigKey("quarkus.datasource.jdbc.url", "jdbc:h2:mem:c7-hardening-broken;DB_CLOSE_DELAY=-1")
      .overrideRuntimeConfigKey("vanillabp.adapters.c7.execution-allow-list", "external,-groovy")
      .assertException(throwable -> {
        final var message = CibSevenBootFailure.messagesOf(throwable);
        Assertions
            .assertTrue(message.contains("'vanillabp.adapters.c7.execution-allow-list' has the entry '-groovy'"),
                message);
        Assertions.assertTrue(message.contains("To forbid something, leave it out of the list."), message);
      });

  @Test
  @DisplayName("An entry with a minus in the allow list ends the start")
  public void aBrokenKeyEndsTheStart() {
    // the assertion happens on the startup exception (assertException above)
  }

}
