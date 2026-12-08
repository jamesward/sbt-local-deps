scalaVersion := "3.9.0"
organization := "com.lihaoyi"
name := "sourcecode"
version := "9.9.9-SNAPSHOT"
// another major than the 0.4.2 lib asks for: without its scheme relaxed, sbt's eviction check fails the update
versionScheme := Some("early-semver")
