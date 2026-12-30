package io.vanillabp.cibseven.springboot.metadata;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.BeanUtils;
import org.springframework.boot.context.properties.bind.DataObjectPropertyName;
import org.springframework.core.ResolvableType;

import io.vanillabp.cibseven.CibSevenAdapter;
import io.vanillabp.cibseven.engine.CibSevenConfigurationKeys;
import io.vanillabp.cibseven.springboot.VanillaBpCibSevenProperties;
import io.vanillabp.integration.test.utils.SuppressOutputExtension;

/**
 * The keys which {@link CibSevenConfigurationKeys} names are the keys which
 * {@link VanillaBpCibSevenProperties} binds below an adapter id, at all four levels. A key which is
 * bound and not named can end a start which is right. A key which is named and not bound is one
 * nobody reads.
 */
@ExtendWith(SuppressOutputExtension.class)
public class EveryKeyIsNamedForThePlatformTest {

  /**
   * The keys a type binds, written as the platform wants them named: <code>*</code> for the key of a
   * map, and <code>**</code> for a map of plain texts.
   */
  private static void addKeysOf(
      final String position,
      final ResolvableType type,
      final Set<String> keys) {

    final var raw = type.resolve(Object.class);
    if (Map.class.isAssignableFrom(raw)) {
      final var value = type
          .asMap()
          .getGeneric(1);
      if (BeanUtils.isSimpleValueType(value.resolve(Object.class))) {
        keys.add(position
            + ".**");
      } else {
        addKeysOf(position
            + ".*", value, keys);
      }
      return;
    }
    if (raw.isEnum() || BeanUtils.isSimpleValueType(raw) || Collection.class.isAssignableFrom(raw)) {
      keys.add(position);
      return;
    }
    for (final var property : BeanUtils.getPropertyDescriptors(raw)) {
      if ((property.getReadMethod() == null) || (property.getWriteMethod() == null)) {
        continue;
      }
      addKeysOf(
          "%s.%s".formatted(position, DataObjectPropertyName.toDashedForm(property.getName())),
          ResolvableType.forMethodReturnType(property.getReadMethod(), raw),
          keys);
    }

  }

  @Test
  @DisplayName("Every key bound below an adapter id is named for the platform, and no other one")
  public void everyBoundKeyIsNamed() {

    final var bound = new TreeSet<String>();
    addKeysOf("vanillabp", ResolvableType.forClass(VanillaBpCibSevenProperties.class), bound);
    bound.removeIf(key -> !key.contains(".adapters.*."));
    // one of each level, so a walk which stops too early cannot pass
    Assertions.assertTrue(bound.contains("vanillabp.adapters.*.engine-plugins.*.properties.**"), bound::toString);
    Assertions.assertTrue(
        bound.contains("vanillabp.workflow-modules.*.workflows.*.tasks.*.adapters.*.allow-listeners"),
        bound::toString);

    final var named = CibSevenConfigurationKeys.with(Set.of());

    Assertions.assertEquals(CibSevenAdapter.ADAPTER_TYPE, named.getAdapterType());
    Assertions.assertEquals(bound, new TreeSet<>(named.getKeyPatterns()));

  }

  @Test
  @DisplayName("The keys a fork declares are named at the adapter")
  public void theKeysOfAForkAreNamed() {

    Assertions.assertTrue(CibSevenConfigurationKeys
        .with(Set.of("job-executor.of-a-fork"))
        .getKeyPatterns()
        .contains("vanillabp.adapters.*.job-executor.of-a-fork"));

  }

}
