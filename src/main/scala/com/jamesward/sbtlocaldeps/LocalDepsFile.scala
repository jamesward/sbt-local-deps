package com.jamesward.sbtlocaldeps

import java.io.File
import java.nio.charset.StandardCharsets.UTF_8
import java.nio.file.Files

/**
 * A build's `.local-deps`: the sibling builds to use from source, a directory a line, relative to the build's root or
 * absolute. A line starting with `#` is left out, so a sibling can be switched off without removing it.
 */
object LocalDepsFile:

  val Name = ".local-deps"

  /** The directories `text` lists, canonical, in order and without repeats. */
  def parse(text: String, root: File): List[File] =
    text.linesIterator.map(_.trim).filter(line => line.nonEmpty && !line.startsWith("#"))
      .map(line => (if File(line).isAbsolute then File(line) else File(root, line)).getCanonicalFile)
      .toList.distinct

  /** The directories the `.local-deps` in `root` lists; none when there's no such file. */
  def read(root: File): List[File] =
    val file = File(root, Name)
    if file.isFile then parse(Files.readString(file.toPath, UTF_8), root) else Nil

  /** Whether `dir` holds an sbt build. */
  def isBuild(dir: File): Boolean =
    File(dir, "build.sbt").isFile || File(File(dir, "project"), "build.properties").isFile
