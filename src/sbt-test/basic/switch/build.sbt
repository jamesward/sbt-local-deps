scalaVersion := "3.9.0"
name := "app"

// unreleased: only the sibling build in lib/ has it
libraryDependencies += "com.example" %% "lib" % "1.0.0" % Test
// released (Maven Central); fansi/ is listed but commented out
libraryDependencies += "com.lihaoyi" %% "fansi" % "0.5.0" % Test

def entries(cp: Classpath): Seq[String] = cp.map(_.data.toString)

val checkOn = taskKey[Unit]("lib is used from source, in Test only, with its own dependencies")
checkOn := Def.uncached {
  val test = entries((Test / internalDependencyClasspath).value)
  val compile = entries((Compile / internalDependencyClasspath).value)
  val external = entries((Test / externalDependencyClasspath).value)
  val all = allDependencies.value.map(m => s"${m.organization}:${m.name}:${m.revision}")
  assert(test.exists(_.contains("/lib/")), s"lib's project isn't on the Test classpath: $test")
  assert(compile.isEmpty, s"Compile has an internal dependency: $compile")
  assert(!all.contains("com.example:lib:1.0.0"), s"the released lib is still a dependency: $all")
  assert(external.exists(_.contains("sourcecode_3")), s"lib's own dependency (sourcecode) isn't resolved: $external")
  assert(external.exists(_.contains("fansi_3-0.5.0.jar")), s"the commented-out fansi isn't its release: $external")
}

val checkOff = taskKey[Unit]("every library is its release")
checkOff := Def.uncached {
  val all = allDependencies.value.map(m => s"${m.organization}:${m.name}:${m.revision}")
  val projects = loadedBuild.value.allProjectRefs.map(_._1.project)
  assert(all.contains("com.example:lib:1.0.0"), s"the released lib isn't a dependency: $all")
  assert(!projects.contains("local-deps") && !projects.contains("lib"), s"the siblings are still loaded: $projects")
  // (resolving it would fail: lib 1.0.0 isn't released anywhere)
}

val checkWatched = taskKey[Unit]("the file is a build source")
checkWatched := Def.uncached {
  val globs = (Global / sbt.nio.Keys.checkBuildSources / sbt.nio.Keys.fileInputs).value.map(_.toString)
  assert(globs.exists(_.endsWith(".local-deps")), s".local-deps isn't a build source: $globs")
}
