package distantlands.frontend

/** The mat's coordinate table (real proportions design): every slot lies
  * where the mat prints it and has the proportions of the card it holds,
  * so the mat image can be laid under the board without moving anything.
  */
class MatLayoutSuite extends munit.FunSuite:
  import MatLayout.*

  /** The site rows the mat prints in each column. */
  private val Rows = Vector(2, 3, 3)

  private val sites = for column <- 0 until 3; row <- 0 until Rows(column)
    yield column -> row
  private val slots = for (column, row) <- sites; slot <- 0 until SlotsPerSite
    yield cardSlot(column, row, slot)
  private val banks = FavorBankSuits.flatMap(favorBank)

  /** Every rectangle the board draws, each once. */
  private val everything: Vector[MatRect] =
    sites.map(siteFrame).toVector ++ slots ++
      (0 until 3).map(discard) ++ (0 until 3).map(regionName) ++
      Vector(relicDeck, worldDeck, roundWheel, trackNote, visionsLabel) ++
      visionCells ++ banks ++ (0 until 3).map(regionTravelCosts) ++
      (0 until 3).map(regionSearchCost) ++ worldSearchCosts

  private def near(actual: Double, expected: Double): Boolean =
    math.abs(actual / expected - 1) < 0.01

  /** `inner` within `outer`, allowing for floating-point error at the
    * edges they share. */
  private def nearlyWithin(inner: MatRect, outer: MatRect): Boolean =
    val slack = 1e-6
    inner.x >= outer.x - slack && inner.y >= outer.y - slack &&
      inner.right <= outer.right + slack && inner.bottom <= outer.bottom + slack

  test("the mat has the image's proportions"):
    assertEquals(Width, 5787.0)
    assertEquals(Height, 2303.0)

  test("the mat prints two site rows in the Cradle and three elsewhere"):
    assertEquals(sites.size, 8)
    assert(siteFrame(0, 1).bottom < trackNote.y)

  test("every rectangle lies inside the mat"):
    everything.foreach(rect => assert(rect.within(Mat), rect.toString))

  test("no two rectangles overlap"):
    for a <- everything.indices; b <- everything.indices if a < b do
      assert(!everything(a).overlaps(everything(b)),
        s"${everything(a)} overlaps ${everything(b)}")

  test("each site has three card slots to its right, of the denizen ratio"):
    sites.foreach { (column, row) =>
      val frame = siteFrame(column, row)
      val row3 = (0 until SlotsPerSite).map(cardSlot(column, row, _))
      assertEquals(row3.size, 3)
      row3.foreach { slot =>
        assert(slot.x > frame.right, slot.toString)
        assertEquals(slot.y, frame.y)
        assert(near(slot.ratio, 381.0 / 596), slot.toString)
      }
    }

  /** The mat draws each frame by hand: its 5 to 6 px line strays up to 8
    * px outside the nominal rectangle. The site's card covers the frame
    * and its line (game art ruling R38); the image is fitted with
    * `cover`, which trims about one percent of its height. */
  test("a site card covers its frame and the frame's line, and reaches " +
      "no neighbour"):
    sites.foreach { (column, row) =>
      val card = siteCard(column, row)
      val frame = siteFrame(column, row)
      assertEquals(card, MatRect(frame.x - 8, frame.y - 8, frame.w + 16,
        frame.h + 16))
      assert(!card.overlaps(cardSlot(column, row, 0)), card.toString)
      if sites.contains((column, row + 1)) then
        assert(!card.overlaps(siteCard(column, row + 1)), card.toString)
      assert(card.within(Mat), card.toString)
      // Close to the site card's own ratio: the trim is under 2%.
      assert(math.abs(card.ratio / (770.0 / 596) - 1) < 0.02, card.toString)
    }

  private def assertRect(actual: MatRect, x: Double, y: Double, w: Double,
      h: Double)(using munit.Location): Unit =
    assertEqualsDouble(actual.x, x, 0.01, actual.toString)
    assertEqualsDouble(actual.y, y, 0.01, actual.toString)
    assertEqualsDouble(actual.w, w, 0.01, actual.toString)
    assertEqualsDouble(actual.h, h, 0.01, actual.toString)

  /** The pieces on a site (game art rulings R69 and R70): the warbands
    * stand inside the card's top edge, in a row ending just left of the
    * die the card prints at x 666 of its 770-pixel image; the pawns take
    * two rows below them. */
  test("a site's warbands stand inside the card's top edge, left of its " +
      "printed die, and its pawns take the rows below them"):
    assertRect(siteWarbandRow(0, 0), 296.05, 435.63, 352.74, 106.89)
    assertRect(sitePawnRow(0, 0), 124.52, 557.8, 588.72, 292.67)
    sites.foreach { (column, row) =>
      val frame = siteFrame(column, row)
      val card = siteCard(column, row)
      val printedDie = card.x + 666 * card.w / 770
      val warbands = siteWarbandRow(column, row)
      val pawns = sitePawnRow(column, row)
      assert(warbands.within(frame) && pawns.within(frame))
      assert(warbands.y <= frame.y + frame.h * 0.02, warbands.toString)
      assert(warbands.right < printedDie, warbands.toString)
      assertEqualsDouble(printedDie - warbands.right, frame.w * 0.01, 0.01)
      // Three warbands, the second and third each half under the one
      // before, and the count's chip.
      assert(warbands.w >= warbands.h * 3.3, warbands.toString)
      assert(pawns.y > warbands.bottom)
      // The lower row of pawns starts half a place in, right of the
      // power shield the card prints at its lower left.
      assert(sitePawnPlace(column, row, PawnsPerSite / 2).x >=
        sitePowerShield(column, row).right, pawns.toString)
    }

  /** R69: two rows of three. A place is two sevenths of the row; the
    * upper row starts at the row's left, and the lower row starts half a
    * place right and reaches up over the upper by 6% of the row. */
  test("a site's six pawn places stand in two rows of three, the lower " +
      "half a place right and a little over the upper"):
    sites.foreach { (column, row) =>
      val pawns = sitePawnRow(column, row)
      val places = (0 until PawnsPerSite).map(sitePawnPlace(column, row, _))
      val (upper, lower) = places.splitAt(PawnsPerSite / 2)
      places.foreach(place => assert(nearlyWithin(place, pawns),
        place.toString))
      places.foreach(place => assertEqualsDouble(place.w, pawns.w * 2 / 7,
        0.001))
      assertEqualsDouble(upper.head.x, pawns.x, 0.001)
      upper.foreach(place => assertEqualsDouble(place.y, pawns.y, 0.001))
      upper.foreach(place => assertEqualsDouble(place.h, pawns.h / 2, 0.001))
      lower.foreach(place => assertEqualsDouble(place.bottom, pawns.bottom,
        0.001))
      lower.foreach(place => assertEqualsDouble(place.y,
        pawns.y + pawns.h * 0.44, 0.001))
      upper.zip(lower).foreach((above, below) =>
        assertEqualsDouble(below.x - above.x, above.w / 2, 0.001))
      // Side by side in each row: each place starts where the one before
      // it ends.
      Vector(upper, lower).foreach(line => line.zip(line.tail).foreach(
        (left, right) => assertEqualsDouble(right.x, left.right, 0.001)))
    }

  /** R70: up to three pieces, each a square of the row's height, each
    * after the first half a piece right of the one before; then the
    * count's chip, after a gap, to the row's end. */
  test("a site's warband pieces stand from its row's left, each half " +
      "over the one before, and the count's chip ends the row"):
    sites.foreach { (column, row) =>
      val warbands = siteWarbandRow(column, row)
      val pieces = (0 until WarbandsDrawn).map(siteWarbandPiece(column, row, _))
      val count = siteWarbandCount(column, row)
      assertEqualsDouble(pieces.head.x, warbands.x, 0.001)
      pieces.foreach { piece =>
        assert(nearlyWithin(piece, warbands), piece.toString)
        assertEqualsDouble(piece.w, warbands.h, 0.001)
        assertEqualsDouble(piece.h, warbands.h, 0.001)
      }
      pieces.zip(pieces.tail).foreach((before, after) =>
        assertEqualsDouble(after.x - before.x, warbands.h / 2, 0.001))
      assertEqualsDouble(count.x - pieces.last.right, warbands.h * 0.08,
        0.001)
      assertEqualsDouble(count.right, warbands.right, 0.001)
      assert(nearlyWithin(count, warbands), count.toString)
    }

  /** A site's loose tokens (game art ruling R74): a corner inside the
    * card's top edge, from its left to just short of the warbands, at
    * the warbands' height, so tokens set large on the zoomed-out map
    * stay out of the warbands' way. */
  test("a site's loose tokens stand in the corner left of its warbands"):
    assertRect(siteTokenCorner(0, 0), 77.69, 435.63, 211.67, 106.89)
    sites.foreach { (column, row) =>
      val frame = siteFrame(column, row)
      val corner = siteTokenCorner(column, row)
      val warbands = siteWarbandRow(column, row)
      assert(corner.within(frame), corner.toString)
      assertEqualsDouble(corner.y, warbands.y, 0.01)
      assertEqualsDouble(corner.h, warbands.h, 0.01)
      assert(corner.right < warbands.x, corner.toString)
      assert(corner.w > warbands.h, corner.toString)
    }

  /** Where the card prints its defense die (rulings R80): the warbands
    * end just short of it. */
  test("a site's defense badge stands where the card prints its die"):
    sites.foreach { (column, row) =>
      val card = siteCard(column, row)
      val badge = siteDefenseBadge(column, row)
      assertEqualsDouble(badge.x, card.x + 666 * card.w / 770, 0.01)
      assertEqualsDouble(badge.w, 88 * card.w / 770, 0.01)
      assertEqualsDouble(siteWarbandRow(column, row).right +
        siteFrame(column, row).w * 0.01, badge.x, 0.01)
      assert(badge.within(siteFrame(column, row)), badge.toString)
    }

  /** Where five site cards print their starting resources (game art
    * ruling R76): the same box on each, x 10 to 146 and y 10 to 116 of
    * the 770 by 596 image, inside the card's upper left, under the
    * loose tokens' corner and clear of the warbands. */
  test("the cover over a card's printed starting resources lies in its " +
      "upper left, clear of the warbands"):
    sites.foreach { (column, row) =>
      val card = siteCard(column, row)
      val cover = sitePrintedResources(column, row)
      val corner = siteTokenCorner(column, row)
      assert(cover.within(card), cover.toString)
      assertEqualsDouble(cover.x, card.x + 10 * card.w / 770, 0.01)
      assertEqualsDouble(cover.w, 136 * card.w / 770, 0.01)
      assert(cover.right < siteWarbandRow(column, row).x, cover.toString)
      assert(cover.x <= corner.x && cover.y <= corner.y, cover.toString)
    }

  /** The shield a site card prints its powers in is the same on all 24
    * site images (770 by 596): x 21 to 160, from its peak at y 425 to
    * the card's foot. The image covers the card's box, scaled to its
    * width and trimmed evenly at the top and the foot. */
  test("the power shield lies where the site card prints it, through " +
      "the image's cover fit"):
    assertRect(sitePowerShield(0, 0), 81.68, 795.48, 123.66, 149.52)
    sites.foreach { (column, row) =>
      val shield = sitePowerShield(column, row)
      assert(shield.within(siteCard(column, row)), shield.toString)
      assertEqualsDouble(shield.bottom, siteCard(column, row).bottom, 0.001)
    }

  /** One or two powers a site (game art ruling R55). The projection's
    * order is not the print's, so the side comes from the power's kind. */
  test("one power takes the whole shield; two stand as the card prints " +
      "them, in the order they were given"):
    val shield = sitePowerShield(0, 0)
    assertEquals(sitePowerRegions(Vector("mountain"), 0, 0), Vector(shield))
    assertEquals(sitePowerRegions(Vector.empty, 0, 0), Vector.empty)
    // The red line stands at x 90 of the image: 61.38 of the shield's
    // 123.66 lie left of it.
    val left = MatRect(shield.x, shield.y, 61.38, shield.h)
    val right = MatRect(shield.x + 61.38, shield.y, 62.27, shield.h)
    def assertRegions(kinds: Vector[String], expected: Vector[MatRect])(
        using munit.Location): Unit =
      val regions = sitePowerRegions(kinds, 0, 0)
      assertEquals(regions.size, expected.size)
      regions.zip(expected).foreach((region, rect) =>
        assertRect(region, rect.x, rect.y, rect.w, rect.h))
    // Headwaters arrives as River, Mountain and prints Mountain left.
    assertRegions(Vector("river", "mountain"), Vector(right, left))
    // Ancient City: Enduring left, River right.
    assertRegions(Vector("enduring", "river"), Vector(left, right))
    // Tidal Marshes: River left, Coast right.
    assertRegions(Vector("coast", "river"), Vector(right, left))
    // The islands print the Coast's ship above the Island's "+2", which
    // begins at y 527 of the image: 90.74 of the shield's 149.52.
    val upper = MatRect(shield.x, shield.y, shield.w, 90.74)
    val lower = MatRect(shield.x, shield.y + 90.74, shield.w, 58.78)
    assertRegions(Vector("coast", "island"), Vector(upper, lower))
    assertRegions(Vector("island", "coast"), Vector(lower, upper))

  /** No card prints these, but a site must never lose a power's button:
    * a kind the order does not name stands after the named ones, two
    * unnamed kinds keep the order given, and three or more share the
    * shield in equal strips, left to right. */
  test("kinds the shield's order does not name, and three powers or " +
      "more, still get a part each"):
    val shield = sitePowerShield(0, 0)
    def lefts(kinds: String*): Vector[Double] =
      sitePowerRegions(kinds.toVector, 0, 0).map(_.x - shield.x)
    // A named kind takes the left of an unnamed one, whichever came first.
    assertEqualsDouble(lefts("pass", "river")(0), 61.38, 0.01)
    assertEqualsDouble(lefts("pass", "river")(1), 0.0, 0.01)
    assertEqualsDouble(lefts("river", "pass")(0), 0.0, 0.01)
    // Two unnamed kinds keep the order given.
    assertEqualsDouble(lefts("plains", "homeland-beast")(0), 0.0, 0.01)
    assertEqualsDouble(lefts("plains", "homeland-beast")(1), 61.38, 0.01)
    val three = sitePowerRegions(Vector("river", "coast", "enduring"), 0, 0)
    assertEquals(three.size, 3)
    three.zipWithIndex.foreach { (strip, at) =>
      assertRect(strip, shield.x + at * shield.w / 3, shield.y, shield.w / 3,
        shield.h)
    }

  test("a site's row spans its frame and its three slots"):
    sites.foreach { (column, row) =>
      // The row and its site card together: what a box must hold to show
      // the whole row (the Atlas in Chronicle Details).
      val whole = siteRowWithCard(column, row)
      assert(siteRow(column, row).within(whole), whole.toString)
      assert(siteCard(column, row).within(whole), whole.toString)
      assertEquals((whole.x, whole.y, whole.w, whole.h),
        (siteRow(column, row).x - 8, siteRow(column, row).y - 8,
          siteRow(column, row).w + 16, 525.0))
      val span = siteRow(column, row)
      assertEquals(span.x, siteFrame(column, row).x)
      assertEquals(span.right, cardSlot(column, row, 2).right)
    }

  test("a relic slot is the square top of its card slot"):
    val slot = cardSlot(1, 0, 2)
    val relic = relicSlot(1, 0, 2)
    assert(near(relic.ratio, 1.0), relic.toString)
    assertEquals((relic.x, relic.y, relic.w), (slot.x, slot.y, slot.w))

  test("the festival marker lies across the middle of a site's three " +
      "slots, a little short of their ends"):
    sites.foreach { (column, row) =>
      val marker = festivalMarker(column, row)
      val first = cardSlot(column, row, 0)
      val last = cardSlot(column, row, SlotsPerSite - 1)
      assert(marker.x > first.x && marker.right < last.right, marker.toString)
      assert(marker.w > 0.9 * (last.right - first.x), marker.toString)
      assert(near(marker.y + marker.h / 2, first.y + first.h / 2),
        marker.toString)
      assert(marker.h < first.h / 4, marker.toString)
    }

  /** A bank's two printed circles (game art ruling R42): the large one
    * the favor lies in and the suit's emblem beside it. */
  test("a bank's circle and its emblem are squares inside the bank's " +
      "box, the emblem at the circle's left, their rings touching"):
    FavorBankSuits.foreach { suit =>
      val bank = favorBank(suit).get
      val circle = favorBankCircle(suit).get
      val emblem = favorBankEmblem(suit).get
      assert(near(circle.ratio, 1.0) && near(emblem.ratio, 1.0), suit)
      assertEquals((circle.w, emblem.w), (186.0, 122.0), suit)
      assert(circle.within(bank) && emblem.within(bank), suit)
      assert(emblem.x < circle.x && emblem.right <= circle.x + 5, suit)
    }
    assertEquals(favorBankCircle("no-such-suit"), None)
    assertEquals(favorBankEmblem("no-such-suit"), None)

  test("a discard and the world deck are denizen cards on their side"):
    ((0 until 3).map(discard) :+ worldDeck).foreach(rect =>
      assert(near(rect.ratio, 596.0 / 381), rect.toString))

  test("the relic deck is square and the round wheel is round"):
    assert(near(relicDeck.ratio, 1.0))
    assert(near(roundWheel.ratio, 1.0))

  test("the Visions Drawn track has six cells, left to right"):
    assertEquals(visionCells.size, 6)
    assertEquals(visionCells.map(_.x), visionCells.map(_.x).sorted)

  test("the favor banks stand in the mat's order"):
    assertEquals(FavorBankSuits,
      Vector("discord", "arcane", "order", "hearth", "beast", "nomad"))
    assertEquals(banks.size, 6)
    assertEquals(banks.map(_.x), banks.map(_.x).sorted)
    assertEquals(favorBank("no-such-suit"), None)

  test("a region takes its column from its id, and an unknown one from " +
      "its place"):
    assertEquals(column("cradle", 2), 0)
    assertEquals(column("provinces", 0), 1)
    assertEquals(column("hinterland", 0), 2)
    assertEquals(column("other", 1), 1)
    assertEquals(column("other", 7), 2)

  /** Written as the CSSOM reads a percentage back, with no trailing zeros,
    * so a placed element's inline style compares equal to its rectangle. */
  test("a rectangle reads as percentages of its parent"):
    assertEquals(MatRect(50, 25, 100, 50).percentOf(MatRect(0, 0, 200, 100)),
      Vector("left" -> "25%", "top" -> "25%",
        "width" -> "50%", "height" -> "50%"))
    assertEquals(MatRect(1, 0, 3, 1).percentOf(MatRect(0, 0, 8, 1)),
      Vector("left" -> "12.5%", "top" -> "0%",
        "width" -> "37.5%", "height" -> "100%"))
    assertEquals(MatRect(1, 0, 1, 1).percentOf(MatRect(0, 0, 3, 1)).head,
      "left" -> "33.3333%")

  /** The survey itself, written out here rather than derived from
    * `MatLayout`, so a number moved off the mat fails even when every
    * invariant above still holds. A number corrected against the mat image
    * changes here in the same commit. */
  test("every surveyed number is where the mat prints it"):
    assertEquals((0 until 3).map(siteFrame(_, 0).x), Vector(71.0, 1994.0, 3945.0))
    sites.foreach((column, row) =>
      assertEquals((siteFrame(column, row).w, siteFrame(column, row).h),
        (669.0, 509.0)))
    assertEquals((0 until 3).map(siteFrame(1, _).y), Vector(428.0, 962.5, 1497.0))
    assertEquals(cardSlot(0, 0, 0).x, 788.0)
    assertEquals((0 until 3).map(discard(_)).map(rect => (rect.x, rect.y)),
      Vector((1003.0, 80.0), (2926.0, 80.0), (4877.0, 80.0)))
    assertEquals((relicDeck.x, relicDeck.y), (881.0, 1913.0))
    assertEquals((worldDeck.x, worldDeck.y), (1278.0, 1913.0))
    assertEquals(roundWheel, MatRect(62, 1602, 642, 642))
    assertEquals((0 until 3).map(regionName),
      Vector(MatRect(46, 60, 900, 240), MatRect(1969, 60, 900, 240),
        MatRect(3920, 60, 900, 240)))
    // The cost strips under each region's name, measured from the image.
    assertEquals((0 until 3).map(regionTravelCosts),
      Vector(MatRect(149, 300, 490, 86), MatRect(2072, 300, 490, 86),
        MatRect(4023, 300, 490, 86)))
    assertEquals((0 until 3).map(regionSearchCost),
      Vector(MatRect(776, 300, 170, 86), MatRect(2699, 300, 170, 86),
        MatRect(4650, 300, 170, 86)))
    assertEquals(worldSearchCosts, Vector(MatRect(768, 1590, 177, 97),
      MatRect(983, 1590, 264, 97), MatRect(1278, 1590, 375, 97)))
    assertEquals(visionCells.map(_.x),
      Vector(805.0, 1000.0, 1120.0, 1295.0, 1415.0, 1535.0))
    visionCells.foreach(cell =>
      assertEquals((cell.y, cell.w, cell.h), (1690.0, 103.0, 159.0)))
    assertEquals(FavorBankSuits,
      Vector("discord", "arcane", "order", "hearth", "beast", "nomad"))
    assertEquals(banks.map(bank => bank.x + 217),
      Vector(2438.0, 2839.0, 3241.0, 3642.0, 4044.0, 4449.0))
