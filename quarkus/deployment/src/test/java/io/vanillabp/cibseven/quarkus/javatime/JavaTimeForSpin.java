package io.vanillabp.cibseven.quarkus.javatime;

import org.cibseven.spin.impl.json.jackson.format.JacksonJsonDataFormat;
import org.cibseven.spin.spi.DataFormatConfigurator;

import tools.jackson.databind.cfg.DateTimeFeature;

/**
 * What <code>UPGRADE.md</code> tells an application to write when its own code stores
 * <code>java.time</code> or <code>Optional</code> objects as SPIN JSON variables. SPIN finds
 * it through <code>META-INF/services</code>. On Quarkus, that needs
 * {@link SpinWithTheApplicationsClassLoader} instead of the plain plugin.
 */
public class JavaTimeForSpin implements DataFormatConfigurator<JacksonJsonDataFormat> {

  @Override
  public Class<JacksonJsonDataFormat> getDataFormatClass() {

    return JacksonJsonDataFormat.class;

  }

  @Override
  public void configure(
      final JacksonJsonDataFormat dataFormat) {

    dataFormat.setObjectMapper(
        dataFormat.getObjectMapper().rebuild().enable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS).build());

  }

}
