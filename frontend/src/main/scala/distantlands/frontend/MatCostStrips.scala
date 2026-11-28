package distantlands.frontend

import org.scalajs.dom
import ServerUiSupport._

/** The costs the mat prints as reminders: under each region's name, the
  * Supply to travel from it and to search its discard pile; over the Visions
  * Drawn cells, the Supply to search the world deck.
  *
  * Each strip is printed content, drawn where the mat prints it and hidden
  * under the mat's image, and each carries a hover note that says its costs
  * in words, with the image or without it. The numbers are the mat's; the
  * rules engine prices the actions themselves (`TravelRules`, `SearchRules`).
  */
private[frontend] object MatCostStrips:
  private val regionNames = Vector("Cradle", "Provinces", "Hinterland")

  /** The Supply to travel from a column's region (outer) to each region
    * (inner), as the mat prints it. */
  private val travelSupply: Vector[Vector[Int]] =
    Vector(Vector(1, 2, 4), Vector(2, 2, 2), Vector(4, 2, 3))

  /** The Supply to search any region's discard pile. */
  private val DiscardSearchSupply = 2

  /** The world deck's search cost over each bracket of cells, with the
    * cells the bracket covers and how its note names their counts; the
    * last bracket also covers a count past the track's end. */
  private val worldSearchSupply: Vector[(Int, Range, String)] = Vector(
    (2, 0 to 0, "0 Visions Drawn"), (3, 1 to 2, "1 or 2 Visions Drawn"),
    (4, 3 to 5, "3 or more Visions Drawn"))

  /** The chip of travel costs from `column`'s region, in the mat's order:
    * the regions left to right, each by its arrow. */
  def travel(column: Int): dom.Element =
    val strip = chip("travel-costs", "travel",
      MatLayout.regionTravelCosts(column))
    regionNames.indices.foreach { to =>
      val cost = element("span", "travel-cost")
      cost.setAttribute("data-way", way(to - column))
      cost.appendChild(arrow(to - column))
      cost.appendChild(text("span", "cost-number",
        travelSupply(column)(to).toString))
      strip.appendChild(cost)
    }
    describe(strip, travelNote(column))
    strip

  /** The chip of the cost to search `column`'s region's discard pile. */
  def discardSearch(column: Int): dom.Element =
    val badge = chip("search-cost", "search", MatLayout.regionSearchCost(column))
    badge.appendChild(text("span", "cost-number", DiscardSearchSupply.toString))
    HoverTip.set(badge, s"Searching the ${regionNames(column)} discard pile " +
      s"costs $DiscardSearchSupply Supply")
    badge

  /** The three chips of the world deck's search cost, over their cells,
    * each noting what its own counts cost. */
  def worldSearch: Vector[dom.Element] =
    worldSearchSupply.zip(MatLayout.worldSearchCosts).map {
      case ((cost, _, counts), at) =>
        val bracket = chip("search-cost", "search", at)
        bracket.appendChild(text("span", "cost-number", cost.toString))
        HoverTip.set(bracket, worldSearchNote(cost, counts))
        bracket
    }

  /** The note of the bracket over the Visions Drawn cell `cell`. */
  def visionCellNote(cell: Int): String =
    val (cost, _, counts) = worldSearchSupply.find(_._2.contains(cell))
      .getOrElse(worldSearchSupply.last)
    worldSearchNote(cost, counts)

  private def worldSearchNote(cost: Int, counts: String): String =
    s"With $counts, Searching the World Deck costs $cost Supply"

  private def travelNote(column: Int): String =
    (s"Travel from the ${regionNames(column)}..." +:
      regionNames.indices.map(to => s"• ...to the ${regionNames(to)} costs " +
        s"${travelSupply(column)(to)} Supply")).mkString("\n")

  private def describe(node: dom.Element, note: String): Unit =
    HoverTip.set(node, note)
    node.setAttribute("role", "img")
    node.setAttribute("aria-label", note)

  private def chip(classes: String, action: String, at: MatRect): dom.Element =
    val node = WorldBoardRenderer.place(element("div",
      s"$classes mat-cost-strip printed"), at)
    node.appendChild(PowerMarks.actionEmblem(action, "cost-emblem"))
    node

  private def way(step: Int): String = step match
    case 0 => "stay"
    case 1 => "right"
    case -1 => "left"
    case s if s > 0 => "right-far"
    case _ => "left-far"

  /** The mat's arrow for a step of `step` regions: a turning arrow to stay,
    * one head for the next region and two for the one past it, pointing
    * the way the region lies. */
  private def arrow(step: Int): dom.Element =
    val node = svgElement("svg")
    node.setAttribute("class", s"travel-arrow travel-arrow-${way(step)}")
    node.setAttribute("aria-hidden", "true")
    if step == 0 then
      node.setAttribute("viewBox", "0 0 24 24")
      node.appendChild(shape("M12 3.5a8.5 8.5 0 1 0 8.5 8.5h-3.6A4.9 4.9 0 1 1 " +
        "12 7.1V10l5-4.75L12 .5z"))
    else
      val far = math.abs(step) > 1
      node.setAttribute("viewBox", if far then "0 0 34 24" else "0 0 24 24")
      val heads = if far then "M1 9h10V3l9 9-9 9v-6H1zM19 3h5.5l9 9-9 9H19l9-9z"
        else "M1 9h12V3l10 9-10 9v-6H1z"
      val path = shape(heads)
      if step < 0 then
        path.setAttribute("transform",
          if far then "matrix(-1 0 0 1 34 0)" else "matrix(-1 0 0 1 24 0)")
      node.appendChild(path)
    node

  private def shape(d: String): dom.Element =
    val path = svgElement("path")
    path.setAttribute("d", d)
    path.setAttribute("fill", "currentColor")
    path
