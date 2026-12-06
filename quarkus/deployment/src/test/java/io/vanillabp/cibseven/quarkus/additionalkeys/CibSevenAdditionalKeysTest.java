package io.vanillabp.cibseven.quarkus.additionalkeys;

import org.cibseven.bpm.engine.impl.cfg.ProcessEngineConfigurationImpl;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.test.QuarkusExtensionTest;
import io.vanillabp.cibseven.quarkus.runtime.CibSevenQuarkusEngineRegistry;
import io.vanillabp.integration.test.utils.SuppressOutputExtension;
import jakarta.inject.Inject;

/**
 * The value of a key a fork adds in files of its own reaches the engine on Quarkus, although the
 * mapping of the adapter does not know the key. The fork's class is
 * {@link CibSevenExclusiveAcquisitionKeys}.
 */
@ExtendWith(SuppressOutputExtension.class)
@SuppressOutputExtension.SuppressBackgroundOutput
public class CibSevenAdditionalKeysTest {

  @RegisterExtension
  static final QuarkusExtensionTest extensionTest = new QuarkusExtensionTest()
      .setArchiveProducer(() -> CibSevenAdditionalKeysApplication.archive("application"));

  @Inject
  CibSevenQuarkusEngineRegistry engineRegistry;

  @Test
  public void theValueReachesTheEngine() {

    final var configuration = (ProcessEngineConfigurationImpl) engineRegistry
        .engineFor("c7")
        .getProcessEngine()
        .getProcessEngineConfiguration();
    Assertions.assertTrue(configuration.isJobExecutorAcquireExclusiveOverProcessHierarchies());

  }

}
