# sbt-local-deps

[![javadocs.dev](https://www.javadocs.dev/com.jamesward/sbt-local-deps_sbt2_3/badge.svg)](https://www.javadocs.dev/com.jamesward/sbt-local-deps_sbt2_3/latest)

An sbt 2 plugin for changing a library and a project that uses it together: list the library's checkout in a
`.local-deps` file, and the project builds against its source instead of its released artifact. The build itself
keeps its ordinary `libraryDependencies`, with no flags or `dependsOn` to switch.

## Install

Add to `project/plugins.sbt`:

```scala
addSbtPlugin("com.jamesward" % "sbt-local-deps" % "<version>")
```

It enables itself on every JVM project. Add `.local-deps` to `.gitignore`: it's a developer's own setup.

## Usage

Create `.local-deps` in the build's root, one sibling build's directory a line, relative to the root or absolute.
A line starting with `#` is left out, so a sibling can be switched off without removing it:

```text
../zio-evals
#../zio-http-mcp
```

With `build.sbt` unchanged:

```scala
libraryDependencies ++= Seq(
  "com.jamesward" %% "zio-http-mcp" % "0.12.0",
  "com.jamesward" %% "zio-evals"    % "0.3.0" % Test,
)
```

`zio-evals` now comes from `../zio-evals`, in `Test` only, with that checkout's own dependencies; `zio-http-mcp` is
its release. sbt loads the sibling's build, so its tasks can run from this build too.

- **Matching:** a library dependency is replaced by the sibling project that publishes it: the same organization
  and name as the project's `projectID`. A multi-module sibling gives each module to the libraries that name it.
- **Scope:** the project dependency takes the library dependency's configurations (`% Test` stays test-only).
- **Siblings of siblings:** when a listed sibling depends on another listed one's release, this build uses the
  other's source in its place too (in the configurations of the dependency it's reached from), and the release is
  overridden throughout the graph (`dependencyOverrides`), so the versions don't conflict. The sibling's own build
  still compiles against the release.
- **Switching:** the file is a build source, so changing it reloads the build at the next command, as an edited
  `build.sbt` does (sbt 2's `onChangedBuildSource`). In the sbt shell, `reload`.
- **`localDeps`** shows what the file replaces, and what in it does nothing (a directory that isn't a build, a
  sibling no library dependency names). The same lines are logged when the build loads.

## Limits

- **sbt 2 only.** The plugin extends sbt's `buildDependencies` and Coursier's inter-project dependencies.
- **Only this build changes.** A sibling's own build (its compile and tests) keeps the releases it declares: from this
  build, a sibling depending on another listed one compiles against that one's release, and runs with its source.
- **Project names must differ across builds.** sbt 2 writes every loaded build's output under this build's
  `target/out`, by project name, so two builds with a project of the same name (two `root`s with no `name`) fail to
  load with "Overlapping output directories". Give the sibling's root project a `name`.
- **One extra project.** While the file lists a build, a project named `local-deps` (it makes sbt load the
  siblings) shows in `projects`.

## License

Apache 2.0
