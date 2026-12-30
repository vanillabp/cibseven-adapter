### `beans-in-expressions` and the keys of the expression hardening do not depend on each other

An addendum to decision 13.

**What.** Decision 13 closes what CIB seven 3.0 can close: the engine's services, reflection, scripts,
shell and mail tasks, and expressions in queries. The Camunda 7 adapter closes one more way since 2.1:
an expression reaches no Spring bean, unless `beans-in-expressions` is `true`. Its decision holds here
(decision 1). Each key opens its own door and no other one:

- **`beans-in-expressions: true` with the hardening on.** Every bean is reachable. The deny list still
  looks at each object an expression meets, whatever name led to it. So the bean with the engine itself
  is refused. The beans with a single service of the engine, such as `RuntimeService`, are not. No
  entry of the deny list names their types, and through them an expression can start or delete a
  workflow. An application which wants beans, but not these, adds the types to
  `denied-expression-access`.
- **`expression-hardening-mode: off` without the other key.** The beans stay closed. The check belongs
  to the adapter and not to the engine.
- **Scripts.** The engine hands the beans to its script engine as well. In the Camunda 7 adapter a
  script therefore reaches them under every setting. Here a script runs only where
  `execution-allow-list` names its language, so this way is closed by default.

**Why the deny list gets no entries for the services.** Under the defaults no expression reaches them.
Whoever sets the key asks for every bean, and that is what the key says.

Where this is referred to: `README.md`, section "Configuration". Test: `CibSevenExpressionHardeningIT`.
