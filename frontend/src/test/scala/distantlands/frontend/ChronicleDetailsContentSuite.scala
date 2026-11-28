package distantlands.frontend

import Dom.{all, one}
import TestSites.*
import distantlands.protocol.projection.{ChronicleDetailsProjection,
  FoundationProjection}
import org.scalajs.dom

/** What Chronicle Details shows, top to bottom (Chronicle Details design,
  * slice 4): the quiet line, the Foundations, the era scorepad, the
  * Atlas's Recent site and the Chronicle Phase aids. */
class ChronicleDetailsContentSuite extends munit.FunSuite:
  private val deepWoodsStoringAKnownDenizen = quietSite("site:deep-woods",
    "Deep Woods").withDenizens(GameSiteCard("208", "Wizard's Conclave",
      Some(CardDetails("208", "denizen", "Wizard's Conclave",
        orientation = Some("face-up")))))

  /** A game with one foundation, no game on the scorepad, no lineage, and
    * `recent` at the Atlas's Recent end. */
  private def gameWithRecent(recent: Option[GameSite]): GameProjection =
    TestProjections.actingProjection().copy(
      foundations = Vector(FoundationProjection(1, "normal",
        "Imperial Maps", "Fill the map.")),
      chronicleDetails = Some(ChronicleDetailsProjection(20, Vector.empty,
        Vector.empty, recent)))

  test("the five sections stand in order, the quiet line naming the era " +
      "target"):
    val body = ChronicleDetailsContent.render(
      gameWithRecent(Some(deepWoodsStoringAKnownDenizen)))
    assertEquals(all(body, ":scope > *").map(_.getAttribute("class")),
      Vector("chronicle-details-subtitle", "foundations",
        "chronicle-details-scorepad", "chronicle-details-atlas",
        "chronicle-tasks"))
    assertEquals(one(body, ".chronicle-details-subtitle").textContent,
      "Chronicle Details · Era target 20")
    assertEquals(all(body, ":scope > * > h3").map(_.textContent),
      Vector("Foundations", "Era Scorepad", "Atlas · Recent",
        "Chronicle Phase"))

  test("the Recent site is a mat row in a mat-board box of the row's width " +
      "and ratio, grown by the frame's line so the site card is whole " +
      "(R12, R38)"):
    val body = ChronicleDetailsContent.render(
      gameWithRecent(Some(deepWoodsStoringAKnownDenizen)))
    val board = one(body,
      ".chronicle-details-atlas-frame > .chronicle-details-atlas-board")
    // The site rules apply under a .mat-board.
    assert(board.matches(".mat-board"), board.getAttribute("class"))
    val style = board.asInstanceOf[dom.html.Element].style
    // A row on the mat is 1789.15 of its 5787 pixels wide and a card's
    // 509 tall, and the site card reaches 8 past it; the board is 2400px
    // wide at 100%.
    assertEquals(style.getPropertyValue("--atlas-w"), "748.64px")
    assertEquals(style.getPropertyValue("--atlas-ratio"), "1805.15 / 525.00")
    val site = one(board, ":scope > article.site")
    // The row stands 8 mat px inside the board on each side, so the face,
    // which reaches 8 past the row, ends at the board's edge.
    val row = site.asInstanceOf[dom.html.Element].style
    assertEquals(Vector("left", "top", "width", "height")
      .map(row.getPropertyValue),
      Vector("0.4432%", "1.5238%", "99.1136%", "96.9524%"))
    assertEquals(site.getAttribute("aria-label"), "Deep Woods")
    assertEquals(all(site, ".site-pawns > *").size, 0)

  /** R76: the Recent site's tokens are the starting resources its card
    * prints, which it brings back to the map, so it is drawn as the map
    * draws a site holding them: the tokens in their corner, over the
    * cover on the print. */
  test("the Recent site shows the starting resources its card prints as " +
      "its tokens, over the cover on the print"):
    val brokenPeaks = quietSite("site:broken-peaks", "Broken Peaks")
      .copy(looseSecrets = 2, printsStartingResources = true)
    val site = one(ChronicleDetailsContent.render(
      gameWithRecent(Some(brokenPeaks))), ".chronicle-details-atlas article.site")
    assertEquals(all(site, ".site-print-cover").size, 1)
    val tokens = one(site, ".site-token-corner > .site-tokens")
    assertEquals(all(tokens, ".token-secret").size, 1)
    assertEquals(one(tokens, ".site-token-count").textContent, "2")

  test("an empty Atlas reads that it holds no sites"):
    val atlas = one(ChronicleDetailsContent.render(gameWithRecent(None)),
      ".chronicle-details-atlas")
    assertEquals(all(atlas, ".chronicle-details-atlas-board").size, 0)
    assertEquals(one(atlas, "p.empty-state").textContent,
      "The Atlas holds no sites.")
