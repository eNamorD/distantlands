package distantlands.frontend

import distantlands.protocol.art.ArtCatalog

/** Each site's tint for its drawn face (game art ruling R83): the card's
  * own colouring, so the sites part from each other with art off. */
class SiteTintsSuite extends munit.FunSuite:
  test("every site in the catalog has its own tint"):
    assertEquals(ArtCatalog.sites.filter(SiteTints.of(_).isEmpty),
      Vector.empty)
    assertEquals(ArtCatalog.sites.flatMap(SiteTints.of).distinct.size,
      ArtCatalog.sites.size)
    ArtCatalog.sites.flatMap(SiteTints.of).foreach(tint =>
      assert(tint.matches("#[0-9a-f]{6}"), tint))

  test("a site the catalog does not know has none, and keeps the plain fill"):
    assertEquals(SiteTints.of("Nowhere"), None)
