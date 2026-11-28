package distantlands.protocol.reference

import ReferenceBlock.{Entry, Marked, Paragraph, Subheading, Table}

/** The reference's shape (player aid design, "ReferenceText"): its sections
  * in the cards' order, unique anchors, and the printed text without the
  * cards' page pointers. */
class ReferenceTextSuite extends munit.FunSuite:
  private def section(anchor: String): ReferenceSection =
    ReferenceText.sections.find(_.anchor == anchor)
      .getOrElse(fail(s"no section $anchor"))

  private def entryNames(anchor: String): Vector[String] =
    section(anchor).blocks.collect { case entry: Entry => entry.name }

  test("the sections follow the cards, then the Citizen board"):
    assertEquals(ReferenceText.sections.map(_.anchor), Vector(
      "major-actions", "campaign", "recover", "challenge", "minor-actions",
      "cards", "sites", "citizenship"))

  test("every anchor is unique"):
    val anchors = ReferenceText.anchors
    assertEquals(anchors.diff(anchors.distinct), Vector.empty[String])

  test("the major actions are the Action Reference's eight, then Explore, " +
      "which only Wide Horizons has"):
    assertEquals(entryNames("major-actions"), Vector("Search", "Travel",
      "Campaign", "Muster", "Trade", "Forge", "Recover", "Challenge",
      "Explore"))
    val entries = section("major-actions").blocks.collect {
      case entry: Entry => entry }
    assertEquals(entries.map(_.anchor), Vector("action-search",
      "action-travel", "action-campaign", "action-muster", "action-trade",
      "action-forge", "action-recover", "action-challenge",
      "action-explore"))
    assertEquals(entries.filter(_.foundation.nonEmpty).map(_.name),
      Vector("Explore"))
    assertEquals(entries.last.foundation, Some(ReferenceText.WideHorizons))
    assert(entries.forall(_.cost.nonEmpty))

  test("the Campaign summary is a table of Conquest and Raid"):
    val tables = section("campaign").blocks.collect { case table: Table =>
      table }
    assertEquals(tables.map(_.rows.map(_.head)),
      Vector(Vector("Conquest", "Raid")))
    assert(tables.head.rows.forall(_.size == tables.head.head.size))

  test("the minor actions are one paragraph that costs 0 Supply"):
    assertEquals(section("minor-actions").cost, Some("0 Supply"))
    assertEquals(section("minor-actions").blocks.size, 1)
    assert(section("minor-actions").blocks.head.isInstanceOf[Paragraph])

  test("the Card Reference lists the three restrictions and four costs"):
    val marks = section("cards").blocks.collect { case marked: Marked =>
      marked.mark }
    assertEquals(marks, Vector(ReferenceMark.Restriction("site"),
      ReferenceMark.Restriction("adviser"),
      ReferenceMark.Restriction("locked"), ReferenceMark.Glyph("favor"),
      ReferenceMark.Glyph("secret"), ReferenceMark.Glyph("favor-burnt"),
      ReferenceMark.Glyph("secret-burnt")))
    assertEquals(section("cards").blocks.collect { case sub: Subheading =>
      sub.text }, Vector("Card restrictions", "Card powers"))

  test("the Site Reference names its nine entries"):
    assertEquals(entryNames("sites"), Vector("Plains", "Coast", "Island",
      "River", "Mountain", "Pass", "Enduring", "Homeland", "Dual Powers"))

  test("Citizenship is the Citizen board's six laws"):
    assertEquals(section("citizenship").heading,
      "Laws and Restrictions of Citizenship")
    assertEquals(entryNames("citizenship"), Vector("Seal of the Empire",
      "Chancellor's Eye", "Warband Transfers", "Imperial Tactics",
      "Imperial Infighting", "Self-Exile"))

  test("no text points to the card's next page"):
    assertEquals(ReferenceText.texts.filter(_.contains("next page")),
      Vector.empty[String])
