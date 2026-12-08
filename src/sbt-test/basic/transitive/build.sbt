scalaVersion := "3.9.0"
libraryDependencies += "com.example" %% "lib" % "1.0.0"

def entries(cp: Classpath): Seq[String] = cp.map(_.data.toString)

val check = taskKey[Unit]("the local sourcecode stands in for the release lib asks for")
check := Def.uncached {
  val internal = entries((Compile / internalDependencyClasspath).value)
  val external = entries((Compile / externalDependencyClasspath).value)
  assert(internal.exists(_.contains("/sourcecode/")), s"the local sourcecode isn't on the classpath: $internal")
  assert(!external.exists(_.contains("sourcecode_3-0.4.2")), s"the released sourcecode is on the classpath: $external")
}
