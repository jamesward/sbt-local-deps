ThisBuild / scalaVersion := "3.9.0"
ThisBuild / organization := "com.example"
ThisBuild / version := "2.0.0-SNAPSHOT"

// named apart from the app's root: sbt 2 keeps every loaded build's output under this build's target, by project name
lazy val root = (project in file(".")).aggregate(core, extra).settings(name := "libs", publish / skip := true)
lazy val core = project
lazy val extra = project.dependsOn(core)
