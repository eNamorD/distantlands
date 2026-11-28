package distantlands.gameplay

import distantlands.gameplay.cards.{AncientCitySite, BrokenPeaksSite,
  BuriedGiantSite}
import distantlands.gameplay.phases.PhaseMenu
import distantlands.gameplay.powers.{PhasePowerCatalog, WalkerPowerCatalog}
import distantlands.gameplay.setup.FirstGameSetupFixture.catalog
import distantlands.gameplay.walker.WalkerPowers
import distantlands.model.{Phase, PlayerId, QueueKind, QueuedProcedure,
  ReadyGame}
import distantlands.testkit.Table
import distantlands.testkit.Table.{p1, p2, p3}

/** The memo of a menu's priced options (walker menu performance design,
  * "An offers memo"): a state is priced once, and a kept pricing is the
  * one a fresh pricing gives. */
class OffersMemoSuite extends munit.FunSuite:
  private val phasePowers = PhasePowerCatalog.default

  private def freshPowers: WalkerPowers =
    WalkerPowerCatalog.default(catalog).automatic

  /** p1's Act with `supply` Supply, each pawn at a site of its own. */
  private def actingWithSupply(supply: Int): ReadyGame =
    tableWithSupply(supply).ready

  private def tableWithSupply(supply: Int): Table = Table.start
    .pawn(p1, at = AncientCitySite.id).pawn(p2, at = BrokenPeaksSite)
    .pawn(p3, at = BuriedGiantSite).turn(p1, Phase.Act).supply(p1, supply)

  private def actOffers(ready: ReadyGame, powers: WalkerPowers,
      actor: PlayerId = p1): Vector[PhaseMenu.Offered] =
    PhaseMenu.offers(PhaseMenu.Menu.Act, catalog, ready, actor, phasePowers,
      powers)

  test("a state priced twice is kept once and gives the same options"):
    val powers = freshPowers
    val ready = actingWithSupply(7)
    val first = actOffers(ready, powers)
    val second = actOffers(ready, powers)
    assertEquals(second, first)
    assertEquals(powers.offersMemo.size, 1)

  test("a kept pricing is the pricing fresh powers give"):
    val powers = freshPowers
    val ready = actingWithSupply(7)
    actOffers(ready, powers)
    assertEquals(actOffers(ready, powers), actOffers(ready, freshPowers))

  test("a state with less Supply is priced on its own"):
    val powers = freshPowers
    val rich = actOffers(actingWithSupply(7), powers)
    val poor = actOffers(actingWithSupply(0), powers)
    assertEquals(powers.offersMemo.size, 2)
    assertEquals(poor, actOffers(actingWithSupply(0), freshPowers))
    assertNotEquals(poor, rich)

  test("another actor's menu is priced on its own"):
    val powers = freshPowers
    val ready = actingWithSupply(7)
    actOffers(ready, powers, p1)
    actOffers(ready, powers, p2)
    assertEquals(powers.offersMemo.size, 2)

  test("an equal state built again finds the kept pricing"):
    val powers = freshPowers
    actOffers(actingWithSupply(7), powers)
    actOffers(actingWithSupply(7), powers)
    assertEquals(powers.offersMemo.size, 1)

  test("a parked menu finds the pricing of the state before its park"):
    val powers = freshPowers
    val table = tableWithSupply(7)
    val parked = table.phaseMenuParked.ready
    assert(parked.game.current.walkerPending.nonEmpty)
    val before = actOffers(table.ready, powers)
    assertEquals(actOffers(parked, powers), before)
    assertEquals(powers.offersMemo.size, 1)
    assertEquals(actOffers(parked, freshPowers), before)

  test("a walk started from another entry is priced on its own"):
    val powers = freshPowers
    val ready = actingWithSupply(7)
    val entered = ready.updateCurrent(_.copy(walkerEntry = Some(
      QueuedProcedure(p2, PhaseMenu.Menu.Act.ending, Vector.empty, None,
        QueueKind.Run))))
    actOffers(ready, powers)
    actOffers(entered, powers)
    assertEquals(powers.offersMemo.size, 2)
