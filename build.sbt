sbtPlugin := true
enablePlugins(SbtPlugin)

organization := "com.jamesward"
name := "sbt-local-deps"
homepage     := Some(uri("https://github.com/jamesward/sbt-local-deps"))
licenses     := List("Apache-2.0" -> uri("https://www.apache.org/licenses/LICENSE-2.0"))

developers := List(
  Developer(
    "jamesward",
    "James Ward",
    "james@jamesward.com",
    uri("https://jamesward.com")
  )
)

versionScheme := Some("semver-spec")

javacOptions ++= Seq("-source", "17", "-target", "17")
scalacOptions ++= Seq(
  "-release", "17",
  "-language:strictEquality",
  "-deprecation",
  "-Werror",
)

libraryDependencies += "org.scalameta" %% "munit" % "1.3.6" % Test

scriptedLaunchOpts ++= Seq(
  s"-Dplugin.version=${version.value}",
)
scriptedBufferLog := false

// SkillsJars: extract agent Skills with `./sbta extractSkillsJars`
skillsJarsOutputDir := Some(file(".kiro/skills"))

libraryDependencies += "com.jamesward" % "skills" % "0.0.32" % Skills
