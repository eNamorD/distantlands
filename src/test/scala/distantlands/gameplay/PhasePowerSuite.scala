package distantlands.gameplay

import distantlands.gameplay.cards.{AncientCitySite, DunesSite}
import distantlands.gameplay.powers.action.BrassHorseCard
import distantlands.gameplay.powers.search.ErrandBoyCard
import distantlands.gameplay.powers.setup.HallOfDebateCard
import distantlands.model.OathState.Ready
import distantlands.catalog.PrintedPower
import distantlands.gameplay.powers.legacies.TheMouthCard
import distantlands.gameplay.powers.legacies.{GoldenKeyCard,
  LegacyActionFixture, RuthlessCard}
import distantlands.gameplay.phases.{PhaseMenu, PhasePowerProcedure}
import distantlands.gameplay.powerresolver.{PhasePower, PhasePowers,
  QueuedStarts}
import distantlands.gameplay.setup.FirstGameSetupFixture._
import distantlands.gameplay.walker.{ParkedDecisionAssertions, WalkerPowers}
import distantlands.model._
import distantlands.testkit.{Look, MenuPlay, Outcomes, Table, TestCards}
import distantlands.testkit.Table.{p1, p2}
import distantlands.testkit.Unwrap.{accepted, present}
import distantlands.testkit.PhasePowerHarness

/** Synthetic WAKE, ACTION and REST powers on a faceup adviser, injected
  * through `OathRules`, drive the generic phase power path end to end.
  */
class PhasePowerSuite extends munit.FunSuite:
  import PhasePowerFixture._

  private def rules(power: PhasePower) =
    new OathRules(catalog, phasePowerCatalog = PhasePowers(Vector(power)))

  /** The parked decision, as this file rebuilds it: the same catalog and
    * phase power catalog `rules` was built with, per test's own power.
    */
  private def walkerParked(power: PhasePower) = new ParkedDecisionAssertions(
    catalog, phasePowerCatalog = PhasePowers(Vector(power)))
  private def use(power: PhasePower, state: OathState, by: PlayerId = p1) =
    rules(power).startWalker(MenuPlay.withoutMenu(state),
      ActionRef.UsePower(power.id), by,
      Vector(source))
  /** `state`'s turn put back in Wake, its uses kept: a once-per-turn power
    * that was Wake's last option ended Wake. */
  private def rewoken(state: OathState)(using munit.Location): OathState =
    Ready(Table.from(Outcomes.ready(state)).backInPhase(Phase.Wake).ready)
  /** The bandits on every site of `state`. */
  private def banditsOf(state: OathState): Map[SiteId, SiteForces] =
    Outcomes.ready(state).game.current.map.sites.map((site, board) =>
      site -> board.forces)
  /** The bandits on every site once the action boundary has refilled them:
    * the quiet table with every empty site's bandits back. */
  private val refilledBandits: Map[SiteId, SiteForces] =
    banditsOf(Ready(Table.start.banditsRefilled.ready))
  /** The power Magician's Code prints, which the test powers stand in for. */
  private def printed: PrintedPower = present(catalog.denizen(card)
    .flatMap(_.powers.find(_.id == powerId)), "Magician's Code's power")

  test("a WAKE power is usable only in Wake, once per source, and runs the " +
      "action boundary"):
    val power = TestPower(powerId, PowerTiming.Wake)
    val powers = PhasePowers(Vector(power))
    assertEquals(PhasePowerHarness.menuPowers(catalog, holding(Phase.Wake), p1,
        powers, WalkerPowers.empty),
      Vector(PhasePowerHarness.MenuPower(power, source)))
    assertEquals(PhasePowerHarness.menuPowers(catalog, holding(Phase.Act), p1,
        powers, WalkerPowers.empty), Vector.empty)

    val used = accepted(use(power, Ready(holding(Phase.Wake))))
    val ref = PowerUseRef(PowerTiming.Wake, PowerSourceRef.Card(card), powerId)
    assertEquals(banditsOf(used.state), refilledBandits)
    // It was Wake's only option, so Wake ended with it.
    walkerParked(power).assertResumed(used.state, Phase.Act, p1)
    assert(Outcomes.ready(used.state)
      .game.current.turn.usedPowers.contains(ref))
    val again = rewoken(used.state)
    assertEquals(use(power, again).left.toOption,
      Some(OathViolation.PowerAlreadyUsed(ref)))
    assertEquals(PhasePowerHarness.menuPowers(catalog, Outcomes.ready(again),
        p1, powers, WalkerPowers.empty), Vector.empty)

  test("a use is scoped to its source card: the same power stays usable " +
      "from a second card"):
    // Errand Boy stands in as a second card printed with the same power.
    val second = ErrandBoyCard.id
    val twice = catalog.copy(denizens = catalog.denizens.map(d =>
      if d.id.value == second.value then
        TestCards.denizenLike(d)(powers = d.powers :+ printed)
      else d))
    val usedFromFirst = PowerUseRef(PowerTiming.Wake, PowerSourceRef.Card(card),
      powerId)
    val state = Table.start.adviser(p1, card).adviser(p1, second)
      // The use from the first card is the fact under test; no step records one.
      .update(_.updateCurrent(_.copy(
        turn = TurnState(p1, Phase.Wake, Set(usedFromFirst)))))
      .ready
    val power = TestPower(powerId, PowerTiming.Wake)
    val secondSource = DecisionOptionRef.Denizen(second)
    assertEquals(PhasePowerProcedure.check(twice, state, p1, power, source,
      Vector.empty, QueuedStarts.unchecked),
      Left(OathViolation.PowerAlreadyUsed(usedFromFirst)))
    assertEquals(PhasePowerProcedure.check(twice, state, p1, power,
      secondSource, Vector.empty, QueuedStarts.unchecked),
      Right(PowerSourceRef.Card(second)))
    assertEquals(PhasePowerHarness.menuPowers(twice, state, p1,
      PhasePowers(Vector(power)), WalkerPowers.empty).map(_.ref),
      Vector(secondSource))

  test("an ACTION power returns its player to action selection"):
    val power = TestPower(powerId, PowerTiming.Act)
    val used = accepted(use(power, Ready(holding(Phase.Act))))
    assertEquals(banditsOf(used.state), refilledBandits)
    walkerParked(power).assertResumed(used.state, Phase.Act, p1)

  test("another player, the wrong phase and an inaccessible source are refused"):
    val power = TestPower(powerId, PowerTiming.Act)
    assertEquals(use(power, Ready(holding(Phase.Act)), p2).left.toOption,
      Some(OathViolation.WrongPlayer(p1, p2)))
    assertEquals(use(power, Ready(holding(Phase.Wake))).left.toOption, Some(OathViolation.InvalidEventOrder(
      "denizen.magicians-code is a Act power and cannot be used in the Wake phase")))
    assertEquals(rules(power).startWalker(Ready(holding(Phase.Act)),
      ActionRef.UsePower(powerId), p1, Vector(DecisionOptionRef.Denizen(DenizenId("no-such-card")))).left.toOption,
      Some(OathViolation.InvalidEventOrder(
        "denizen/no-such-card is not an accessible source of denizen.magicians-code")))

  test("a card at a site the player rules is a source, and one at an unruled " +
      "site is not"):
    val power = TestPower(powerId, PowerTiming.Act)
    // The card lies at Dunes, away from p1's pawn at Ancient City.
    val atDunes = Table.start.pawn(p1, at = AncientCitySite)
      .denizen(card, at = DunesSite)
    val powers = PhasePowers(Vector(power))
    assertEquals(PhasePowerHarness.menuPowers(catalog,
        atDunes.warbandsAt(DunesSite, p1, 1).ready, p1, powers,
        WalkerPowers.empty).map(_.ref),
      Vector(source))
    assertEquals(PhasePowerHarness.menuPowers(catalog,
      atDunes.bandits(DunesSite, 1).ready, p1, powers, WalkerPowers.empty),
      Vector.empty)

  test("a usable REST power stops the Rest auto-skip, and using the last " +
      "one finishes Rest"):
    val power = TestPower(powerId, PowerTiming.Rest)
    val rested = accepted(rules(power).startWalker(Ready(holding(Phase.Act)),
      PhaseTransitionRef.BeginRest, p1))
    walkerParked(power).assertMenuParked(rested.state, PhaseMenu.Menu.Rest, p1)
    val used = accepted(MenuPlay.picked(rules(power), rested.state, p1,
      source))
    val next = Outcomes.ready(used.state).game.current.turn
    assertNotEquals(next.activePlayer, p1)
    assertEquals(next.usedPowers, Set.empty[PowerUseRef])

  test("a decision inside a power parks as a power decision and replays"):
    val choice = "test-power-choice"
    val power = TestPower(powerId, PowerTiming.Act, player => Decide(choice,
      player, DecisionQuery.ChooseOne(Vector(
        DecisionOption.Button(DecisionOptionRef.Button("go"), "Go"),
        DecisionOption.Button(DecisionOptionRef.Button("stop"), "Stop")))))
    val parked = accepted(use(power, Ready(holding(Phase.Act))))
    walkerParked(power).assertParked(parked.state, ActionRef.UsePower(powerId),
      choice, p1)
    val done = accepted(rules(power).resolveWalker(parked.state, p1, choice,
      DecisionAnswer.ChooseOneAnswer(DecisionOptionRef.Button("go"))))
    walkerParked(power).assertResumed(done.state, Phase.Act, p1)
    assertEquals((parked.events ++ done.events)
      .foldLeft[Either[OathViolation, OathState]](Right(Ready(holding(Phase.Act))))(
        (state, event) => state.flatMap(rules(power).evolve(_, event))),
      Right(done.state))

  /** p1 holds the card and `count` faceup secrets, in `phase`. */
  private def withSecrets(phase: Phase, count: Int): ReadyGame =
    Table.start.adviser(p1, card).secrets(p1, faceUp = count)
      .turn(p1, phase).ready

  test("a costed ACTION power places its cost on its card, leaves no use " +
      "record and is limited only by the empty-card rule"):
    val power = TestPower(powerId, PowerTiming.Act, cost = Cost(secret = 1))
    val powers = PhasePowers(Vector(power))
    val funded = withSecrets(Phase.Act, 2)
    assertEquals(PhasePowerHarness.menuPowers(catalog, funded, p1, powers,
        WalkerPowers.empty)
      .map(_.ref), Vector(source))

    val used = accepted(use(power, Ready(funded)))
    val after = Outcomes.ready(used.state)
    assertEquals(Look(after).tokensOn(card), Tokens(0, 1))
    assertEquals(after.game.current.turn.usedPowers, Set.empty[PowerUseRef])
    assertEquals(PhasePowerHarness.menuPowers(catalog, after, p1, powers,
        WalkerPowers.empty),
      Vector.empty)
    assertEquals(use(power, used.state).left.toOption,
      Some(OathViolation.EconomyCardNotEmpty(card)))

  test("an unaffordable cost makes the power unusable"):
    val power = TestPower(powerId, PowerTiming.Act, cost = Cost(secret = 1))
    val broke = withSecrets(Phase.Act, 0)
    assertEquals(PhasePowerHarness.menuPowers(catalog, broke, p1,
        PhasePowers(Vector(power)), WalkerPowers.empty), Vector.empty)
    assertEquals(use(power, Ready(broke)).left.toOption, Some(OathViolation.InsufficientSecrets(1, 0)))

  test("a free ACTION power is unlimited and records no use"):
    val power = TestPower(powerId, PowerTiming.Act)
    val first = accepted(use(power, Ready(holding(Phase.Act))))
    val second = accepted(use(power, first.state))
    assertEquals(Outcomes.ready(second.state).game.current.turn.usedPowers,
      Set.empty[PowerUseRef])

  test("a costed WAKE power pays and is still once per turn"):
    val power = TestPower(powerId, PowerTiming.Wake, cost = Cost(secret = 1))
    val used = accepted(use(power, Ready(withSecrets(Phase.Wake, 2))))
    assertEquals(Look(used.state).tokensOn(card), Tokens(0, 1))
    val recorded = PowerUseRef(PowerTiming.Wake, PowerSourceRef.Card(card), powerId)
    assert(Outcomes.ready(used.state)
      .game.current.turn.usedPowers.contains(recorded))
    assertEquals(use(power, rewoken(used.state)).left.toOption,
      Some(OathViolation.PowerAlreadyUsed(recorded)))

  test("an edifice at the pawn's site is a source, on either face"):
    // Hall of Debate is printed, for this test, with the test power's power.
    val id = HallOfDebateCard.id
    val edifice = present(catalog.edifice(id), "Hall of Debate")
    val powered = catalog.copy(edifices = catalog.edifices.map(e =>
      if e.id == edifice.id then TestCards.edificeLike(e)(
        intact = e.intact.powers :+ printed,
        ruined = e.ruined.powers :+ printed) else e))
    val power = TestPower(powerId, PowerTiming.Act)
    Vector(EdificeSide.Intact, EdificeSide.Ruined).foreach { side =>
      val state = Table.start.pawn(p1, at = AncientCitySite)
        .edifice(id, side, at = AncientCitySite).ready
      assertEquals(PhasePowerHarness.menuPowers(powered, state, p1,
          PhasePowers(Vector(power)), WalkerPowers.empty).map(_.ref),
        Vector(DecisionOptionRef.Edifice(id)),
        side.toString)
    }

  test("a banner is a source only for its holder"):
    // The power the People's Favor prints on its Grand Council face.
    val bannerPower = PowerId("banner.peoples-favor.grand-council")
    val power = TestPower(bannerPower, PowerTiming.Act)
    def state(holder: Option[PlayerId])(using munit.Location) =
        Table.from(holding(Phase.Act))
      .peoplesFavor(holder, favor = 1, face = PeoplesFavorFace.GrandCouncil)
      .ready
    val powers = PhasePowers(Vector(power))
    assertEquals(PhasePowerHarness.menuPowers(catalog, state(Some(p1)), p1,
        powers, WalkerPowers.empty).map(_.ref),
      Vector(DecisionOptionRef.Banner(Banner.PeoplesFavor)))
    assertEquals(PhasePowerHarness.menuPowers(catalog, state(None), p1, powers,
        WalkerPowers.empty),
      Vector.empty)

  test("a held relic's power is usable only while the relic is faceup"):
    val relic = BrassHorseCard.id
    val relicPower = TestPower(present(catalog.relic(relic)
      .flatMap(_.powers.headOption).map(_.id), "Brass Horse's power"),
      PowerTiming.Act)
    def holdingRelic(facedown: Boolean) = Table.start
      .relic(p1, relic, facedown = facedown).turn(p1, Phase.Act).ready
    val powers = PhasePowers(Vector(relicPower))
    assert(PhasePowerHarness.menuPowers(catalog, holdingRelic(facedown = false),
      p1, powers, WalkerPowers.empty).nonEmpty)
    assertEquals(PhasePowerHarness.menuPowers(catalog,
      holdingRelic(facedown = true), p1, powers, WalkerPowers.empty),
      Vector.empty)
    assertEquals(rules(relicPower).startWalker(Ready(holdingRelic(facedown = true)),
      ActionRef.UsePower(relicPower.id), p1, Vector(DecisionOptionRef.Relic(relic))).left.toOption, Some(OathViolation.InvalidEventOrder(
        s"relic/${relic.value} is not an accessible source of relic.brass-horse")))

  private val ruthless = DecisionOptionRef.Legacy(RuthlessCard.id)

  /** p1's lineage holds Ruthless, active unless `active` is false, with 3
    * favor, in p1's Act. */
  private def holdingRuthless(active: Boolean = true)(
      using munit.Location): ReadyGame =
    Table.start.legacy(p1, RuthlessCard, active).favor(p1, 3)
      .turn(p1, Phase.Act).ready

  test("an active legacy is a source of its power for its seated holder " +
      "only (in-play powers rulings 1 and 6)"):
    val power = TestPower(RuthlessCard.power.id, PowerTiming.Act)
    def menu(ready: ReadyGame) = PhasePowerHarness.menuPowers(catalog, ready,
      p1, PhasePowers(Vector(power)), WalkerPowers.empty).map(_.ref)
    assertEquals(menu(holdingRuthless()), Vector(ruthless))
    assertEquals(menu(holdingRuthless(active = false)), Vector.empty)
    assertEquals(menu(Table.start.legacy(p2, RuthlessCard)
      .turn(p1, Phase.Act).ready), Vector.empty)
    assertEquals(menu(LegacyActionFixture.boxed(holdingRuthless(), p1)),
      Vector.empty)

  test("a legacy ACTION pays its burnt cost from its holder's board, and " +
      "its use replays (in-play powers rulings 3 and 6)"):
    val choice = "test-legacy-choice"
    val power = TestPower(RuthlessCard.power.id, PowerTiming.Act,
      player => Decide(choice, player, DecisionQuery.ChooseOne(Vector(
        DecisionOption.Button(DecisionOptionRef.Button("go"), "Go")))),
      cost = RuthlessCard.power.cost)
    val start = Ready(holdingRuthless())
    val parked = accepted(rules(power).startWalker(MenuPlay.withoutMenu(start),
      ActionRef.UsePower(power.id), p1, Vector(ruthless)))
    assertEquals(Look(Outcomes.ready(parked.state)).favor(p1), 1)
    val done = accepted(rules(power).resolveWalker(parked.state, p1, choice,
      DecisionAnswer.ChooseOneAnswer(DecisionOptionRef.Button("go"))))
    assertEquals((parked.events ++ done.events)
      .foldLeft[Either[OathViolation, OathState]](Right(start))(
        (state, event) => state.flatMap(rules(power).evolve(_, event))),
      Right(done.state))
    // The parked walk carries the legacy as its start selection; it
    // survives the wire as a legacy.
    Outcomes.assertWireRoundTrips(parked.events ++ done.events)

  test("Golden Key and The Mouth print their burnt costs (ruling 6)"):
    assertEquals(GoldenKeyCard.power.cost, Cost(favorBurnt = 1,
      secretBurnt = 1))
    assertEquals(TheMouthCard.power.cost, Cost(favorBurnt = 2))
