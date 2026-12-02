package distantlands.frontend

import distantlands.frontend.Dom.{all, firstMatch}
import distantlands.frontend.TestSites.*
import org.scalajs.dom

/** The site box, which carries its own numbers in its corners the way a
  * printed Oath site does, read through the row the mat draws it in. Runs
  * under jsdom (`Test / jsEnv` in `build.sbt`).
  */
class SiteFaceSuite extends munit.FunSuite:
  /** `site`'s row on the mat, where the world draws the Provinces' second
    * site, with no pawns and nothing to choose. */
  private def rowOf(site: GameSite): dom.Element =
    SiteRow.render(TestProjections.actingProjection(), site, 1, 1,
      MatLayout.Mat, BoardOptions.none, SitePowerLinks.none)

  private def glyphs(node: dom.Element, selector: String): Vector[String] =
    all(node, s"$selector .token-glyph").map(_.getAttribute("aria-label"))

  /** The box classes of a row's cards, less the class every placed box
    * carries (`SiteRowSuite` covers where each stands). */
  private def boxClasses(row: dom.Element): Vector[String] =
    all(row, ".card-face").map(_.getAttribute("class").split(" ")
      .filterNot(_ == "mat-slot").mkString(" "))

  private def denizen(id: String, name: String, suit: String): GameSiteCard =
    GameSiteCard(id, name, Some(CardDetails(id, "denizen", name,
      suit = Some(suit), orientation = Some("face-up"))))

  /** Deep Woods holds two denizens in three slots; a test that depends on
    * its loose tokens, defense or powers sets them.
    */
  private val woods = quietSite("site:woods", "Deep Woods")
    .withLooseTokens(favor = 2, secrets = 1).withDenizenCapacity(3)
    .withDenizens(denizen("denizen:fox", "Fox", "beast"),
      denizen("denizen:owl", "Owl", "arcane"))
    .withDefense(2)
    .copy(powers = Vector(SitePower("coast", "Coast",
      Some("Travel along the Coast route."))))

  /** Salt Flats holds one denizen and two facedown relics, no loose tokens;
    * a test that depends on its defense or Recover difficulty sets them.
    */
  private val saltFlats = quietSite("site:salt-flats", "Salt Flats")
    .withDenizenCapacity(1).withRelicCapacity(2)
    .withDenizens(denizen("denizen:dune", "Dune", "nomad"))
    .withRelics(facedown = 2)
    .copy(recoverDifficulty = Some(4))

  test("a site's denizens and relics share one row, with no headings"):
    // One denizen and two facedown relics make three boxes in the row.
    val node = rowOf(saltFlats.copy(denizenCapacity = 1,
      relicCapacity = 2))
    val row = firstMatch(node, ".site-cards")
      .getOrElse(fail("no site card row"))
    assertEquals(all(row, ".card-face").size, 3)
    assertEquals(all(node, ".site-denizens"), Vector.empty)
    assertEquals(all(node, ".site-relics"), Vector.empty)
    val cards = firstMatch(node, ".site-details")
      .getOrElse(fail("no site details"))
    assert(!cards.textContent.contains("Denizens"), cards.textContent)
    assert(!cards.textContent.contains("Relics"), cards.textContent)
    assert(!cards.textContent.contains("None"), cards.textContent)

  test("empty denizen slots fill the row up to capacity, ahead of the relics"):
    val row = firstMatch(rowOf(woods.copy(
      denizenCapacity = 2, relicCapacity = 1,
      denizens = Vector(denizen("denizen:fox", "Fox", "beast")),
      relics = GameSiteRelics(Vector(TestSites.hiddenRelic)))), ".site-cards")
      .getOrElse(fail("no site card row"))
    assertEquals(boxClasses(row), Vector(
      "card-face card-face-denizen",
      "card-face card-face-denizen card-slot-empty",
      "card-face card-face-relic card-face-down"))

  /** A slot a site owns is drawn whether or not a card sits in it, so the row
    * reads as the site's capacity rather than as its current contents.
    */
  /** A relic's back is what the card prints on that side. */
  test("an unknown relic's back letter is marked printed"):
    val back = ServerUiSupport.facedownCard("relic")
    assertEquals(all(back, ".card-back-letter").map(_.getAttribute("class")),
      Vector("card-back-letter printed"))

  test("an empty relic slot is drawn like an empty denizen slot"):
    val row = firstMatch(rowOf(woods.copy(
      denizenCapacity = 1, relicCapacity = 2, denizens = Vector.empty,
      relics = GameSiteRelics())), ".site-cards")
      .getOrElse(fail("no site card row"))
    assertEquals(boxClasses(row), Vector(
      "card-face card-face-denizen card-slot-empty",
      "card-face card-face-relic card-slot-empty",
      "card-face card-face-relic card-slot-empty"))
    assertEquals(all(row, ".card-face").map(_.getAttribute("aria-label")),
      Vector("Empty denizen slot", "Empty relic slot", "Empty relic slot"))

  test("a relic in a slot leaves the rest of the relic slots drawn"):
    // One denizen, then two relic slots that no relic card has been put in.
    val row = firstMatch(rowOf(saltFlats.copy(
      denizenCapacity = 1, relicCapacity = 2)), ".site-cards")
      .getOrElse(fail("no site card row"))
    assertEquals(boxClasses(row), Vector(
      "card-face card-face-denizen",
      "card-face card-face-relic card-face-down",
      "card-face card-face-relic card-face-down"))

  /** The letter badge repeated the first character of the name beside it. */
  test("a site's name carries no letter badge"):
    val site = rowOf(woods.copy(label = "Deep Woods"))
    assertEquals(all(site, ".site-visual"), Vector.empty)
    assertEquals(firstMatch(site, ".site-name").map(_.textContent),
      Some("Deep Woods"))

  /** The token cell is always present: its corner caps the tokens' size
    * (game art ruling R74), whether or not the site holds anything. */
  test("a site keeps its token cell even when it holds nothing"):
    val site = rowOf(woods.copy(looseFavor = 0, looseSecrets = 0))
    assertEquals(all(site, ".site-tokens").size, 1)
    assertEquals(firstMatch(site, ".site-tokens").map(_.textContent),
      Some(""))

  test("loose favor and secrets sit in the site's upper left as glyphs"):
    val site = rowOf(woods.copy(label = "Deep Woods",
      looseFavor = 2, looseSecrets = 1))
    assertEquals(glyphs(site, ".site-tokens"), Vector("favor", "secret"))
    assertEquals(all(site, ".site-tokens .site-token-count")
      .map(_.textContent), Vector("2", "1"))
    assertEquals(firstMatch(site, ".site-name").map(_.textContent),
      Some("Deep Woods"))

  test("a token the site does not hold is not drawn at all"):
    val site = rowOf(
      woods.copy(looseFavor = 0, looseSecrets = 3))
    assertEquals(glyphs(site, ".site-tokens"), Vector("secret"))
    assertEquals(all(site, ".site-tokens .site-token-count")
      .map(_.textContent), Vector("3"))

  test("defense is a die in the upper right, drawn once per point"):
    val site = rowOf(woods.copy(defense = 2))
    assertEquals(glyphs(site, ".site-defense"),
      Vector("defense die", "defense die"))
    assertEquals(firstMatch(site, ".site-defense")
      .map(_.getAttribute("aria-label")), Some("Defense 2"))

  /** A site anyone can walk into still says so, rather than leaving the
    * reader to decide whether a missing die means zero or means unknown.
    */
  test("an undefended site says zero instead of drawing no die"):
    val site = rowOf(saltFlats.copy(defense = 0))
    assertEquals(glyphs(site, ".site-defense"), Vector.empty)
    assertEquals(firstMatch(site, ".site-defense").map(_.textContent),
      Some("0"))
    assertEquals(firstMatch(site, ".site-defense")
      .map(_.getAttribute("aria-label")), Some("Defense 0"))

  /** The site's powers stand on the shield its card prints
    * (`SitePowerShieldSuite`); the footer holds the requirement alone. */
  test("the requirement sits in the footer, which holds no power"):
    val node = rowOf(woods.copy(
      powers = Vector(SitePower("coast", "Coast",
        Some("Travel along the Coast route."))),
      recoverDifficulty = Some(5)))
    val footer = firstMatch(node, ".site-footer")
      .getOrElse(fail("no site footer"))
    assertEquals(all(footer, ":scope > *").map(_.getAttribute("class")),
      Vector("site-requirement printed"))
    assertEquals(all(footer, ".site-power"), Vector.empty)
    assertEquals(all(node, ".site-powers, .site-forces, .site-forces-short"),
      Vector.empty)

  test("forge and recover are one corner, never both"):
    val recovering = saltFlats.copy(recoverDifficulty = Some(4))
    val recover = firstMatch(rowOf(recovering),
      ".site-requirement").getOrElse(fail("no requirement"))
    assertEquals(recover.textContent, "Recover 4")
    assertEquals(glyphs(recover, ""), Vector.empty)

    val forged = firstMatch(rowOf(recovering.copy(
      forgeCost = Some(ForgeCost(2, 1)))), ".site-requirement")
      .getOrElse(fail("no requirement"))
    assert(forged.textContent.startsWith("Forge"), forged.textContent)
    assert(!forged.textContent.contains("Recover"), forged.textContent)
    assertEquals(glyphs(forged, ""), Vector("favor", "favor", "secret"))

  test("a site with neither requirement leaves the corner out"):
    assertEquals(all(rowOf(woods.copy(
      recoverDifficulty = None, forgeCost = None)), ".site-requirement"),
      Vector.empty)

  /** Zoomed far out a site keeps its defense and its forces in a short form
    * the stylesheet swaps in, so a zoom never re-renders (ruling R5). The
    * short forms are for the eye: assistive technology reads the long ones,
    * and the hover note carries the long text. */
  test("defense has a short form: one die and its count, hidden from " +
      "assistive technology"):
    val site = rowOf(woods.copy(defense = 2))
    val short = firstMatch(site, ".site-defense-short")
      .getOrElse(fail("no short defense"))
    assertEquals(short.getAttribute("aria-hidden"), "true")
    assertEquals(all(short, ".token-glyph").map(_.getAttribute("class")),
      Vector("token-glyph token-defense-die"))
    assertEquals(short.textContent, "2")
    assertEquals(short.getAttribute(HoverTip.Attribute), "Defense 2")
    assert(short.classList.contains("printed"))
    assertEquals(firstMatch(site, ".site-defense")
      .map(_.getAttribute("aria-label")), Some("Defense 2"))
