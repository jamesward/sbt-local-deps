scalaVersion := "3.9.0"
organization := "com.example"
name := "lib"
version := "1.1.0-SNAPSHOT"
// a release of another listed sibling: from source, that sibling replaces it
libraryDependencies += "com.lihaoyi" %% "sourcecode" % "0.4.2"
