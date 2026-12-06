package io.vanillabp.cibseven.quarkus.runtime;

import java.lang.reflect.Proxy;
import java.util.OptionalInt;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import io.agroal.api.AgroalDataSource;
import io.vanillabp.integration.test.utils.SuppressOutputExtension;

/**
 * An Agroal datasource which cannot say how big its pool is gives no number, and so no warning
 * about the job executor's threads. A guess would be a wrong warning. The warning itself is
 * {@code CibSevenJobExecutorPoolWarningTest}.
 */
@ExtendWith(SuppressOutputExtension.class)
public class CibSevenQuarkusEngineHolderPoolSizeTest {

  @Test
  public void aPoolWhichCannotDescribeItselfGivesNoNumber() {

    // every method answers null, so the datasource has no configuration to read
    final var withoutConfiguration = (AgroalDataSource) Proxy.newProxyInstance(
        AgroalDataSource.class.getClassLoader(),
        new Class<?>[]{
            AgroalDataSource.class
        },
        (
            proxy,
            method,
            arguments) -> null);

    Assertions.assertEquals(OptionalInt.empty(), CibSevenQuarkusEngineHolder.maxConnectionsOf(withoutConfiguration));

  }

}
