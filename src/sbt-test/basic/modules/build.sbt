ThisBuild / scalaVersion := "3.9.0"

lazy val root = (project in file(".")).aggregate(web)

// web uses one module of a multi-module sibling; the sibling's other module isn't pulled in
lazy val web = project.settings(libraryDependencies += "com.example" %% "core" % "1.0.0")

def entries(cp: Classpath): Seq[String] = cp.map(_.data.toString)

val check = taskKey[Unit]("only web, and only core")
check := Def.uncached {
  val web = entries((LocalProject("web") / Compile / internalDependencyClasspath).value)
  val root = entries((LocalProject("root") / Compile / internalDependencyClasspath).value)
  assert(web.exists(_.contains("/core/")), s"core isn't on web's classpath: $web")
  assert(!web.exists(_.contains("/extra/")), s"extra is on web's classpath: $web")
  assert(root.isEmpty, s"root has an internal dependency: $root")
}
