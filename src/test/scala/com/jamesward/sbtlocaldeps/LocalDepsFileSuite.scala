package com.jamesward.sbtlocaldeps

import java.io.File

class LocalDepsFileSuite extends munit.FunSuite:

  private val root = File("/work/app")

  test("a directory a line, relative to the build's root or absolute; # lines and blank lines left out") {
    val text =
      """../zio-evals
        |#../zio-http-mcp
        |
        |  /opt/zio-acp  
        |# a comment
        |""".stripMargin
    assertEquals(LocalDepsFile.parse(text, root).map(_.getPath), List("/work/zio-evals", "/opt/zio-acp"))
  }

  test("the same directory listed twice is used once") {
    assertEquals(LocalDepsFile.parse("../lib\n../app/../lib\n", root).map(_.getPath), List("/work/lib"))
  }

  test("no file, nothing listed") {
    assertEquals(LocalDepsFile.read(File("/nonexistent-build")), Nil)
  }
