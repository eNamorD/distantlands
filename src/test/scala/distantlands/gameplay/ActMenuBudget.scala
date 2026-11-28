package distantlands.gameplay

import distantlands.gameplay.CampaignFixture.board
import distantlands.gameplay.cards.{AncientCitySite, BrokenPeaksSite,
  BuriedGiantSite, DeepWoodsSite, DesolateShoreSite}
import distantlands.gameplay.powers.{PhasePowerCatalog, WalkerPowerCatalog}
import distantlands.gameplay.powers.action.{SecondChanceCard, WildAlliesCard,
  WolvesCard}
import distantlands.gameplay.powers.cardplay.WildCryCard
import distantlands.gameplay.powers.search.ErrandBoyCard
import distantlands.gameplay.powers.whenplayed.AnimalHostCard
import distantlands.gameplay.setup.FirstGameSetupFixture.catalog
import distantlands.gameplay.walker.{ProcedureWalker, WalkerOutcome,
  WalkerPowers, WalkerProcedureRegistry}
import distantlands.gameplay.phases.PhaseMenu
import distantlands.model._
import distantlands.testkit.{MenuPlay, Table}

/** The Act menu's budget (walker-driven game loop design, ruling 8): on a
  * full board, reading a menu already priced takes under 50 ms, and so does
  * a whole command on a state already priced. The first pricing of a state
  * is reported with no limit. A benchmark run by hand, never by
  * `sbt test`:
  *
  * {{{./sbtw "Test/runMain distantlands.gameplay.ActMenuBudget"}}}
  *
  * Each measure is the best of five runs after three warm-up runs. It exits
  * with status 1 when a measure is over budget.
  */
object ActMenuBudget:
  private val budgetMillis = 50L
  private given munit.Location = munit.Location.empty

  private def best(body: => Any): Long =
    (1 to 3).foreach(_ => body)
    (1 to 5).map { _ =>
      val start = System.nanoTime()
      body
      (System.nanoTime() - start) / 1000000L
    }.min

  /** A faceup Beast stands at five sites, p1's own among them. p2's and
    * p3's pawns stand at two of them, each with some of p1's warbands;
    * Bandits and p1's warbands hold a third; the fourth holds nothing to
    * attack. With `allies`, p1 holds Wild Allies faceup, whose menu option
    * and site question price a Campaign from each of those sites. */
  private def beastSites(allies: Boolean): (Table, ReadyGame, PlayerId) =
    val beasts = Vector(AncientCitySite -> SecondChanceCard,
      BrokenPeaksSite -> ErrandBoyCard, BuriedGiantSite -> WolvesCard,
      DeepWoodsSite -> WildCryCard, DesolateShoreSite -> AnimalHostCard)
    val held =
      if allies then Table.start.adviser(Table.p1, WildAlliesCard)
      else Table.start
    val table = beasts.foldLeft(held)((table, beast) =>
        table.denizen(beast._2, at = beast._1))
      .warbandsAt(BrokenPeaksSite, Table.p1, 2)
      .warbandsAt(BuriedGiantSite, Table.p1, 1)
      .bandits(DeepWoodsSite, 2).warbandsAt(DeepWoodsSite, Table.p1, 3)
    (table, table.ready, Table.p1)

  /** One command as a table of three seats waits for it: the pick that ends
    * Wake, which the driver follows into Act and parks the Act menu, then
    * one read of the park for each seat. `walkerCatalog` is the catalog
    * every caller shares. It returns the state the menu is parked in. */
  def command(walkerCatalog: WalkerPowers, start: OathState, actor: PlayerId)
      : OathState =
    val phasePowers = PhasePowerCatalog.default
    val rules = new OathRules(catalog, walkerPowerCatalog = walkerCatalog,
      phasePowerCatalog = phasePowers)
    val after = MenuPlay.picked(rules, start, actor,
      PhaseMenu.Menu.Wake.endingOption).fold(
      violation => sys.error(s"End Wake must be accepted: $violation"),
      _.state)
    if !MenuPlay.parked(after).contains(PhaseMenu.Menu.Act) then
      sys.error(s"the command must park the Act menu: $after")
    (1 to 3).foreach(_ =>
      MenuPlay.bandedOptions(after, catalog, walkerCatalog, phasePowers))
    after

  private def millis(body: => Any): Long =
    val start = System.nanoTime()
    body
    (System.nanoTime() - start) / 1000000L

  /** The command at five Beast sites with Wild Allies, the dearest board:
    * cold with a catalog nothing has used, best of five after three
    * warm-up runs, then warm with one catalog that has already priced the
    * state. */
  private def commandMeasures(): (Long, Long) =
    val (table, _, actor) = beastSites(allies = true)
    val start = table.turn(actor, Phase.Wake).phaseMenuParked.state
    def fresh = WalkerPowerCatalog.default(catalog)
    (1 to 3).foreach(_ => command(fresh, start, actor))
    val cold = (1 to 5).map(_ => millis(command(fresh, start, actor))).min
    val shared = fresh
    command(shared, start, actor)
    val warm = (1 to 5).map(_ => millis(command(shared, start, actor))).min
    (cold, warm)

  def main(args: Array[String]): Unit =
    val walkerPowers = WalkerPowers.selected(
      WalkerPowerCatalog.default(catalog), Vector.empty)
    val phasePowers = PhasePowerCatalog.default
    // A rich board answers "Start" at once; a poor one cannot afford any
    // start, so every option searches all its modifier picks to the end.
    val boards = Vector(7, 0).map { supply =>
      val b = board(extras = 3, warbands = 5, supply = supply)
      (s"with $supply Supply", b.ready, b.actor)
    } ++ Vector(false, true).map { allies =>
      val (_, ready, actor) = beastSites(allies)
      (s"at five Beast sites${if allies then " with Wild Allies" else ""}",
        ready, actor)
    }
    val measures = boards.map { (label, ready, actor) =>
      val menu = TriggeredProcedureRef.ActMenu
      def tree: Operation = WalkerProcedureRegistry.build(menu, catalog,
          ready, actor, Vector.empty, phasePowers,
          walkerPowers = walkerPowers)
        .fold(violation => sys.error(s"the Act menu must build: $violation"),
          identity)
      def parked: PendingTree = ProcedureWalker.advance(ready, tree, None,
          walkerPowers) match
        case Right(WalkerOutcome.Parked(pending, _)) => pending
        case other => sys.error(s"the Act menu must park: $other")
      val park = best(parked)
      val pending = parked
      val asked = ready.updateCurrent(_.copy(
        walkerPending = Some(pending), walkerProcedure = Some(menu)))
      val read = best(ProcedureWalker.openDecisions(asked, tree, pending,
        walkerPowers))
      println(s"Act menu $label: park $park ms; reading it " +
        s"$read ms (budget $budgetMillis ms each)")
      (park, read)
    }
    val (cold, warm) = commandMeasures()
    println(s"Act menu command, three seats: cold $cold ms; warm $warm ms " +
      s"(budget $budgetMillis ms warm)")
    // The park is cold only on its first run and is reported, not judged:
    // the budget is on what a state costs once it has been priced.
    if measures.exists((_, read) => read >= budgetMillis) ||
        warm >= budgetMillis then sys.exit(1)
