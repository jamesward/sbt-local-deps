package com.jamesward.sbtlocaldeps

import sbt.*
import sbt.Keys.*
import sbt.internal.BuildDependencies
import sbt.nio.Keys.{checkBuildSources, fileInputs}
import sbt.nio.file.syntax.*

/**
 * Sibling builds used from source instead of their released artifacts, as the build's `.local-deps` lists them
 * ([[LocalDepsFile]]). Each library dependency that a listed build publishes (the same organization and name as one
 * of its projects' `projectID`) becomes a dependency on that project, in the library dependency's configurations
 * (`% Test` stays test-only), and the released artifact is left out. The file is a build source: editing it reloads
 * the build.
 *
 * How: sbt loads another build only when a project refers to it, so a project of this build (`local-deps`, derived
 * from the root) depends on each listed build. `buildDependencies`, which sbt documents as modifiable as long as it
 * introduces no new builds, gets the project dependencies, and Coursier, which resolves projects from their declared
 * dependencies, gets the siblings' projects (`csrInterProjectDependencies`).
 */
object LocalDepsPlugin extends AutoPlugin:

  override def trigger = allRequirements
  override def requires = plugins.JvmPlugin

  object autoImport:
    val localDeps = taskKey[Unit]("Shows what .local-deps replaces: each sibling build and the library dependencies it stands in for")

  import autoImport.*

  /** The derived project that makes sbt load the siblings. */
  val ProjectId = "local-deps"

  private val Log = "local-deps"

  /** A listed sibling build's project, and what it publishes as. */
  final case class Sibling(ref: ProjectRef, id: ModuleID)

  // sbt's references are case classes: compared as such
  private given CanEqual[ProjectRef, ProjectRef] = CanEqual.derived
  private given CanEqual[java.net.URI, java.net.URI] = CanEqual.derived

  private def same(a: ModuleID, b: ModuleID): Boolean = a.organization == b.organization && a.name == b.name

  private def coordinates(m: ModuleID): String = s"${m.organization}:${m.name}"

  /** The build's projects (every loaded build's), but the derived one. */
  private def projects(build: sbt.internal.LoadedBuild): Seq[ProjectRef] =
    build.allProjectRefs.map(_._1).filter(_.project != ProjectId)

  /** The listed directories that hold a build. */
  private def builds(root: File): List[File] = LocalDepsFile.read(root).filter(LocalDepsFile.isBuild)

  override def derivedProjects(proj: ProjectDefinition[?]): Seq[Project] =
    val siblings = builds(proj.base)
    if siblings.isEmpty || proj.id == ProjectId then Nil
    else
      Seq(Project(ProjectId, proj.base / "target" / ProjectId)
        .dependsOn(siblings.map(dir => RootProject(dir): ClasspathDep[ProjectReference])*)
        // its own name: sbt 2 applies a build.sbt's bare settings (`name := …`) to every project, and the name is the
        // project's output directory
        // and none of its library dependencies: it only refers to the siblings
        .settings(name := ProjectId, libraryDependencies := Nil, publish / skip := true))

  /** The listed builds' projects, with what each publishes as. */
  private val siblings: Def.Initialize[Seq[Sibling]] = Def.settingDyn:
    val root = (LocalRootProject / baseDirectory).value
    val uris = builds(root).map(_.toURI).toSet
    val refs = loadedBuild.value.allProjectRefs.map(_._1).filter(ref => uris(ref.build))
    Def.setting(refs.zip(projectID.all(ScopeFilter(inProjects(refs*))).value).map(Sibling.apply))

  /**
   * The siblings `ref`'s library dependencies name, and the siblings those name in turn, each with the configurations
   * of the library dependency of `ref`'s it's reached from.
   */
  private def reached(ref: ProjectRef, libraries: Map[ProjectRef, Seq[ModuleID]], sib: Seq[Sibling])
      : Seq[(Sibling, Option[String])] =
    def named(from: ProjectRef): Seq[(Sibling, ModuleID)] =
      libraries.getOrElse(from, Nil).flatMap(l => sib.collect { case s if s.ref != from && same(l, s.id) => s -> l })
    @annotation.tailrec
    def closure(frontier: Seq[Sibling], seen: Set[ProjectRef]): Set[ProjectRef] =
      val next = frontier.flatMap(s => named(s.ref).map(_._1)).filterNot(s => seen(s.ref))
      if next.isEmpty then seen else closure(next, seen ++ next.map(_.ref))
    named(ref).flatMap: (direct, library) =>
      closure(Seq(direct), Set(direct.ref)).toSeq.filter(_ != ref).flatMap(r => sib.find(_.ref == r)).map(_ -> library.configurations)
    .distinctBy(_._1.ref)

  /** What the file replaces, a line each, and what in it does nothing. */
  private val report: Def.Initialize[Seq[String]] = Def.settingDyn:
    val root = (LocalRootProject / baseDirectory).value
    val listed = LocalDepsFile.read(root)
    val all = projects(loadedBuild.value)
    Def.setting:
      val sib = siblings.value
      val libraries = all.zip(libraryDependencies.all(ScopeFilter(inProjects(all*))).value)
      val notBuilds = listed.filterNot(LocalDepsFile.isBuild).map(d => s"$Log: $d is not an sbt build; left out")
      val rootBuild = loadedBuild.value.root
      val byRef = libraries.toMap
      val reachedBy = libraries.collect { case (ref, _) if ref.build == rootBuild => ref -> reached(ref, byRef, sib).map(_._1.ref) }
      val replaced = sib.flatMap: s =>
        val by = reachedBy.collect { case (ref, refs) if refs.contains(s.ref) => ref.project }
        Option.when(by.nonEmpty)(s -> s"$Log: ${coordinates(s.id)} from ${s.ref.build} (project ${s.ref.project}) for ${by.mkString(", ")}")
      val usedBuilds = replaced.map(_._1.ref.build).toSet
      val unused = builds(root).filterNot(dir => usedBuilds(dir.toURI))
        .map(d => s"$Log: $d is listed, but no library dependency names what it publishes")
      notBuilds ++ replaced.map(_._2) ++ unused

  private val reportKey = settingKey[Seq[String]]("what .local-deps replaces").withRank(KeyRanks.Invisible)

  override def globalSettings: Seq[Setting[?]] = Seq(
    // the file is a build source: a change to it reloads the build
    checkBuildSources / fileInputs += (LocalRootProject / baseDirectory).value.toGlob / LocalDepsFile.Name,
    // each library dependency of this build's projects that a sibling publishes becomes a dependency on that sibling's
    // project, in its configurations, and so do the siblings that one names (its own build stays as it is)
    buildDependencies := Def.settingDyn {
      val before = buildDependencies.value
      val sib = siblings.value
      val all = projects(loadedBuild.value)
      val root = loadedBuild.value.root
      Def.setting:
        val libraries = all.zip(libraryDependencies.all(ScopeFilter(inProjects(all*))).value).toMap
        all.filter(_.build == root).foldLeft(before) { (deps, ref) =>
          val added = reached(ref, libraries, sib).map((s, configurations) =>
            ClasspathDep.ResolvedClasspathDependency(s.ref, configurations): ClasspathDep[ProjectRef])
          if added.isEmpty then deps else deps.addClasspath(ref, added*)
        }
    }.value,
    reportKey := report.value,
    onLoad := onLoad.value.andThen: state =>
      Project.extract(state).getOpt(Global / reportKey).toList.flatten.foreach(state.log.info(_))
      state,
  )

  override def projectSettings: Seq[Setting[?]] = Seq(
    // Coursier resolves inter-project modules from the projects' declared dependencies: the siblings' are added
    csrInterProjectDependencies := Def.uncached(Def.taskDyn {
      val before = csrInterProjectDependencies.value
      val filter = ScopeFilter(inProjects(siblings.value.map(_.ref)*))
      Def.task((before ++ csrProject.all(filter).value ++ csrInterProjectDependencies.all(filter).value.flatten).distinct)
    }.value),
    // a sibling's module is its local version wherever it's in the graph (a sibling asks for another's release)
    dependencyOverrides ++= siblings.value.map(_.id),
    // the released artifact a sibling replaces is left out; the sibling's project (`projectDependencies`) stays
    allDependencies := Def.uncached:
      val sib = siblings.value.map(_.id)
      allDependencies.value.filterNot(m => sib.exists(s => same(m, s) && m.revision != s.revision)),
    localDeps := Def.uncached:
      val lines = (Global / reportKey).value
      if lines.isEmpty then streams.value.log.info(s"$Log: no ${LocalDepsFile.Name}, or nothing in it: every library is its release")
      else lines.foreach(streams.value.log.info(_)),
    localDeps / aggregate := false,
  )
