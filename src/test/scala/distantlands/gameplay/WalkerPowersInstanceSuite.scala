package distantlands.gameplay

import distantlands.gameplay.powers.WalkerPowerCatalog
import distantlands.gameplay.setup.FirstGameSetupFixture.catalog
import distantlands.gameplay.walker.WalkerPowers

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
