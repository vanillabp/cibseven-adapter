![Header](./readme/vanillabp-headline.png)

# VanillaBP adapter for CIB seven

![Compatible with: CIB seven](https://img.shields.io/badge/Compatible%20with-CIB%20seven-26d07c)
[![Apache License V.2](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](./LICENSE)

This is the [VanillaBP](https://www.vanillabp.io) Version 2 adapter for
[CIB seven](https://cibseven.org). CIB seven is a fork of Camunda 7, made by CIB software GmbH and
published under the Apache License 2.0. It kept the database schema and the API of Camunda 7. The
packages moved from `org.camunda.bpm` to `org.cibseven.bpm`, and the jars are called `cibseven-*`.
The engine runs embedded in the application, like Camunda 7. Camunda 7 Community Edition ended with
7.24, so an application which wants to stay on an embedded engine of this kind moves to CIB seven
or to Operaton.

If you want to **use** this adapter, read the [Wiki](https://github.com/vanillabp/cibseven-adapter/wiki).
The VanillaBP concepts it builds on are explained in the
[VanillaBP Wiki](https://github.com/vanillabp/adapter-platform-integration/wiki). This `README.md` is
for contributors.

1. [How this adapter relates to the Camunda 7 adapter](#how-this-adapter-relates-to-the-camunda-7-adapter)
2. [Documentation and supported platforms](#documentation-and-supported-platforms)
3. [Coordinates](#coordinates)
4. [Configuration](#configuration)
5. [CIB seven's web applications](#cib-sevens-web-applications)
6. [Supported CIB seven version](#supported-cib-seven-version)
7. [Migrating from Camunda 7](#migrating-from-camunda-7)
8. [Known issues](#known-issues)
9. [Building](#building)
10. [Making the code again from Camunda 7](#making-the-code-again-from-camunda-7)
11. [Test coverage](#test-coverage)

## How this adapter relates to the Camunda 7 adapter

The code of this adapter is made from the
[Camunda 7 adapter](https://github.com/vanillabp/camunda7-adapter) with an
OpenRewrite recipe, `rewrite/vanillabp-cibseven.yml`. The recipe renames what belongs to the engine
and gives the adapter its own names (decision 4 in the repository's DECISIONS.md). A few commits on
top handle what CIB seven does differently. The branch `generated` holds what the recipe made, and
`main` merges it (decision 2 in the repository's DECISIONS.md). The last commit of `generated` says
which commit of the Camunda 7 adapter the code is made from: `generated from C7 <sha>`.

So this adapter behaves like the Camunda 7 adapter, with CIB seven as the engine. The
[README of the Camunda 7 adapter](https://github.com/vanillabp/camunda7-adapter#readme)
describes that behaviour section by section, and every section of it holds here: the task processing,
the outbound operations, the sharing of the workflow aggregate, the versions of a process, Quarkus in
JVM mode only, and the rest. Read "Camunda 7" there as "CIB seven", `camunda7` as `cibseven` and
`Camunda7...` as `CibSeven...`. This README describes only what differs.

The decisions the generated code cites are those of the Camunda 7 adapter. The code says so:
`see decision 32 in the Camunda 7 adapter's DECISIONS.md`. This repository's own decisions are in
[`DECISIONS.md`](./DECISIONS.md), and its first entry says that the others hold here, too.

What differs from the Camunda 7 adapter:

|       Where       |         Camunda 7 adapter          |                           This adapter                            |
|-------------------|------------------------------------|-------------------------------------------------------------------|
| engine            | Camunda 7.24, `org.camunda.bpm`    | CIB seven 3.0, `org.cibseven.bpm`                                 |
| adapter type      | `camunda7`                         | `cibseven`                                                        |
| artifacts         | `io.vanillabp:camunda7-adapter...` | `io.vanillabp:cibseven-adapter...`                                |
| version           | `2.0.0`                            | `2.0.0-3.0`, with the CIB seven minor                             |
| modeler tables    | none                               | off by default, key `modeler-enabled`                             |
| web applications  | `/camunda`                         | webclient at `/webapp`, `/camunda` only with a module of its own  |
| deployment source | `camunda7:<id>`                    | `cibseven:<id>`, and `camunda7:` and `operaton:` count as its own |

The BPMN namespace does not change. CIB seven reads only `http://camunda.org/schema/1.0/bpmn`, the
`camunda:` attributes of a model written for Camunda 7, and has no namespace of its own.

## Documentation and supported platforms

This adapter runs on both platforms VanillaBP supports:

1. **Spring Boot**<br>[![Coverage](https://img.shields.io/badge/dynamic/regex?url=https%3A%2F%2Fvanillabp.github.io%2Fcibseven-adapter%2Fspring-boot-report%2Findex.html&search=Total.*%3F.([0-9]%2B)[^0-9]*%3F%25&replace=%241%25&flags=m&label=Coverage&color=green&cacheSeconds=60)](https://vanillabp.github.io/cibseven-adapter/spring-boot-report)
2. **Quarkus**, in JVM mode only<br>[![Coverage](https://img.shields.io/badge/dynamic/regex?url=https%3A%2F%2Fvanillabp.github.io%2Fcibseven-adapter%2Fquarkus-report%2Findex.html&search=Total.*%3F.([0-9]%2B)[^0-9]*%3F%25&replace=%241%25&flags=m&label=Coverage&color=green&cacheSeconds=60)](https://vanillabp.github.io/cibseven-adapter/quarkus-report)

Coverage is measured separately per platform. The tests of one platform never cover the code of the
other. Click a badge to open its report.

The adapter builds the plain engine itself, on both platforms. It uses neither CIB seven's Spring
Boot starter nor CIB seven's Quarkus extension, so their versions of Spring Boot and Quarkus do not
bind the application. On Spring Boot it uses `cibseven-engine-spring`, which is built for Spring
7 and so for Spring Boot 4. On Quarkus it builds the engine like the Camunda 7 adapter does, on
Agroal and Narayana. Only JVM mode works, as with Camunda 7.

## Coordinates

Spring Boot:

```xml
<dependency>
  <groupId>io.vanillabp</groupId>
  <artifactId>cibseven-adapter-spring-boot</artifactId>
  <version>2.0.0-3.0-SNAPSHOT</version>
</dependency>
```

Quarkus, where VanillaBP and the adapter are both extensions:

```xml
<dependency>
  <groupId>io.vanillabp</groupId>
  <artifactId>vanillabp-quarkus-integration</artifactId>
  <version>2.0.0-SNAPSHOT</version>
</dependency>
<dependency>
  <groupId>io.vanillabp</groupId>
  <artifactId>cibseven-adapter-quarkus</artifactId>
  <version>2.0.0-3.0-SNAPSHOT</version>
</dependency>
```

|            Module            |                   Artifact                    |                        Contents                         |
|------------------------------|-----------------------------------------------|---------------------------------------------------------|
| `core`                       | `cibseven-adapter`                            | Platform-neutral SPI implementations and engine wiring. |
| `spring-boot`                | `cibseven-adapter-spring-boot`                | Spring Boot auto-configuration registering the adapter. |
| `spring-boot-webapps`        | `cibseven-adapter-spring-boot-webapps`        | Optional: CIB seven's webclient.                        |
| `spring-boot-webapps-legacy` | `cibseven-adapter-spring-boot-webapps-legacy` | Optional: the classic Cockpit, Tasklist and Admin.      |
| `quarkus/runtime`            | `cibseven-adapter-quarkus`                    | The Quarkus extension.                                  |
| `quarkus/deployment`         | `cibseven-adapter-quarkus-deployment`         | The build steps of the Quarkus extension.               |
| `integration-tests`          | (not published)                               | Spring Boot tests against the real engine.              |
| `quarkus/integration-tests`  | (not published)                               | Quarkus tests against the real engine.                  |
| `migration-tests`            | (not published)                               | This adapter next to the Camunda 7 adapter, decision 8. |
| `quarkus/migration-tests`    | (not published)                               | The same on Quarkus.                                    |

The class names follow the Camunda 7 adapter with `CibSeven` in place of `Camunda7`. An extension
which works with this adapter, such as the Business Cockpit, uses for example `CibSevenAdapter`,
`CibSevenProcessingContext`, `CibSevenEngineFacts`, `CibSevenMultiInstances`,
`CibSevenTaskDefinitions`, `CibSevenEngineCustomizer`, `CibSevenEngineHolder`,
`CibSevenQuarkusEngineRegistry`, `CibSevenProcessVersions`, `CibSevenTaskRegistry` and
`VanillaBpCibSevenProperties`. They are in the package `io.vanillabp.cibseven` and below.

## Configuration

The adapter is a VanillaBP adapter of type `cibseven`. If CIB seven is the only BPMS of the
application, adding the dependency is all it takes: the adapter id is then the type, `cibseven`, and
the BPMN files are read from `<workflow-module-id>/processes/cibseven`. To configure an instance,
give it an id and set its `type`:

```yaml
vanillabp:
  prioritized-adapters:
    - cs
  adapters:
    cs:
      type: cibseven
      history-time-to-live: P30D
```

The keys are the ones of the Camunda 7 adapter, at `vanillabp.adapters.<id>.*`, and they are named
after the setters of the engine configuration, which CIB seven kept:
`database-schema-update`, `history-time-to-live`, `data-source-name`, `table-prefix`,
`serialization-format`, `engine-plugins`, `tenant-id`, `accept-unscoped-identifiers`,
`allow-listeners`, `beans-in-expressions` (Spring Boot only), `sleep-until-something-is-due`,
`db-metrics-reporting`, `dmn-feel-legacy-behavior`, `history-level`,
`allow-plugins-to-change-adapter-settings`, the block `history-cleanup`, which says when the engine
deletes old history, and the block `job-executor`, which sizes the thread pool of the job executor and
says how it fetches jobs. The
[README of the Camunda 7 adapter](https://github.com/vanillabp/camunda7-adapter#configuration)
describes each of them. The adapter reads none of CIB seven's own keys (`camunda.bpm.*`,
`quarkus.cibseven.*`), because it does not use CIB seven's starter or extension.

CIB seven's starter kept the prefix of Camunda's starter, `camunda.bpm.*`. So on Spring Boot such
a key ends the start, as in the Camunda 7 adapter, and the message says what to write instead. The
keys which `cibseven-adapter-spring-boot-webapps` hands to CIB seven's web applications,
`camunda.bpm.webapp.*` and `camunda.bpm.enabled`, are left alone. The webclient's own keys start
with `cibseven.` and are not affected.

CIB seven's Quarkus extension did not keep Camunda's prefix: it reads `quarkus.cibseven.*`. On
Quarkus such a key ends the start, and the message says what to write instead. The check comes
from the Camunda 7 adapter, and the rule for `ENGINE_EXTENSION_NAME` in
`rewrite/vanillabp-cibseven.yml` gives it CIB seven's name (`CibSevenEngineExtensionKeysTest`). A
key of Camunda's extension (`quarkus.camunda.*`) is not checked: no application had one, because
VanillaBP 1 had no adapter for Quarkus.

During a move from Camunda 7, an application has `camunda7-adapter-spring-boot-webapps` next to
this adapter, and that module sets `camunda.bpm.enabled` to `false` as its default. That does not
end the start, because the check skips the property sources which a webapps module of VanillaBP
adds. The same key written by the application still ends it. `CibSevenNextToTheCamunda7WebappsIT`
tests both.

These keys are new:

|                  Key                  |   Default    |                                                                  What it does                                                                  |
|---------------------------------------|--------------|------------------------------------------------------------------------------------------------------------------------------------------------|
| `modeler-enabled`                     | `false`      | Whether the engine creates and checks the tables of CIB seven's modeler and AI chat (`MOD_*`, `CHAT_MESSAGES`). Only the adapter level exists. |
| `expression-hardening-mode`           | `enforce`    | What the engine does when an expression or a model breaks the lists below: `off`, `report` or `enforce`.                                       |
| `execution-allow-list`                | `[external]` | The task types and script languages the engine may run. An empty list or `none` allows nothing.                                                |
| `denied-expression-access`            | none         | Entries added to the deny list of expressions. `-name` removes a default.                                                                      |
| `filter-expression-whitelist-enabled` | `true`       | Whether a task query or a filter may only use the expressions of the next key.                                                                 |
| `allowed-filter-expressions`          | none         | The expressions a task query or a filter may use. With the module `spring-boot-webapps` the default is the engine's list.                      |

CIB seven 2.2 added a modeler with tables of its own. CIB seven 3.0 calls them the webclient
extensions and switches them on with the engine setting `webclientExtensionsEnabled`. When they are
on and `database-schema-update` is `false`, the engine checks for the modeler's tables under the
table prefix. So a prefixed adapter id would not start on a schema with the tables of Camunda 7
only. VanillaBP does not use the modeler, so the adapter switches it off in every engine (decision 5
in the repository's DECISIONS.md). In CIB seven 2.2 the engine's default was on, since 3.0 it is
off. An application which wants it sets `modeler-enabled: true`. With a `table-prefix` it
then needs the prefixed modeler tables, too, and the boot check says so when they are missing.

CIB seven 3.0 added settings which limit what a model and an expression may do. Each of their keys
defaults to what VanillaBP itself uses, and a key opens more (decision 13 in the repository's
DECISIONS.md). So under the defaults:

- A model with a shell task or a mail task does not deploy. The message names the element and
  `execution-allow-list`. VanillaBP itself uses no external tasks. The entry `external` is for a
  task which something else serves: mark it with `implemented-externally: true`, see
  [A task something else serves](https://github.com/vanillabp/adapter-platform-integration/wiki/Workflow-tasks#a-task-something-else-serves).
  The adapter refuses every external task without that mark.
- A model with a script does not deploy either. The message names the element, the language and
  `execution-allow-list`. This covers script tasks, scripts in listeners and in input or output
  parameters, and conditions with a `language`. The engine itself would check the language only
  when a workflow reaches the script. A model which is already in the engine stays readable with a
  WARN. In the mode `report` the adapter only warns, in the mode `off` it says nothing.
- An expression may not reach the engine's services, for example
  `${execution.processEngineServices.runtimeService}`. The engine's own deny list (reflection,
  `lang:import`, the engine configuration, `java.lang.Runtime` and more) holds as well. Expressions
  which name a task definition, read the workflow aggregate or call `now()` and `dateTime()` work.
- A task query or a filter may hold no expression. The module `cibseven-adapter-spring-boot-webapps`
  allows the engine's list (`${currentUser()}`, `${now()}` and a few more), because its tasklist
  writes them. A key which the application sets wins, also an empty list.

`beans-in-expressions` closes one more way, on Spring Boot: under its default an expression reaches no
Spring bean. That key and the ones above do not depend on each other. With `beans-in-expressions: true`
the deny list still holds for whatever object an expression meets, so the bean with the engine itself
stays closed. A bean with one service of the engine, such as `RuntimeService`, is a bean like any other
and becomes reachable. A script reaches the beans as well, but only where `execution-allow-list` names
its language. `CibSevenExpressionHardeningIT` tests how the keys work together.

An engine plugin may not change these settings. It ends the start like a change to any other
setting the adapter sets, unless `allow-plugins-to-change-adapter-settings` is `true`.

On Quarkus an empty value counts as no value, so write `execution-allow-list: none` to allow
nothing. The configuration of Quarkus expands `${...}` itself, so escape the dollar of a query
expression there: `allowed-filter-expressions: \${currentUser()}`.

Each adapter id gets its own embedded engine, named `vanillabp-cibseven-<id>`. Two engines must not
share one set of tables. That holds across adapter types, too: a `cibseven` id and a `camunda7` or
`operaton` id on the same datasource without a `table-prefix` stop the start with a message which
names both ids (decision 47 in the Camunda 7 adapter's DECISIONS.md). `CibSevenSideBySideWithCamunda7IT`
tests it with the real Camunda 7 adapter.

An engine plugin is named by its CIB seven class, for example SPIN:

```yaml
vanillabp:
  adapters:
    cs:
      serialization-format: application/json
      engine-plugins:
        spin:
          plugin-class: org.cibseven.spin.plugin.impl.SpinProcessEnginePlugin
```

The dependencies are `org.cibseven.bpm:cibseven-engine-plugin-spin` and
`org.cibseven.spin:cibseven-spin-dataformat-json-jackson`. Since CIB seven 3.0 the JSON format needs
`com.jayway.jsonpath:json-path` 3.0.0 or newer. With an older one the engine does not start
(`SPIN/JACKSON-JSON-01018`). Spring Boot manages 3.0.0 from 4.2 on, but Spring Boot 4.1 manages an
older one. The Quarkus BOM manages none, so the version depends on your other dependencies. On
Spring Boot 4.1 and on Quarkus, import `org.cibseven.bpm:cibseven-bom` in your dependency management
before the BOM of the platform, or set the version of json-path yourself. `camunda-xstream` is built against
Camunda's packages and does not run on CIB seven, so `application/xstream` needs a plugin of your
own.

## CIB seven's web applications

CIB seven 3.0 has two kinds of web applications. Two modules serve them, both optional and both
for Spring Boot only:

|            Module            |                   Artifact                    |                        Serves                         |
|------------------------------|-----------------------------------------------|-------------------------------------------------------|
| `spring-boot-webapps`        | `cibseven-adapter-spring-boot-webapps`        | CIB seven's new webclient at `/webapp`                |
| `spring-boot-webapps-legacy` | `cibseven-adapter-spring-boot-webapps-legacy` | the classic Cockpit, Tasklist and Admin at `/camunda` |

The key `vanillabp.webapps.ui` chooses between them, for the whole application: `webclient` (the
default), `legacy` or `both`. `vanillabp.adapters.<id>.webapps.enabled` still switches the web
applications off for one adapter id. The [wiki page Web
applications](https://github.com/vanillabp/cibseven-adapter/wiki/Web-applications) describes this
for users. Decision 12 in the repository's DECISIONS.md says why the default is the webclient and
why the classic web applications are a module of their own.

```mermaid
flowchart LR
  key["vanillabp.webapps.ui"] --> filter["CibSevenWebappsUiFilter"]
  filter -->|webclient, both| wc["CIB seven's webclient<br>/webapp"]
  filter -->|legacy, both| legacy["CIB seven's legacy starter<br>/camunda"]
  legacy -. "needs" .- module["spring-boot-webapps-legacy"]
```

### The module `spring-boot-webapps`

It works like the module of the Camunda 7 adapter, and most of its code comes from there. CIB
seven's starter still reads `camunda.bpm.*`, so the module switches `camunda.bpm.enabled` off, and
it registers VanillaBP's engines with the runtime container. What is CIB seven's own:

1. **`CibSevenWebappsUi`** reads the key. A value which is none of the three ends the start. So
   does `legacy` or `both` without the legacy module on the class path. The message names the
   coordinates of the module and the wiki page. The class finds the module by the name of its
   class `CibSevenLegacyWebappsAutoConfiguration`, because this module must not depend on it.
   `CibSevenWebappsUiProperties` binds the key as well, because the platform ends the start for a
   key below `vanillabp` which no `@ConfigurationProperties` class binds. Without this module
   nothing binds it, and the key ends the start (`CibSevenWebappsKeyWithoutTheModuleTest` in
   `spring-boot`).
2. **`CibSevenWebappsUiFilter`** is an `AutoConfigurationImportFilter`. Both kinds of web
   applications switch on with the same key of CIB seven, `camunda.bpm.webapp.enabled`. So the
   filter leaves out the auto-configurations of the kind the application did not choose, before
   Spring Boot reads them. An entry of the array it gets can be `null`: an earlier filter removed
   it already, and it stays removed.
3. **The webclient talks to the engines directly.** Its default provider calls the engine REST
   API at `http://localhost:8080/engine-rest`, which an application of VanillaBP does not have.
   `CibSevenWebappsEnvironmentPostProcessor` sets `cibseven.webclient.bpm.provider` to
   `org.cibseven.webapp.providers.SevenDirectProvider`, as a default the application can
   override. That provider finds the engines in the runtime container.
4. **The webclient needs a secret.** It signs its login tokens with
   `cibseven.webclient.authentication.jwtSecret` and does not start without it. The module does
   not make up a secret, because every instance of the application has to use the same one
   (decision 6 in the repository's DECISIONS.md). `CibSevenWebclientSecret` checks the key while the
   application boots, but only where the webclient is served. Set it to a base64 text of at
   least 155 characters, for example:

   ```bash
   openssl rand -base64 120 | tr -d '\n'
   ```

   ```yaml
   cibseven:
     webclient:
       authentication:
         jwtSecret: ${WEBCLIENT_JWT_SECRET}
   ```
5. **`camunda.bpm.webapp.application-path` moves the webclient.** With Camunda 7 the key moves the
   classic web applications. With CIB seven it moves the webclient away from `/webapp`. The classic
   web applications move with `camunda.bpm.webapp.legacy-application-path`.
   `CibSevenWebappsVersionOneKeysTest` and `CibSevenLegacyWebappsPathsTest` hold both.

Some test classes came from the Camunda 7 adapter and asked for `/camunda`. In this module they ask
the webclient now (`CibSevenWebappsBootTest`, `CibSevenWebappsWithoutAdminUserTest`). Their
versions for `/camunda` are in the legacy module. `CibSevenWebappsTwoAdapterIdsTest` moved there
as `CibSevenLegacyWebappsTwoAdapterIdsTest`, and `CibSevenWebclientTest` does its work for the
webclient. A sync which changes one of these tests in the Camunda 7 adapter brings the change to the
old place. Carry it over by hand.

### The module `spring-boot-webapps-legacy`

CIB seven deprecated the classic web applications with 3.0. They are a starter of their own,
`org.cibseven.bpm.springboot:cibseven-bpm-spring-boot-starter-webapp-legacy`. It brings their
classes, but not their UI files. Those are only in `org.cibseven.bpm.webapp:cibseven-webapp-webjar`
in version 2.2.0. Version 3.0.0 of the same artifact holds the UI of the webclient, and Maven puts
only one version of an artifact on the class path. So the module unpacks the UI files of 2.2.0 into
its own jar (`maven-dependency-plugin`, property `cibseven-legacy-webjar.version` in the root POM).

The module depends on `spring-boot-webapps`, never the other way round. Its only class,
`CibSevenLegacyWebappsAutoConfiguration`, writes to the log whether the classic web applications
are served. Where the module is there and the key says `webclient`, the log says how to switch them
on. CIB seven's own auto-configuration serves them.

`CibSevenLegacyWebappsBootTest`, `CibSevenTasklistCompletesATaskTest`, `CibSevenWebappsBothTest`,
`CibSevenLegacyWebappsStayOffTest` and `CibSevenLegacyWebappsPathsTest` test this module.

### Both modules

The web applications of the Camunda 7 adapter and of this adapter in one application are not
supported: both starters read `camunda.bpm.*` and both want `/camunda`. On Quarkus there are no web
applications, as with Camunda 7.

`CibSevenWebclientTest` and `CibSevenWebclientCompletesATaskTest` show that the webclient serves
the engines of VanillaBP: it lists the engines of two adapter ids, checks a login against the
engine the user chose, and completes a user task, after which VanillaBP runs the next service task.
`CibSevenTasklistCompletesATaskTest` does the same in the classic Tasklist.

## Supported CIB seven version

|   Adapter version    | CIB seven version it was built and tested with |
|----------------------|------------------------------------------------|
| `2.0.0-3.0-SNAPSHOT` | 3.0.0                                          |

The root POM pins CIB seven in the property `cibseven.version`, and the adapter version carries the
CIB seven minor, like the Camunda 8 adapter carries the cluster minor (decision 3 in the
repository's DECISIONS.md). There is one line of this adapter, and it follows the newest CIB seven
minor:

- CIB seven publishes only its minors on Maven Central, two a year. Its patch releases (`3.0.1`, ...)
  are for the customers of its paid editions. **A patch is safe to use**: it keeps the API and the
  database schema. An application with a patch sets the version in its own dependency management,
  for instance with the `org.cibseven.bpm:cibseven-bom` of that patch.
- **Do not set another minor.** The adapter uses engine classes under `.impl.`, and CIB seven may
  change them in any minor. Each minor also needs a database upgrade.
- Because the minor is part of the version, a second line for an older minor can come later
  without a rename. It comes when a user asks for it.
- Renovate keeps the pin inside the minor. A nightly build runs the whole suite against the newest
  CIB seven version on Maven Central (`.github/workflows/nightly-next-cibseven.yaml`). A red night
  opens an issue labelled `nightly-next-cibseven`.

CIB seven 3.0 runs on Java 17, 21 and 25, on Spring Boot 4.1 and Jakarta EE 11. The adapter is built
for Java 21, like VanillaBP.

## Migrating from Camunda 7

There are two ways, and both keep the BPMN models as they are.

### In place

This is the way CIB seven documents in "Camunda Migration" of its manual: first update to Camunda
7.24, then swap the jars. The `ACT_*` tables stay. With VanillaBP:

1. Update to the Camunda 7 adapter on Camunda 7.24 first.
2. Replace the dependency of the Camunda 7 adapter by the one of this adapter.
3. Change the `type` of the adapter id from `camunda7` to `cibseven`. Keep the id, and keep
   `data-source-name` and `table-prefix` as they were.
4. Replace class names of Camunda in your configuration, for example the plugin class
   `org.camunda.spin.plugin.impl.SpinProcessEnginePlugin` by
   `org.cibseven.spin.plugin.impl.SpinProcessEnginePlugin`.

CIB seven's upgrade scripts from 7.24 to 2.1, from 2.1 to 2.2 and from 2.2 to 3.0 add rows to the
schema log and the tables of the modeler. They are in
`cibseven-engine-3.0.0.jar!/org/cibseven/bpm/engine/db/upgrade/`.
Run them as CIB seven's manual says. The modeler's tables are only used with
`modeler-enabled: true`. `CibSevenInPlaceSwitchFromCamunda7IT` starts this adapter on the tables the
Camunda 7 adapter wrote, with `database-schema-update: true`, and the engine starts without them.

The first start deploys **no new version**. The Camunda 7 adapter and this adapter write the same
deployment source, `<adapter id>:<workflow module id>`, and the engine's duplicate filter compares
it. So the deployments of the Camunda 7 adapter stay the current ones, and running workflows go on
where they are. This adapter reads them as its own, so its checks do not report them as somebody
else's (decision 7 in the repository's DECISIONS.md). `CibSevenInPlaceSwitchFromCamunda7IT` starts a
workflow on the Camunda 7 adapter and finishes it here.

Data which names a Camunda class stays as it is. That is, for example, a Java object which the
engine stored serialized, or a script which names `org.camunda` classes. CIB seven has the engine
settings `useCibSevenNamespaceInReflection` and `useCibSevenNamespaceInScripting` for that. The
adapter itself writes no class names into the database.

### Side by side

VanillaBP's migration feature runs two adapters next to each other: the Camunda 7 adapter keeps
serving the workflows which run on it, and new workflows start on CIB seven. The application lists
both, CIB seven first:

```yaml
vanillabp:
  prioritized-adapters:
    - cs
    - c7
  adapters:
    cs:
      type: cibseven
      data-source-name: cibsevenDataSource
    c7:
      type: camunda7
```

The two engines need tables of their own: a datasource of their own (`data-source-name`, as above)
or a `table-prefix` of their own. On the same tables, the start stops with a message which names
both adapter ids.

`CibSevenSideBySideWithCamunda7IT` runs this on Spring Boot, and `CibSevenSideBySideWithCamunda7Test`
on Quarkus. On Spring Boot the application runs twice on the same
databases, first with Camunda 7 in front, then with CIB seven in front. The workflow started before
the switch finishes on Camunda 7, the new one runs on CIB seven, and each engine runs a FEEL
decision. Both engines use the same FEEL engine library, `org.camunda.feel:feel-engine` with the
classifier `scala-shaded`, so one copy on the classpath serves both. Camunda 7.24 brings 1.19.3, CIB
seven 3.0 brings 1.19.6, and Maven puts 1.19.6 on the classpath of the tests. Both engines pass with
it. Check this again with each new CIB seven minor.

**On Quarkus, at most one of the two datasources may be without XA.** An engine on a named
datasource (`data-source-name`) shares its transactions with the application's datasource. Its job
loads and saves the workflow aggregate there, and the outbox and the delivery log write there.
Narayana, the transaction manager, takes in only one datasource without XA per transaction. If
neither side uses XA, the task handler runs, but then the engine's job rolls back with
`Exception in association of connection to existing transaction`. A start through the outbox fails
the same way. So make the engine's datasource an XA datasource
(`quarkus.datasource.<name>.jdbc.transactions: xa`). Making the application's datasource an XA
datasource works as well. The JDBC driver has to support XA. If neither is XA, the boot stops and
names both keys. An application whose only datasource is the engine's needs no XA, because each
transaction has one datasource then. `CibSevenNamedDataSourceWithoutXaTest` tests the message.
`CibSevenXaOnTheApplicationDataSourceTest` and `CibSevenOnlyANamedDataSourceTest` run a workflow to
its end in the two setups which need no change. The rule comes from the Camunda 7 adapter, and its
[README](https://github.com/vanillabp/camunda7-adapter#readme) shows an example with two
datasources.

## Known issues

- **Web applications of both engines in one application** are not supported.
- **The classic web applications are deprecated by CIB seven.** Their UI files exist only in
  `cibseven-webapp-webjar` 2.2.0, and the module `spring-boot-webapps-legacy` carries a copy of
  them. When CIB seven drops the legacy starter, the module goes as well. See
  [CIB seven's web applications](#cib-sevens-web-applications).
- **CIB seven 3.0 uses the real expression language API**, `jakarta.el` of EL 6, instead of a copy
  of its own. The recipe rewrites the imports. The API comes with `cibseven-engine`, through
  `cibseven-engine-dmn`, which also brings Expressly as the implementation.

## Building

You need a JDK 21 or newer, and Maven. Then:

```bash
mvn spotless:apply
mvn install
```

Use `install`, not `verify`: the Quarkus tests start the extension from the local Maven repository.
`spi-for-java` and the platform come from the snapshot repository of Maven Central. The module
`migration-tests` also needs the Camunda 7 adapter, whose snapshots need a login, see
[`CONTRIBUTING.md`](./CONTRIBUTING.md#snapshots). The engine runs embedded on H2, so the tests need
no Docker.

Every push to `main` publishes the snapshots to the snapshot repository of Maven Central, and the
coverage reports to GitHub Pages (`.github/workflows/publish-snapshots.yaml`). Two builds run every
night: one against the newest platform snapshot (`nightly-platform-snapshot.yaml`) and one against
the newest CIB seven version (`nightly-next-cibseven.yaml`). A red night opens an issue.

## Making the code again from Camunda 7

One command makes the code again from a commit of the Camunda 7 adapter and commits the result to
the branch `generated`:

```bash
bin/sync-from-camunda7.sh <tag or sha of the Camunda 7 adapter>
```

`C7_REPOSITORY` names another clone, a local path works too. The same commit gives the same tree, so
a second run commits nothing. Then `main` merges `generated`. [`CONTRIBUTING.md`](./CONTRIBUTING.md#following-the-camunda-7-adapter)
describes the steps, and what to look for in the Camunda 7 diff. The workflow
`sync-from-camunda7.yaml` does the first part every night against `main` of the Camunda 7 adapter,
and opens a pull request when the result changed.

## Test coverage

`mvn install` builds one aggregated JaCoCo report per platform, into
`test-coverage-report/spring-boot/report` and `test-coverage-report/quarkus/report`. The module
`test-coverage-report/coverage-gate` fails the build below 85 percent of covered instructions per
platform. The rule is 90. Both work as in the Camunda 7 adapter, whose README says more.

## License

VanillaBP is published under the [Apache License, Version 2.0](./LICENSE). CIB seven is published
under the Apache License, Version 2.0, too.
