package distantlands.gameplay.phases

import distantlands.model.ActionRef
import distantlands.protocol.reference.ReferenceAid

/** Every action the Act menu offers has reference text for its `?`
  * (player aid design, "Testing"), so an action added later without it
  * fails the build. Place on banner is a power printed on the banner, and
  * has none. */
class ActOffersReferenceSuite extends munit.FunSuite:
  private val offered = ActOffers.all.map(_.ref.key)

  test("every major and minor action has reference text, except Place " +
      "on banner"):
    assertEquals(offered.filterNot(_ == ActionRef.PlaceBannerResource.key)
      .filterNot(ReferenceAid.actions.contains), Vector.empty)
    assert(!ReferenceAid.actions.contains(ActionRef.PlaceBannerResource.key))

  test("the aid names only options the Act menu offers"):
    assertEquals(ReferenceAid.actions.keySet -- offered.toSet, Set.empty)
