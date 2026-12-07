package io.vanillabp.cibseven.springboot.additionalkeys;

import java.util.List;

import org.cibseven.bpm.engine.impl.cfg.ProcessEngineConfigurationImpl;
import org.cibseven.bpm.engine.impl.jobexecutor.JobExecutor;

import io.vanillabp.cibseven.engine.CibSevenAdditionalKey;
import io.vanillabp.cibseven.engine.CibSevenAdditionalKeys;
import io.vanillabp.cibseven.engine.CibSevenAdditionalSettings;

/**
 * A second fork's key which replaces the same old keys as {@link CibSevenExclusiveAcquisitionKeys}.
 * Its own name is different, so only the replaced keys collide. Next to that class it ends the
 * start.
 */
public final class CibSevenCompetingAcquisitionKeys implements CibSevenAdditionalKeys {

  /** The name of the key below <code>vanillabp.adapters.&lt;id&gt;.</code>. */
  public static final String COMPETING = "job-executor.competing-acquisition";

  /**
   * {@link java.util.ServiceLoader} builds the class through this constructor.
   */
  public CibSevenCompetingAcquisitionKeys() {

  }

  @Override
  public List<CibSevenAdditionalKey> keys() {

    return List
        .of(CibSevenAdditionalKey
            .ofBoolean(COMPETING)
            .replacesStarterKey(CibSevenExclusiveAcquisitionKeys.REPLACED_STARTER_KEY)
            .replacesExtensionKey(CibSevenExclusiveAcquisitionKeys.REPLACED_EXTENSION_KEY));

  }

  @Override
  public void applyTo(
      final CibSevenAdditionalSettings settings,
      final ProcessEngineConfigurationImpl configuration,
      final JobExecutor jobExecutor) {

  }

}
