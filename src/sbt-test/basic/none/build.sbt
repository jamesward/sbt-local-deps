scalaVersion := "3.9.0"
libraryDependencies += "com.lihaoyi" %% "sourcecode" % "0.4.2"

val check = taskKey[Unit]("without .local-deps nothing changes")
check := Def.uncached {
  val projects = loadedBuild.value.allProjectRefs.map(_._1.project)
  assert(projects.size == 1, s"more projects than the build's: $projects")
  assert(allDependencies.value.exists(m => m.name == "sourcecode" && m.revision == "0.4.2"))
  assert((Compile / internalDependencyClasspath).value.isEmpty)
}
