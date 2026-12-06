package io.vanillabp.cibseven.springboot.additionalkeys;

import java.util.List;

import org.cibseven.bpm.engine.impl.cfg.ProcessEngineConfigurationImpl;
import org.cibseven.bpm.engine.impl.jobexecutor.JobExecutor;

import io.vanillabp.cibseven.engine.CibSevenAdditionalKey;
import io.vanillabp.cibseven.engine.CibSevenAdditionalKeys;
import io.vanillabp.cibseven.engine.CibSevenAdditionalSettings;

/**
 * A key the way a fork adds one: a switch of the job executor which the engine has and the adapter
 * does not offer. It has the shape of Operaton's <code>acquire-with-skip-locked</code>, a boolean
 * which defaults to <code>false</code> and is handed to a setter of the engine configuration.
 */
public final class CibSevenExclusiveAcquisitionKeys implements CibSevenAdditionalKeys {

  public static final String ACQUIRE_EXCLUSIVE = "job-executor.acquire-exclusive-over-process-hierarchies";

  /**
   * {@link java.util.ServiceLoader} builds the class through this constructor.
   */
  public CibSevenExclusiveAcquisitionKeys() {

  }

  @Override
  public List<CibSevenAdditionalKey> keys() {

    return List.of(CibSevenAdditionalKey.ofBoolean(ACQUIRE_EXCLUSIVE));

  }

  @Override
  public void applyTo(
      final CibSevenAdditionalSettings settings,
      final ProcessEngineConfigurationImpl configuration,
      final JobExecutor jobExecutor) {

    configuration.setJobExecutorAcquireExclusiveOverProcessHierarchies(settings
        .booleanOf(ACQUIRE_EXCLUSIVE)
        .orElse(false));

  }

}
