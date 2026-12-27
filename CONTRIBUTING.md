# Contributing

This repository is the VanillaBP adapter for [CIB seven](https://cibseven.org), a fork of
Camunda 7. It implements the adapter SPI (service provider interface) of the
[platform integration](https://github.com/vanillabp/adapter-platform-integration). The engine runs
embedded in the application, in the application's own transaction. Business code never sees the
adapter. An application is written against
[`spi-for-java`](https://github.com/vanillabp/spi-for-java). The
[wiki](https://github.com/vanillabp/cibseven-adapter/wiki) describes everything this adapter does for
its users.

Most of the code here is not written but made from the
[Camunda 7 adapter](https://github.com/vanillabp/camunda7-adapter), see
[Following the Camunda 7 adapter](#following-the-camunda-7-adapter). Read that section before you
change a line which came from there.

Where the rules are: [`README.md`](./README.md) explains how the adapter works, module by module
and behaviour by behaviour. Read it first. [`AGENTS.md`](./AGENTS.md) says how work is done here,
in the form an agent reads. [`DECISIONS.md`](./DECISIONS.md) holds the decisions several places
rely on. It is the only thing the code may cite.

## Getting started

Start from the [development workspace](https://github.com/vanillabp/development-workspace). Clone it
with `git clone --recurse-submodules`. This repository builds on `spi-for-java` and
`adapter-platform-integration`, and the workspace holds all three side by side. The [README of the
workspace](https://github.com/vanillabp/development-workspace#readme) says how to build them in
order without published snapshots, and how to open a pull request, with or without the right to push
here. It also shows how a coding agent can take a bug off your hands. The rest of this file is about
this repository.

## Building and testing

You need a JDK 21 or newer, and Maven. There is no Maven wrapper. The workflows build with the JDK
named in `.github/workflows`, currently 25. Use that one if you want to see what the pipeline sees.
The class files stay at Java 21 either way, because the property `version.java` in the root
`pom.xml` says so. Two repositories come first, in this order: `spi-for-java`, then
`adapter-platform-integration`. Build and install them in the workspace, see [Getting
started](#getting-started), or read their [published snapshots](#snapshots).
Then, here:

```bash
mvn spotless:apply
mvn install
```

Run `install`, not `install verify`. `install` already runs every phase of `verify`. Naming both
runs two lifecycles per module and reports every compiler warning twice.

Nothing in this repository needs Docker. The CIB seven engine runs embedded, on an in-memory
database. One module needs a login, see [Snapshots](#snapshots). A full run is cheap compared to
the other adapters. That is also why both platforms test the documented features against a real
engine and not against a test double: Spring Boot in `integration-tests`, Quarkus in
`quarkus/integration-tests`. A correct core does not prove
that the glue code of a platform ever calls it.

Two tools read the javadoc, and each one sees a part the other misses. The compiler checks every
class for a broken reference or broken HTML, the package private ones included. The javadoc plugin
checks what the published documentation shows, so it looks at protected and public only. One thing
below protected is shown as well: the fields a serializable class writes into its serialized form.
That is why a private field of an exception needs a comment too.

A missing comment breaks the build. Everything this repository publishes has one now, and the
plugin fails on a warning so that it stays that way. Write the sentence instead of switching the
check off. Write the sentence a reader needs: somebody who wires this repository into an
application reads it, and `@return the value` tells them nothing. A module which publishes nothing
sets `maven.javadoc.skip`, so a test module never needs comments.

The javadoc plugin cannot see an accessor which Lombok generates. The plugin reads the source, and
Lombok writes bytecode. So a published comment names a property in words and does not link a getter
which is not in the file. A published class which gets its constructor from Lombok writes that
constructor out. Otherwise the documentation shows a constructor without parameters, which does not
exist.

Neither tool sees two javadoc blocks in a row. Javadoc keeps the last block before an element and
drops the earlier ones without a word. So a comment somebody wrote and kept up to date appears
nowhere.
[`check-orphaned-javadoc.sh`](https://github.com/vanillabp/maven-release-parent#shared-build-files)
finds this case. A block it reports describes something, usually the element next to it. Move it
back there instead of deleting it.

The build also measures itself. `test-coverage-report/coverage-gate` is the last module of the
reactor. It fails below 85 percent of covered instructions per platform, while the rule is 90. See
[Test coverage](./README.md#test-coverage) for what the gate prints and why the threshold is not
the target.

## Snapshots

If you clone only this repository, Maven takes `spi-for-java` and `adapter-platform-integration`
from the snapshot repository of Maven Central, `https://central.sonatype.com/repository/maven-snapshots/`.
The parent POM `io.vanillabp:release-parent` names that repository, and reading it needs no login.
Every push to `main` of this repository publishes its snapshots there, too.

The modules `migration-tests` and `quarkus/migration-tests` run the Camunda 7 adapter next to this
one. Its snapshots, `io.vanillabp:camunda7-adapter-*`, are in the same snapshot repository, so
these modules need no login either (decision 8 in the repository's DECISIONS.md).

The workflows publish the same snapshots to GitHub Packages of this repository as well, with the
profile `publish-snapshots` of the root POM, and only where the Actions variable `VANILLABP_PUBLISH`
is `true`. The vanillabp organization sets it, a fork does not have it. Once the organization sets
the Actions variable `VANILLABP_SNAPSHOTS_FROM` to `github-packages`, the workflows also read the
snapshots of the other VanillaBP repositories from there, so the rate limit of Maven Central does
not stop them. `.github/maven/settings.xml` says how, and every Maven call of a workflow names it.
On your own machine nothing changes.

## What a POM hands an application

A tool which only compiles our source belongs in scope `provided`. Write the scope at the
declaration in the module which uses the tool. Lombok is such a tool, and so is an annotation
processor. An application asked for a workflow engine. Every jar it did not ask for is one more
thing to ship, and one more thing to answer a CVE (security vulnerability) report about.

`<optional>true</optional>` in a `dependencyManagement` does not help. Maven copies the managed
version, scope and exclusions into a dependency, but not the optional flag. So the POM we publish
says nothing at all about that dependency. Lombok reached the runtime classpath of
every application that way, here and in the platform.

## How we write

Most people who read this repository read English as a second language, and so does the maintainer.
Long sentences, rare words and stacked nouns slow them down. Write so that nobody has to read a
sentence twice.

Short main sentences, one thought each. One subordinate clause is enough. Active voice. The common
word instead of the rare one: `use` instead of `leverage`, `about` instead of `regarding`, `so`
instead of `consequently`, `has` instead of `possesses`. A technical term stays a technical term, but say what it means the first
time it turns up, and write an abbreviation out once. If a sentence trips you up when you read it
aloud, rewrite it.

This holds for every English text here, the javadoc and comments in the main code and in the
tests, the commit message and the pull request included, and for the [wiki](https://github.com/vanillabp/cibseven-adapter/wiki)
as well. The section `How we write` in [`AGENTS.md`](./AGENTS.md) shows a few sentences before and
after. Nothing a program reads is renamed for the sake of language: type and method names,
configuration keys and artifact coordinates stay as they are, because code in other repositories
points at them.

## Following the Camunda 7 adapter

The code of this repository is made from the Camunda 7 adapter (decision 2 in the repository's
DECISIONS.md). Two branches carry it:

- `generated` holds only what `bin/sync-from-camunda7.sh` writes for one commit of the Camunda 7
  adapter. Nobody commits to it by hand. Each of its commits is called
  `generated from C7 <full sha>`, so its log says which Camunda 7 commit `main` is made from.
- `main` merges `generated`. Everything this repository does differently is an ordinary commit on
  `main`: the fixes where CIB seven behaves differently, the tests for them, the two migration
  modules, the parent POM, the documentation and the workflows.

### Running a sync

The workflow `sync-from-camunda7.yaml` runs steps 1 and 2 every night against `main` of the Camunda
7 adapter, and on demand with any commit or tag. When the result changed, it pushes `generated` and
opens a pull request from `generated` into `main`. Steps 3 to 6 are then work on that pull request.
By hand it goes like this:

1. Check out `main` of this repository, clean, and run the script with the Camunda 7 commit or tag:

   ```bash
   bin/sync-from-camunda7.sh <tag or sha>
   ```

   It clones the Camunda 7 adapter, runs the recipe `rewrite/vanillabp-cibseven.yml` and commits the
   result to `generated`. It takes a few minutes. Set `MAVEN_ARGS=-Dmaven.repo.local=<somewhere>` to
   keep the run out of your own local repository, and `C7_REPOSITORY=<path or URL>` to make the code
   from another clone. The same commit gives the same tree, so a second run commits nothing.

2. Push `generated`, then open a branch from `main` and merge `generated` into it:

   ```bash
   git push origin generated
   git switch -c sync/<tag> main
   git merge generated
   ```

   A conflict appears only where `main` changed a line which Camunda 7 changed, too. Keep what
   `main` does differently, and take the rest from Camunda 7.

3. Read the diff of the Camunda 7 adapter since the last sync. The recipe renames names, but it
   cannot see behaviour. Look for these kinds of places, and fix each one you find on the branch, as
   a commit with a test which fails without it:

   ```bash
   git -C <camunda7 clone> diff <old sha>..<new sha> -- '*.java' '*.yaml' '*.properties' \
     | grep -nE '^\+.*(camunda\.bpm|"/camunda|camunda-admin|org/camunda|org\.camunda\.[a-z]+\.[A-Za-z.]*"|xstream|ADAPTER_TYPE \+ ":"|Camunda'"'"'s|configuration\.set)'
   ```

   - a Camunda name in a string which CIB seven changed: a class name, a resource under
     `org/camunda/`, a jar name. CIB seven kept `camunda.bpm.*`, `/camunda`, `camunda-admin` and
     the `camunda:` namespace, so those stay;
   - a plugin or library which is built against Camunda's packages, such as `camunda-xstream`. It
     does not run on CIB seven, so it must not be the example in a message. The recipe already puts
     SPIN in its place in the known sentences. A new wording may need a new rule there, which is
     better than a fix on `main`;
   - a new use of the deployment source, which carries the adapter type (decision 7 in the
     repository's DECISIONS.md);
   - a new engine setting, or a new engine component with tables of its own. CIB seven changed the
     default of `modelerEnabled` (decision 5 in the repository's DECISIONS.md), and it may add more.
4. Read the new entries of the
   [decision log of the Camunda 7 adapter](https://github.com/vanillabp/camunda7-adapter/blob/main/DECISIONS.md).
   Each of them holds here (decision 1 in the repository's DECISIONS.md). Where CIB seven needs
   something else, add an entry here.
5. Build with `mvn install` and compare the test counts with the build of the Camunda 7 adapter at
   the same commit. The same tests must exist and pass, plus the ones of this repository.
6. Open the pull request, or finish the one the workflow opened. Its title names the Camunda 7
   commit. Merge it with a merge commit, not a squash: `generated` has to stay an ancestor of
   `main`, or the next merge conflicts everywhere.

Read CIB seven's release notes as well when its version changes. A new minor can rename things
the recipe has to know. CIB seven 3.0, for instance, dropped its copy of the expression language
API and the suffixes `-7` and `-4` of its Spring artifacts, so the recipe got rules for them.

### Changing the recipe

The recipe `rewrite/vanillabp-cibseven.yml` lives on `main`, and the script copies it into
`generated` as it used it. Two blocks between marker lines are written by
`bin/write-type-renames.sh`, so do not edit them by hand: the type renames, and the rules that put
back the imports of nested types which `ChangePackage` drops in the tests. After a change to the recipe, run a sync of
the same Camunda 7 commit and check that the diff of `generated` shows only what you meant.

## What is asked before the code is written

Where a change would make an entry of [`DECISIONS.md`](./DECISIONS.md) untrue, ask before you write
it and wait for the answer. An entry is never edited away: it stays, marked as superseded and
naming its successor, and the new decision takes the next free number.

The second question is the SPI. The platform integration publishes what this adapter implements,
and three other adapters implement it as well. So a change to the SPI is discussed there, and not
worked around here. An adapter may refuse what its BPMS cannot do, with a message which names the
adapter. That is not the same as bending the contract.

## Opening a pull request

Work on a branch of your own and keep one subject per pull request. The description says what
changed and why. It may cite an issue or a conversation, because it records a moment in time. The
code does not.

Check the numbers your branch hands out before you open it. Another branch may have taken the
decision number you used while you were writing, and once a pull request is merged a
`see decision 7` in a Java file can no longer be corrected on GitHub:

```bash
script=$(curl -fsSL https://raw.githubusercontent.com/vanillabp/maven-release-parent/main/.github/scripts/check-decision-numbers.sh) && bash -c "$script"
```

All VanillaBP repositories share this script. It lives in
[maven-release-parent](https://github.com/vanillabp/maven-release-parent#shared-build-files). The
other check scripts run with the same command and their own name.

After you corrected a number,
[`check-decision-citations.sh`](https://github.com/vanillabp/maven-release-parent#shared-build-files)
says whether every citation of a decision still points at an entry of `DECISIONS.md`. The *Checks*
workflow runs it on every pull request.

The *Build and publish snapshots* workflow builds and tests every pull request. It publishes nothing
from a branch. A red check is a finding about your change. When the build fails, the workflow
uploads the log as a test report. Read it and fix what it says. Do not push again just to see
whether the error goes away.

After the merge, the same workflow builds `main` again. When that build is red,
`main-build-issue.yaml` opens an issue with the label `main-build`, the link to the run and the
commit. A red night against the platform snapshot within 24 hours goes into the same issue, and
so does every further red push while it is open. A green run comments on it. vanillabp/ops closes
the issue once the newest run which it links to is green.

If this is your first pull request in the repository, a maintainer approves the first run of the
workflows. A pull request from a fork builds and tests like any other. It cannot publish
anything, because GitHub gives it no secrets of this repository. [What the build of a pull request can
do](https://github.com/vanillabp/development-workspace#what-the-build-of-a-pull-request-can-do) says
more.

`publish` is the build of that workflow. `orphaned-javadoc-check` and `decision-citation-check`
are the *Checks* workflow, which runs the scripts named above. Wait for all three before a merge.

## License

VanillaBP is published under the [Apache License, Version 2.0](./LICENSE), and by contributing you
agree that your contribution is licensed the same way. [`NOTICE`](./NOTICE) names who holds the
copyright.
