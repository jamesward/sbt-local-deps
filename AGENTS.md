# AGENTS.md

sbt-local-deps is an sbt 2 plugin: a build's `.local-deps` file lists sibling checkouts, and each library dependency
one of them publishes is used from its source instead of its release, in the same configurations. README.md is the
user's guide.

## Skills

- Follow the `zen-of-projects` Skill (extract with `./sbta extractSkillsJars` into the gitignored `.kiro/skills/`, and
  read the relevant ones before working); this file records only project-specific facts and exceptions.
- For Scala 3 and ZIO code (writing or reviewing it), follow `zen-of-scala`.
- For design, domain modeling, effects and testing strategy, follow `zen-of-james`.

## MCP

MCP server `sbta` (this build's `./sbta --mcp`, configured in `.mcp.json` and `.kiro/settings/mcp.json`, approved in
`.claude/settings.json`): use it for all sbt work: `compile`, `test` (`full` for all), `check` after editing Scala 3
sources, `glob-search` / `inspect` / `symbol-location` for symbols, `sbt-task` for any other command (`scripted`).
Its tools are deferred in Claude Code: load them with ToolSearch (search `sbta`). If it's unavailable, say so and use
`./sbta <command>`. Logs: `project/target/sbta/mcp.log`.

## Build and test

- Full validation: `./sbta "Test / compile; testFull; scripted"` (what CI runs). No Docker or paid tests; scripted
  resolves a few small artifacts from Maven Central.
- `LocalDepsFileSuite` covers the file's format. The scripted tests (`src/sbt-test/basic/`) cover the plugin in a
  real sbt: `switch` (one sibling from source in `Test` only, with its own dependencies; a `#` line left as the
  release; the file switched off and on), `modules` (one module of a multi-module sibling, for one subproject; a
  listed directory that isn't a build), `transitive` (a sibling asking for another listed sibling's release gets its
  source, at another major version, without a version conflict), `none` (no file, nothing changes).
- Scripted's shell doesn't check build sources before a command, so the tests `reload` after changing
  `.local-deps`; `switch` checks that the file is a build source (what reloads it for a client).
- The plugin publishes locally for scripted under dynver's version; on a release tag that version is a published
  one, and scripted can take the cached release from Coursier instead (as in sbt-reload: work on an untagged
  commit, or delete `~/.cache/coursier/v1/https/repo1.maven.org/maven2/com/jamesward/sbt-local-deps_sbt2_3`).

## How it works (what's not obvious from the code)

- sbt loads another build only when a project refers to it. `derivedProjects` adds a project `local-deps` (from the
  project whose base has `.local-deps`, the root) that depends on each listed build; it gets its own `name` and no
  library dependencies, because sbt 2 applies a `build.sbt`'s bare settings to every project.
- `Global / buildDependencies` is documented as modifiable when it introduces no new builds: the plugin adds each
  project's dependencies on the siblings there, so the classpaths (`internalDependencyClasspath`) and
  `projectDependencies` follow.
- Coursier doesn't read `buildDependencies`: it resolves inter-project modules from the projects' declared
  `dependsOn` (`Project.transitiveInterDependencies`). `csrInterProjectDependencies` gets the used siblings'
  `csrProject` and their own inter-project dependencies. In it, the previous value is read outside the inner
  `Def.task`: inside, `csrInterProjectDependencies.value` would refer to the key being defined (an undefined
  reference at runtime).
- Only this build's projects get project dependencies: a sibling's build doesn't have the plugin, so a project
  dependency added to it would leave its own Coursier resolution unable to find the sibling (`Not found`). A sibling
  another sibling names is reached transitively (`reached`) and added to this build's project, and every sibling's
  module is a `dependencyOverrides` entry, so the sibling's request for the release isn't an eviction conflict
  (sbt's semver check failed soness's build on zio-evals asking for zio-decisions 0.2.0).
- `allDependencies` drops the released module a sibling replaces (same organization and name, another version);
  `libraryDependencies` is left as the build declares it, because the matching reads it.
- These are sbt internals (`sbt.internal.BuildDependencies`, `csrInterProjectDependencies`); a new sbt 2 release
  can change them. The scripted tests are what catch that.

## Maintenance

`.factory/MAINTENANCE.md`, run by a scheduled routine.

## Exceptions

- sbt 2 only (plain `scripted`, not `+scripted`): the plugin relies on sbt 2's `buildDependencies` and Coursier
  inter-project resolution.
