package distantlands.gameplay

import distantlands.gameplay.powers.WalkerPowerCatalog
import distantlands.gameplay.powers.search.HuntingParty
import distantlands.gameplay.setup.FirstGameSetupFixture.catalog
import distantlands.gameplay.walker.WalkerPowers
import distantlands.model.Answered
import distantlands.testkit.Table
import distantlands.gameplay.powerresolver.{ContributingPower, ModifierPicks,
  TakesBurns}

/** The powers instance every caller of one catalog shares (walker menu
  * performance design, "One long-lived powers instance"). */
class WalkerPowersInstanceSuite extends munit.FunSuite:
  test("a catalog hands every caller the same automatic powers"):
    val walkerCatalog = WalkerPowerCatalog.default(catalog)
    assert(walkerCatalog.automatic eq walkerCatalog.automatic)

  test("the automatic powers are the selection with no modifier picked"):
    val walkerCatalog = WalkerPowerCatalog.default(catalog)
    assertEquals(walkerCatalog.automatic,
      WalkerPowers.selected(walkerCatalog, Vector.empty))

  test("the powers are found by id, as the map built from them finds them"):
    val powers = WalkerPowerCatalog.default(catalog).automatic
    assertEquals(powers.powerById,
      powers.powers.map(power => power.id -> power).toMap)

  test("the same answers give the same powers instance"):
    val powers = WalkerPowerCatalog.default(catalog).automatic
    val picked = Vector(Answered(
      ModifierPicks.decisionId(distantlands.model.PowerWindow
        .SearchModifierSelection),
      ModifierPlay.pick(HuntingParty.id), Table.p1))
    val first = powers.withAnswers(picked)
    assertEquals(first.modifiers, Vector(HuntingParty.id))
    assert(first eq powers.withAnswers(picked))

  test("the burn takers are the powers that take burns, in chaining order"):
    val powers = WalkerPowerCatalog.default(catalog).automatic
    val chained = powers.powers.sortBy(ContributingPower.sortKey)
      .collect { case power: TakesBurns => power }
    assert(chained.nonEmpty)
    assertEquals(powers.burnTakers, chained)
