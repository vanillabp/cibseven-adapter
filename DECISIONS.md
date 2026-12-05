# Decision log

The code of this repository points at the decisions below. A number is handed out once. It is never
reused or renumbered, so a citation always finds its entry. A decision which gets overturned keeps
its entry. The entry is marked as superseded and names the entry which replaced it.

Most of the code here is made from the Camunda 7 adapter (decision 2). That code cites the decisions
of the Camunda 7 adapter, and it says so: `see decision 7 in the Camunda 7 adapter's DECISIONS.md`.
Code written for this repository cites the entries below, in the usual form
`see decision 2 in the repository's DECISIONS.md`. `bin/check-decision-citations.sh` reads only the
second form, so it checks the entries of this file and nothing else.

The links below point into this repository's [`README.md`](./README.md). The README has the details
an entry leaves out on purpose.

### 1. The decisions of the Camunda 7 adapter apply here, unless an entry below says otherwise

This adapter does what the Camunda 7 adapter does, with CIB seven as the engine. Its code is made
from the Camunda 7 code, and the reasons for that code are written down in the
[decision log of the Camunda 7 adapter](https://github.com/vanillabp/camunda7-adapter/blob/main/DECISIONS.md).
They hold here as well. Copying them would give two texts which drift apart, so they stay there.

An entry below is about one of two things. Either CIB seven differs from Camunda 7, or this
repository differs from the Camunda 7 repository. Where an entry below contradicts a decision of the
Camunda 7 adapter, the entry below wins in this repository.

A change to a decision of the Camunda 7 adapter reaches this repository with the next sync
(decision 2). Whoever runs the sync reads the new entries of that log and asks whether one of them
needs an entry here.

### 2. The code is made from the Camunda 7 adapter, and a merge brings each Camunda 7 change over

CIB seven is a fork of Camunda 7. It renamed the packages and the jars, and it kept the API. So
this adapter is the Camunda 7 adapter with other names, plus a few changes where CIB seven behaves
differently. The Camunda 7 adapter keeps changing, by about fifty pull requests a month, and nearly
all of its changes are wanted here too. A copy made once would be out of date within a week, and
porting each change by hand would cost the most and miss some. So the code is made again from a
commit of the Camunda 7 adapter whenever it is to follow:

- `bin/sync-from-camunda7.sh` copies the Camunda 7 tree and runs the OpenRewrite recipe
  `rewrite/vanillabp-cibseven.yml` over it. The recipe renames the engine's packages and jars,
  the package of the model API's extension elements, which CIB seven renamed on its own, and
  VanillaBP's own names (decision 4). The script commits the result to the branch `generated` as
  `generated from C7 <sha>`.
- `generated` holds nothing else. Nobody edits it by hand. `main` merges it. Everything this
  repository does differently sits on `main` as ordinary commits on top, so a conflict appears
  only where a Camunda 7 change touches one of those places.
- Files which `main` writes itself are never copied: the workflows, `README.md`, `DECISIONS.md`,
  `AGENTS.md`, `CONTRIBUTING.md`, `CLAUDE.md`, `UPGRADE.md` and `renovate.json`. The script lists
  them.

CIB seven publishes a recipe of its own, `org.cibseven.ReplaceCamundaWithCIBSeven`. It is not used,
because it renames every `org.camunda`: the groupId `org.camunda.community.vanillabp` and the FEEL
engine `org.camunda.feel`, which CIB seven shares with Camunda, would change too. And it does not
know the package of the extension elements.

The same commit of the Camunda 7 adapter with the same recipe always gives the same tree. A second
run of the script commits nothing. The workflow `sync-from-camunda7.yaml` runs the script every
night against `main` of the Camunda 7 adapter, and opens a pull request from `generated` when the
result changed.

The recipe renames symbols and names in text. What it cannot see is behaviour: a new Camunda name
in a string which CIB seven changed, a new use of the deployment source, a new engine setting whose
default CIB seven changed. So each sync ends with a search of the Camunda 7 diff for those places.
`CONTRIBUTING.md` holds the procedure and the search.

A test class of the Camunda 7 adapter whose name starts with `C7`, such as `C7E2eAggregate`, keeps
its name. Only classes named `Camunda7...` are renamed.

### 3. One CIB seven minor is pinned, and the adapter version names it

The root POM pins CIB seven in the property `cibseven.version`, at the public release of a minor,
`x.y.0`. The adapter's own version carries the minor: `2.0.0-2.2` is VanillaBP 2.0.0 for CIB seven
2.2. This is the form of the Camunda 8 adapter, which carries the cluster minor the same way.

CIB seven publishes only its minors on Maven Central, two a year. Its patch releases are monthly,
but only for customers of its paid editions, and the previous minor gets them for about five months
after the next minor is out. A patch keeps the API and the database schema. A minor needs a
database upgrade and may break: 2.2 dropped Java 11, 2.3 stops shading the expression language.
The engine runs inside the application, so there is no cluster to match as with Camunda 8. But a
company with a support contract may stay on an older minor for a long time. So:

- There is one line of this adapter, and it follows the newest CIB seven minor. Since the minor is
  part of the version from the start, a second line for an older minor can come later without a
  rename. It comes when a user asks for it.
- An application with a patch release of CIB seven sets that version in its own dependency
  management. That is safe, because a patch keeps the API and the schema.
- An application must not set another minor. The adapter uses engine classes under `.impl.`,
  which CIB seven may change in any minor.
- Renovate keeps the pin inside the minor. A new minor is a story of its own, and the minor in the
  recipe, in the root POM and in the adapter version change together.
- The nightly workflow `nightly-next-cibseven.yaml` builds against the newest CIB seven version on
  Maven Central. A red night opens an issue.

See [Supported CIB seven version](./README.md#supported-cib-seven-version).

### 4. The adapter has a name of its own everywhere: type, package, artifacts and capability

The adapter must be able to run next to the Camunda 7 adapter in one application. That is how an
application moves from Camunda 7 to CIB seven side by side. Two classes with the same name on one
classpath, or two Quarkus extensions with the same capability, break that. So nothing of this
adapter carries the name of the Camunda 7 adapter:

|         What          |           Camunda 7 adapter            |              This adapter              |
|-----------------------|----------------------------------------|----------------------------------------|
| adapter type          | `camunda7`                             | `cibseven`                             |
| Maven groupId         | `org.camunda.community.vanillabp`      | `io.vanillabp`                         |
| artifactIds           | `camunda7-adapter...`                  | `cibseven-adapter...`                  |
| Java package          | `io.vanillabp.camunda7`                | `io.vanillabp.cibseven`                |
| class names           | `Camunda7...`                          | `CibSeven...`                          |
| Quarkus extension     | `vanillabp-camunda7`                   | `vanillabp-cibseven`                   |
| Quarkus capability    | `io.vanillabp.adapter.camunda7`        | `io.vanillabp.adapter.cibseven`        |
| engine and bean names | `vanillabp-camunda7-<id>`, `Camunda7_` | `vanillabp-cibseven-<id>`, `CibSeven_` |

The groupId is not the one of the Camunda Community Hub, because CIB seven is not a Camunda
project. The recipe `rewrite/vanillabp-cibseven.yml` writes all of these names, so a sync keeps
them. `CibSevenSideBySideWithCamunda7IT` runs both adapters in one application.

Some tests of the Camunda 7 adapter put a stand-in for a CIB seven adapter next to it, to see that
two engines on the same tables are refused across adapter types. Here the stand-in would have the
type of the adapter itself, so the recipe turns it into a stand-in for Operaton, the other fork.

### 5. CIB seven's modeler tables are off unless the application switches them on

CIB seven 2.2 added a modeler and an AI chat to the engine, with nine tables of their own: eight
`MOD_*` tables and `CHAT_MESSAGES`. The engine setting `modelerEnabled` is `true` by default. Then
the engine creates the tables, and with `database-schema-update: false` it checks that they are
there. It looks for `MOD_ELEMENT_TEMPLATES` under the table prefix. So an adapter id with a
`table-prefix`, the setup for two engines on one database, does not start on a schema which holds
only the tables of Camunda 7: `ENGINE-03056 Tables are missing for the following components:
[modeler]`.

VanillaBP does not use the modeler. So the key `vanillabp.adapters.<id>.modeler-enabled` is `false`
unless the application sets it, on both platforms, and `CibSevenModeler` writes it into every engine
the adapter builds. An application which wants the modeler sets it to `true`. With a table prefix
it then needs the prefixed modeler tables as well, and the boot check of
`CibSevenTablePrefixSchema` asks for them. Only the adapter level exists, because the setting
belongs to the engine.

The other way would have been to keep the engine's default and teach the boot check the modeler's
table. Then every prefixed setup would need nine tables nobody uses.

*Changed on 2026-11-21 with the move to CIB seven 3.0. CIB seven 3.0 calls the modeler's tables the
webclient extensions and adds a few. The engine setting is now `webclientExtensionsEnabled`, and its
default is `false`. `modelerEnabled` is a deprecated alias of it. The adapter writes its key through
the new setter. What the entry decides stays the same: the key stays `modeler-enabled`, and the
adapter writes it into every engine, so the engine's default never decides.*

### 6. The web application module asks for the secret of CIB seven's webclient, and does not make one up

CIB seven's web application starter for Spring Boot 4 brings two things: the classic web
applications at `/camunda` and the new CIB seven webclient at `/webapp`. The webclient signs its
login tokens with `cibseven.webclient.authentication.jwtSecret`, a base64 text of at least 155
characters. Without a valid one the application does not start, and the failure names neither
this module nor the key.

A secret is not something the adapter may make up. Every instance of an application has to sign
with the same one, and a secret in the code of a library is no secret. So `CibSevenWebclientSecret`
checks the key while the application boots, by the same two rules the webclient applies, and names
the key, the length and a way to get a secret when one of them is broken.

CIB seven answers `GET /camunda` with a page of its own, where Camunda 7 redirects into
`/camunda/app/`. The two tests which asked for the redirect accept the page as well. With CIB seven
3.0 the webclient is the default, and the classic web applications need a module of their own
(decision 12).

**Changed in part:** see decision 12. The check of the secret runs only where the webclient is
served.

### 7. A deployment of the Camunda 7 adapter or of the Operaton adapter counts as one of this adapter's own

CIB seven runs on the database of Camunda 7. CIB seven documents the way: update to Camunda 7.24,
then swap the jars. So an application can stop on the Camunda 7 adapter and start again on this
one, on the same database. All three adapters write the source `<adapter id>:<workflow module id>`
into a deployment (decision 17 in the Camunda 7 adapter's DECISIONS.md). A check tells the
deployments of a VanillaBP adapter from those of somebody else by that form. So a deployment of the
Camunda 7 adapter or of the Operaton adapter, the other fork of Camunda 7 on the same tables, counts
as this adapter's own. A check which reports who else holds a process then does not blame the
application's own earlier deployments.

The first start after the switch keeps the adapter id, so it writes the same source. The adapters
prepare a model the same way, so the XML is the same as well. The engine's duplicate filter compares
both and deploys nothing new. Running workflows go on, on the deployment the Camunda 7 adapter made.
`CibSevenInPlaceSwitchFromCamunda7IT` starts a workflow on the Camunda 7 adapter and finishes it on
this one. See [Migrating from Camunda 7](./README.md#migrating-from-camunda-7).

*Changed on 2026-11-10 by the sync of Camunda 7 commit 10b7bad. Before, the Camunda 7 adapter wrote
`camunda7:<adapter id>`, the Operaton adapter `operaton:<adapter id>` and this adapter
`cibseven:<adapter id>`. So this adapter read all three marks as its own, and the first start after
the switch deployed a new version of every process. The Camunda 7 adapter changed the source in its
decision 17. Now all adapters write the same source, so the extra marks and the new version are
gone. What the entry decides stays the same.*

### 8. The tests with the Camunda 7 adapter are modules of their own

Some tests run the Camunda 7 adapter in the same application as this adapter: the side-by-side
migration, the refusal of both adapters on the same tables, and the switch of a database. They need
the Camunda 7 adapter on the classpath. They live in two modules of their own, `migration-tests`
for Spring Boot and `quarkus/migration-tests` for Quarkus, and not in the integration test modules,
for two reasons:

- The integration test modules come from the Camunda 7 adapter. Their POMs and configurations
  change with every sync, and a module of this repository's own never meets a conflict there.
- The snapshots of the Camunda 7 adapter are only in the GitHub Packages registry of the Camunda
  Community Hub, which wants a login even for reading. Modules of their own keep that need to two
  places. Every other module builds without the login.

Both modules name that registry under the id `vanillabp-camunda7-adapter`. A
build needs a server entry with that id and a token with `read:packages`. Once the Camunda 7 adapter
has a release on Maven Central, the modules use it and the registry goes away. The coverage report
of each platform reads the execution data of its module.

The modules publish nothing, but each builds its empty jar and leaves itself out of the bundle for
Maven Central with `excludeArtifacts`. The publishing plugin stops the whole publish when a module
of the reactor assigns no file.

### 9. The Camunda 7 adapter comes from `vanillabp/camunda7-adapter` as `io.vanillabp`

Proposed by story 2085. It changes decisions 2, 4 and 8.

**Why.** Since story 2083 the Camunda 7 adapter is built in `vanillabp/camunda7-adapter` again. Its
artifacts have the groupId `io.vanillabp`, and its snapshots go to the snapshot repository of Maven
Central. The copy in the Camunda Community Hub is frozen and holds only version 1.

**What holds.**

- `bin/sync-from-camunda7.sh` clones `vanillabp/camunda7-adapter` by default.
- Decision 2: the recipe no longer renames a groupId, because both adapters use `io.vanillabp`. The
  rule `camunda7` -> `cibseven` renames the artifactIds `io.vanillabp:camunda7-*` and the links to
  the repository and its wiki. No artifact of `spi-for-java` or of the platform has `camunda7` in its
  name, so the rule leaves them alone. A mention of version 1 in the Camunda Community Hub stays as
  it is. `org.cibseven.ReplaceCamundaWithCIBSeven` is still not used, because of the FEEL engine
  `org.camunda.feel` and the package of the extension elements.
- Decision 4: the groupId row of the table reads `io.vanillabp` on both sides. The artifactIds keep
  the two adapters apart.
- Decision 8: the migration modules take the Camunda 7 adapter from the snapshot repository of Maven
  Central, like every other VanillaBP snapshot. There is no GitHub Packages registry, no server entry
  and no token any more. The modules stay modules of their own for the first reason of decision 8.

**Addendum:** see decision 10.

### 10. Snapshots go to GitHub Packages as well, and the workflows can read them from there

Proposed by story 2158. It adds to decision 9, which says that the migration modules take the Camunda 7 adapter from the snapshot repository of Maven Central and need no GitHub Packages registry, no server entry and no token. That stays true on your machine. In the workflows the Camunda 7 adapter comes from GitHub Packages once the switch below is set, with the `GITHUB_TOKEN` of the run.

**What was decided.** Every push to `main` publishes the snapshots of this repository to two places in one build: to
the snapshot repository of Maven Central, as before, and to GitHub Packages of this repository.
The profile `publish-snapshots` of the root POM does both. It publishes only where the Actions
variable `VANILLABP_PUBLISH` is `true`; the vanillabp organization sets it, a fork does not have it.
The profile `central-portal` of the parent is still what a release uses.

The workflows read the snapshots of the other VanillaBP repositories from GitHub Packages once the
organization sets the Actions variable `VANILLABP_SNAPSHOTS_FROM` to `github-packages`, and from the
snapshot repository of Maven Central while it is not set. `.github/maven/settings.xml` holds the
switch, a filter per repository by groupId, and the servers. Reading uses the `GITHUB_TOKEN` of
the run with `packages: read`; nobody has to create a token.

On your own machine nothing changes. `io.vanillabp:release-parent` still names the snapshot
repository of Maven Central, it still gets every snapshot, and reading it still needs no login.

**Why.** Maven Central answers the shared GitHub runners with HTTP 429 and a pause of about half an hour.
A build which asks Central for every VanillaBP snapshot stops there several times a week. GitHub
Packages has no such limit documented, and downloads with the `GITHUB_TOKEN` cost nothing. Maven
Central keeps the snapshots for everybody without a GitHub token. The switch is an organization
variable, so the builds go back to Maven Central without a push should GitHub Packages fail.

**Where it is referred to:** the addendum line of decision 9. `CONTRIBUTING.md` describes the
same, and `.github/maven/settings.xml` and the workflows say it in their comments.

**Addendum:** see decision 11.

### 11. Addendum to decision 10: a snapshot reaches Maven Central again, without a sources jar, and a refused request is repeated

Proposed by stories 2162 and 2160, 2026-11-13. It adds to decision 10, which brought the profile
`publish-snapshots`. The rest of decision 10 holds. `adapter-platform-integration` made the same
change, see decision 139 in adapter-platform-integration for the URL and decision 140 in
adapter-platform-integration for the sources jar and the repeats.

No file of this repository changes for it. `pom.xml` and `.mvn/maven.config` come from the Camunda 7
adapter through `bin/sync-from-camunda7.sh`, which keeps only the files in `KEPT_BY_MAIN` as they
are here. So this repository takes the change with the first sync after it is on `main` of the
Camunda 7 adapter, see decision 66 in camunda7-adapter. Until then a snapshot of this repository
still goes to GitHub Packages twice and not to Maven Central. The paragraphs below describe the POM
as it is after that sync.

**The snapshot reaches Maven Central again.** The profile `publish-snapshots` sets the snapshot
repository of the POM to GitHub Packages, because that is where `maven-deploy-plugin` uploads.
`central-publishing-maven-plugin` 0.12.0 reads the same setting: where its configuration names no
`centralSnapshotsUrl`, it uploads a snapshot to the snapshot repository of the POM. So since story
2158 every snapshot of this repository went to GitHub Packages twice and never to Maven Central, and
the build stayed green. The configuration of the plugin in the profile now names
`https://central.sonatype.com/repository/maven-snapshots/` as `centralSnapshotsUrl`. The modules
which are not published keep `skip.central.release`, so the list of published modules is the same as
before.

**A snapshot carries no sources jar.** Maven Central answers the GitHub runners with 429 Too Many
Requests, and every file a publish uploads is one more request. The root POM no longer binds
`maven-source-plugin`, so a snapshot carries the jar, the POM and their checksums, and nothing else.
GitHub Packages gets no sources jar either, because both repositories get their files from one
build. A release still carries a sources jar and a javadoc jar: the release workflow runs with the
profile `release` of `io.vanillabp:release-parent`, which binds both. A developer who opens a class
of a snapshot in the IDE sees decompiled code again, as before the root POM bound the plugin.

**A refused request is repeated.** `.mvn/maven.config` tells Maven to repeat a request which a
server answers with 429 or 503. It repeats a request at most twice and waits as long as the
`Retry-After` header asks, up to 35 minutes. Central blocks a runner for about half an hour, and
every request during the block makes it longer, so waiting once is better than asking again. Maven
also uploads one file after the other instead of five at once. The file applies to every build of
this repository, on a laptop and in a pull request as well.

**Where it is referred to:** the addendum line of decision 10 and nothing else in this repository.
In the Camunda 7 adapter, the comments in `pom.xml` and in `.mvn/maven.config` describe it.

### 12. The webclient is the default, and the classic web applications are a module of their own

Decided by the maintainer on 2026-11-22, with the move to CIB seven 3.0.

This replaces decision 6 in part. The secret stays as decision 6 says. Two things change:

- Decision 6 said "The classic web applications themselves are where they were. Whether the new
  webclient shows the engines of VanillaBP has not been tested." It now says: "With CIB seven 3.0
  the webclient is the default, and the classic web applications need a module of their own
  (decision 12)."
- The check of the secret runs only where the webclient is served. With only the classic web
  applications there is no webclient, and nothing signs a token.

#### What changed in CIB seven 3.0

CIB seven 3.0 deprecated the classic Cockpit, Tasklist and Admin. Its web application starter now
brings only the new webclient at `/webapp`. The classic web applications are a starter of their own,
`cibseven-bpm-spring-boot-starter-webapp-legacy`. That starter brings their classes, but not their
UI files. The UI files are only in `cibseven-webapp-webjar` 2.2.0. Version 3.0.0 of the same
artifact holds the UI of the webclient, and Maven puts only one version of an artifact on the class
path.

#### The decision

1. The key `vanillabp.webapps.ui` chooses the web applications, for the whole application:
   `webclient`, `legacy` or `both`. It is one key for all adapter ids, because both kinds of web
   applications find their engines in the same runtime container and show all of them.
   `vanillabp.adapters.<id>.webapps.enabled` still switches the web applications off for one
   adapter id.
2. The default is `webclient`. An application which moves to CIB seven 3.0 wants the new UI.
3. The classic web applications are in the optional module
   `cibseven-adapter-spring-boot-webapps-legacy`, which the application adds itself. It holds CIB
   seven's legacy starter and a copy of the UI files of `cibseven-webapp-webjar` 2.2.0. The module
   `cibseven-adapter-spring-boot-webapps` does not depend on it. So an application which does not
   want a deprecated UI does not get its jars.
4. `legacy` or `both` without the legacy module ends the start. The message names the coordinates
   of the module and the page of the wiki. With the module and `webclient`, the classic web
   applications stay off, and the log says how to switch them on.

#### The trap for an application of Camunda 7

`camunda.bpm.webapp.application-path` moved Cockpit, Tasklist and Admin with Camunda 7. With CIB
seven it moves the webclient. The classic web applications move with
`camunda.bpm.webapp.legacy-application-path`. An application which set the first key for Camunda 7
finds its webclient at that path, and the classic web applications at `/camunda`, if it added the
legacy module. The wiki says so on the page about the web applications.

#### Rejected

- **The classic web applications in the main module, switched by the key.** Every application would
  carry the jars of a deprecated UI, and every CVE report about them.
- **`both` as the default.** It would keep the old paths working for an application from Camunda 7.
  But the classic web applications are deprecated, and a default would keep them alive longer than
  CIB seven does.
- **A key per adapter id.** Both kinds of web applications show every engine of the runtime
  container, so a choice per adapter id cannot be kept.

#### Where it is cited

- javadoc of `CibSevenWebappsUi`
- the root `pom.xml`, comment on `cibseven-legacy-webjar.version`
- `README.md`, section "CIB seven's web applications"
- the wiki page "Web applications" describes the rule without citing it

### 13. The security settings of CIB seven 3.0 have keys, and each default allows only what VanillaBP uses

Decided by the maintainer on 2026-12-05.

CIB seven 3.0 added settings which limit what a model and an expression may do: a deny list for
expressions (`deniedExpressionAccess`), an allow list for task types and script languages
(`executionAllowList`), a mode for both (`expressionHardeningMode`), and a list of the expressions a
task query or a filter may use (`allowedFilterExpressions`, `enableFilterExpressionWhitelist`).

**The rule.** A setting of the engine gets a key of the adapter, unless a technical reason speaks
against it. For these settings one more rule holds, and it holds for every default this adapter
chooses: nothing outside the way VanillaBP uses the engine is open by default. Whoever leaves that way
says so with a key. The VanillaBP way is this: a task is wired by a `camunda:expression` or
`camunda:delegateExpression` which names a task definition. A condition, a multi-instance collection
and the like read the attributes of the workflow aggregate (`${amount > 100}`,
`${items[1].itemId}`). An external task exists only where the application marks it as implemented
externally. There are no scripts, no shell tasks and no mail tasks. A decision table is evaluated
by the engine, in FEEL or JUEL, and neither goes through a script engine.

**The keys and their defaults.** All of them are at `vanillabp.adapters.<id>.*`, on both platforms,
and only at the adapter level, because the settings belong to the engine.

|                  Key                  |                        Default                         |                                                                                                                                                                                                                                                       Why                                                                                                                                                                                                                                                       |
|---------------------------------------|--------------------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `expression-hardening-mode`           | `enforce`                                              | `off` checks nothing and `report` only logs. Only `enforce` refuses. It is also the engine's default.                                                                                                                                                                                                                                                                                                                                                                                                           |
| `execution-allow-list`                | `[external]`                                           | VanillaBP itself uses no external tasks. The entry is for a task which something else serves: the application marks it with `implemented-externally: true` ([A task something else serves](https://github.com/vanillabp/adapter-platform-integration/wiki/Workflow-tasks#a-task-something-else-serves)), and that property is the consent, task by task. The deployment refuses every external task without the mark. Without the list, the engine checks nothing and runs every task type and script language. |
| `denied-expression-access`            | the engine's defaults and three entries of the adapter | The adapter adds the type `org.cibseven.bpm.engine.ProcessEngineServices` and the members `getProcessEngineServices` and `getProcessEngine` of `ProcessEngineServicesAware`. Through them an expression could start, change or delete any workflow. The VanillaBP way never needs them.                                                                                                                                                                                                                         |
| `filter-expression-whitelist-enabled` | `true`                                                 | The engine's default. A query may only use the expressions of the list.                                                                                                                                                                                                                                                                                                                                                                                                                                         |
| `allowed-filter-expressions`          | empty                                                  | VanillaBP writes no query with expressions, so a query may only hold plain values.                                                                                                                                                                                                                                                                                                                                                                                                                              |

Details which several places rely on:

- **An empty allow list allows nothing.** The engine reads an empty list as "check nothing". The
  adapter passes the entry `none` instead, which no task type and no script language has, so the
  check stays on and refuses everything. `none` is also what an application writes on Quarkus,
  where an empty value counts as no value. Switching the check off is
  `expression-hardening-mode: off`.
- **Entries of the allow list are names.** An entry with a leading `-`, a `*`, a blank or a comma ends
  the start. The engine would refuse the first two as well, but with a message about its own setting.
- **The deny list is added to, not replaced.** That is how the engine reads it. An entry `-name`
  removes a default. The engine accepts this only for its own defaults. The adapter accepts it for
  its own three entries too: it drops such an entry before it passes the rest on. Removing anything
  else ends the start, and so does an entry the engine would refuse. Functions like `now()` and
  `dateTime()`, which timers use, and `java.util`, which conditions use, stay allowed.
- **The module of the web applications allows the engine's list of query expressions.** Its tasklist
  writes filters like "my tasks" with `${currentUser()}`. So `cibseven-adapter-spring-boot-webapps`
  puts in the engine's list (`ExpressionWhitelistValidator.DEFAULT_ALLOWED_EXPRESSIONS`) where the
  application does not set the key. Adding the module is the consent. A key the application sets
  wins, also an empty list. The core does not know about the module.
- **A script in a language the list does not allow ends a new deployment.** The engine checks a
  task type when a model is deployed, but a script language only when a workflow reaches the
  script. So the adapter checks both while it parses a model, with a parse listener. In the mode
  `enforce` a new deployment with a blocked task type or script language ends, and the message
  names each element, the language or type, and the key. A model carries a script in a script task
  (inline or in `camunda:resource`), in a `camunda:script` of an execution listener, a task listener
  or an input or output parameter, and in a condition with the attribute `language`: on a sequence
  flow, on a conditional event and as the completion condition of a multi-instance activity. A model
  which is already in the engine and parsed again, for example after the engine's cache dropped it,
  cannot be changed any more. It gets a WARN which names the key and stays readable. In the mode
  `report` the listener only warns, in the mode `off` it says nothing. This follows the rule above:
  a script leaves the VanillaBP way, so it needs a word in the key, and the developer learns that at
  the first start, not when a workflow reaches the script. The tests of the Camunda 7 adapter deploy
  a model with a `javascript` script task. The fork's recipe gives the adapters of those tests the
  key with `javascript` in it, so the generated code carries it and no generated file is changed by
  hand.
- **A plugin may not change these settings.** The adapter sets them itself in every engine, so
  `CibSevenAdapterSettingsGuard` watches them, and a `ProcessEnginePlugin` which changes one ends the
  start unless `allow-plugins-to-change-adapter-settings` is `true`. This differs from decision 61 of
  the Camunda 7 adapter, which leaves a setting with a key of its own free for a plugin. Here the key
  is the way to open a setting, and a plugin which opens it without a word is exactly what the
  defaults are there to prevent. The maintainer confirmed this difference. The other settings with
  keys stay as decision 61 says.
- **The keys are checked while the engine is built**, before anything is deployed. All broken keys
  are named in one message.

**Rejected.**

- **The engine's defaults.** The engine checks no allow list by default, so every script language,
  shell and mail would run. A key only for those who want to restrict would turn the rule above
  upside down.
- **Only a WARN for a script at deployment.** The model would deploy, and the first workflow which
  reaches the script would fail in production. A script which no workflow reaches does not belong
  in the model either.
- **A sentinel which the user never sees.** The word `none` is needed on Quarkus anyway, so it is
  the same on both platforms.

**Where it is cited.**

- type javadoc of `CibSevenExpressionHardening` and of `CibSevenWebappsFilterExpressions`
- both engine holders, where the keys are applied
- `client-configuration-inventory.yml`, the comment above the supported settings
- `README.md`, section "Configuration"

