package distantlands.frontend

import distantlands.model.PlayerColor
import Dom.{all, one}
import TestSites.*
import org.scalajs.dom

/** The costs the mat prints under each region's name and over the Visions
  * Drawn track, drawn as printed content, each with a hover note that says
  * them in words.
  */
class MatCostStripsSuite extends munit.FunSuite:
  private val red = GamePlayer("red", "Red", "Exile", PlayerColor.Red)
  private def tracks(visions: Int) =
    distantlands.protocol.projection.GameTracksProjection(round = 1,
      visionsDrawn = visions, usurperLimited = false, limiterRound = 4,
      firstPlayerId = "red")
  private def tableWith(visions: Int) = TestProjections.actingProjection(
    players = Vector(red),
    world = Vector(
      GameRegion("cradle", Vector(quietSite("keep", "The Keep"))),
      GameRegion("provinces", Vector(quietSite("ford", "Old Ford"))),
      GameRegion("hinterland", Vector.empty, emptySlots = 3))).copy(
    worldDeckCount = 53, relicDeckCount = 9, tracks = Some(tracks(visions)))

  private def worldWith(visions: Int): dom.Element =
    WorldBoardRenderer.world(tableWith(visions), BoardOptions.none)
  private val world = worldWith(2)

  private def box(node: dom.Element): Vector[(String, String)] =
    val style = node.asInstanceOf[dom.html.Element].style
    Vector("left", "top", "width", "height")
      .map(name => name -> style.getPropertyValue(name))

  private def region(name: String): dom.Element =
    one(world, s"""section.region[aria-label="$name"]""")

  private def note(node: dom.Element): String =
    node.getAttribute(HoverTip.Attribute)

  test("each region's travel costs stand under its name, in the mat's " +
      "order, after the Travel modifier's boot"):
    val expected = Vector(
      "Cradle" -> Vector("stay" -> "1", "right" -> "2", "right-far" -> "4"),
      "Provinces" -> Vector("left" -> "2", "stay" -> "2", "right" -> "2"),
      "Hinterland" -> Vector("left-far" -> "4", "left" -> "2", "stay" -> "3"))
    expected.zipWithIndex.foreach { case ((name, costs), column) =>
      val strip = one(region(name), ".region-header > .travel-costs")
      assert(strip.classList.contains("printed"))
      assertEquals(box(strip), MatLayout.regionTravelCosts(column)
        .percentOf(MatLayout.Mat))
      assertEquals(one(strip, ":scope > .cost-emblem use")
        .getAttribute("href"), "#mark-travel")
      assertEquals(all(strip, ":scope > .travel-cost").map(cost =>
        cost.getAttribute("data-way") -> one(cost, ".cost-number")
          .textContent), costs)
    }

  test("a travel strip's note lists the cost to every region"):
    val strip = one(region("Cradle"), ".travel-costs")
    val text = "Travel from the Cradle...\n" +
      "• ...to the Cradle costs 1 Supply\n" +
      "• ...to the Provinces costs 2 Supply\n" +
      "• ...to the Hinterland costs 4 Supply"
    assertEquals(note(strip), text)
    assertEquals(strip.getAttribute("aria-label"), text)
    assertEquals(note(one(region("Hinterland"), ".travel-costs")),
      "Travel from the Hinterland...\n" +
        "• ...to the Cradle costs 4 Supply\n" +
        "• ...to the Provinces costs 2 Supply\n" +
        "• ...to the Hinterland costs 3 Supply")

  test("each region's discard search cost stands left of its discard, " +
      "with the Search modifier's spyglass"):
    Vector("Cradle", "Provinces", "Hinterland").zipWithIndex.foreach {
      (name, column) =>
        val badge = one(region(name), ".region-header > .search-cost")
        assert(badge.classList.contains("printed"))
        assertEquals(box(badge), MatLayout.regionSearchCost(column)
          .percentOf(MatLayout.Mat))
        assertEquals(one(badge, ".cost-emblem use").getAttribute("href"),
          "#mark-search")
        assertEquals(one(badge, ".cost-number").textContent, "2")
        assertEquals(note(badge),
          s"Searching the $name discard pile costs 2 Supply")
    }

  test("the world deck's search costs bracket the Visions Drawn cells"):
    val track = one(world, ".visions-drawn")
    val brackets = all(track, ":scope > .search-cost")
    assertEquals(brackets.map(box),
      MatLayout.worldSearchCosts.map(_.percentOf(MatLayout.Mat)))
    assertEquals(brackets.map(one(_, ".cost-number").textContent),
      Vector("2", "3", "4"))
    brackets.foreach(bracket => assert(bracket.classList.contains("printed")))

  test("the brackets and cells say what a world deck search costs now"):
    Vector(0 -> "With 0 Visions Drawn, Searching the World Deck costs 2 Supply",
      1 -> "With 1 Vision Drawn, Searching the World Deck costs 3 Supply",
      2 -> "With 2 Visions Drawn, Searching the World Deck costs 3 Supply",
      3 -> "With 3 Visions Drawn, Searching the World Deck costs 4 Supply",
      7 -> "With 7 Visions Drawn, Searching the World Deck costs 4 Supply")
      .foreach { (visions, text) =>
        val track = one(worldWith(visions), ".visions-drawn")
        val noted = all(track, ":scope > :is(.search-cost, .vision-cell)")
        assertEquals(noted.size, 9)
        noted.foreach(node => assertEquals(note(node), text))
      }
