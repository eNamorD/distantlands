package distantlands.frontend

/** A rectangle on the mat, in the mat image's pixels from its upper left. */
private[frontend] final case class MatRect(x: Double, y: Double, w: Double,
    h: Double):
  def right: Double = x + w
  def bottom: Double = y + h
  def ratio: Double = w / h

  def overlaps(that: MatRect): Boolean =
    x < that.right && that.x < right && y < that.bottom && that.y < bottom

  def within(that: MatRect): Boolean =
    x >= that.x && y >= that.y && right <= that.right && bottom <= that.bottom

  /** The CSS box of this rectangle inside `parent`, each length a
    * percentage of the parent's, so the board keeps its layout at any size.
    * Four decimals at most and no trailing zeros, the form the CSSOM reads
    * a percentage back in.
    */
  def percentOf(parent: MatRect): Vector[(String, String)] =
    def percent(value: Double, of: Double): String =
      f"${value / of * 100}%.4f".reverse.dropWhile(_ == '0')
        .dropWhile(_ == '.').reverse + "%"
    Vector("left" -> percent(x - parent.x, parent.w),
      "top" -> percent(y - parent.y, parent.h),
      "width" -> percent(w, parent.w), "height" -> percent(h, parent.h))

/** Where everything lies on the map mat (real proportions design).
  *
  * The numbers are measured from the mat image, 5787×2303 px, and recorded
  * in `docs/catalog/asset-proportions.md`. The mat prints a frame for each
  * site and none for its cards: a site's three card slots are derived, the
  * height of the frame and the width the denizen ratio gives it.
  */
private[frontend] object MatLayout:
  val Width = 5787.0
  val Height = 2303.0
  val Mat: MatRect = MatRect(0, 0, Width, Height)

  /** The board's width in the map's own pixels, before the map is scaled:
    * it puts a card slot at about 135px, the size a map card had before the
    * board took the mat's proportions. */
  val DesignWidthPx = 2400.0

  /** A card stands as tall as a site frame. */
  val CardH = 509.0
  val CardW: Double = CardH * 381 / 596
  val SlotsPerSite = 3


  private val FrameW = 669.0
  private val FrameLeft = Vector(71.0, 1994.0, 3945.0)
  private val RowTop = 428.0
  private val RowPitch = 534.5
  private val SlotGap = 48.0

  /** The mat's column for a region: the Cradle, the Provinces, the
    * Hinterland, left to right. A region with another id takes the column
    * of its place in the world, held to the last. */
  def column(regionId: String, at: Int): Int = regionId match
    case "cradle" => 0
    case "provinces" => 1
    case "hinterland" => 2
    case _ => math.max(0, math.min(at, FrameLeft.size - 1))

  def siteFrame(column: Int, row: Int): MatRect =
    MatRect(FrameLeft(column), RowTop + row * RowPitch, FrameW, CardH)

  /** How far the line of a frame the mat prints strays outside the
    * frame's nominal rectangle: the frames are drawn by hand, each a
    * little off its place (`docs/catalog/asset-proportions.md`). */
  private val FrameLine = 8.0

  /** The site card: the frame the mat prints for it and the frame's
    * line, which the card covers (game art ruling R38). The card's image
    * fills this box with `cover`. */
  def siteCard(column: Int, row: Int): MatRect =
    val frame = siteFrame(column, row)
    MatRect(frame.x - FrameLine, frame.y - FrameLine,
      frame.w + 2 * FrameLine, frame.h + 2 * FrameLine)

  /** A share of a site's frame: `left`, `top`, `w` and `h` are parts of
    * the frame's width and height. */
  private def inFrame(column: Int, row: Int, left: Double, top: Double,
      w: Double, h: Double): MatRect =
    val frame = siteFrame(column, row)
    MatRect(frame.x + frame.w * left, frame.y + frame.h * top, frame.w * w,
      frame.h * h)

  /** How many pawns a site's row holds: one for each seat a game has at
    * most. A pawn's box is this share of the row whoever else is there
    * (game art ruling R48). */
  val PawnsPerSite = 6

  /** The columns a site's pawn row is cut into (game art ruling R69): a
    * pawn takes two, the upper row of three from the first and the lower
    * row of three from the second, half a place right of the upper. */
  private val PawnGridColumns = 7

  /** How far the lower row of pawns reaches up over the upper, as a share
    * of the pawn row's height (R69). */
  private val LowerPawnRise = 0.06

  /** The box a site's pawns stand in, on its card: two rows under its
    * warbands, the lower row starting right of the power
    * shield the card prints (game art ruling R69). */
  def sitePawnRow(column: Int, row: Int): MatRect =
    inFrame(column, row, 0.08, 0.255, 0.88, 0.575)

  /** Place `at` of a site's six pawn places (game art ruling R69), in
    * order: the upper row of three from the pawn row's left, then the
    * lower row of three, half a place right and reaching a little over
    * the upper. With three pawns or fewer, the upper row alone is used. */
  def sitePawnPlace(column: Int, row: Int, at: Int): MatRect =
    val pawns = sitePawnRow(column, row)
    val columnWidth = pawns.w / PawnGridColumns
    val perRow = PawnsPerSite / 2
    if at < perRow then
      MatRect(pawns.x + columnWidth * 2 * at, pawns.y, columnWidth * 2,
        pawns.h / 2)
    else
      val rise = pawns.h * LowerPawnRise
      MatRect(pawns.x + columnWidth * (2 * (at - perRow) + 1),
        pawns.y + pawns.h / 2 - rise, columnWidth * 2, pawns.h / 2 + rise)

  /** The most warband pieces a site shows: fewer warbands are drawn one
    * piece each, and this many or more as this many pieces and the count
    * (game art ruling R70, which rewrites R63). */
  val WarbandsDrawn = 3

  /** How far each warband piece after the first stands right of the one
    * before, in pieces: half, so it lies half under the next (R70). */
  private val WarbandStep = 0.5

  /** The gap before the count's chip and the chip's length, in pieces. */
  private val WarbandCountGap = 0.08
  private val WarbandCountLength = 1.22

  /** How many row heights a site's warband row is long: the pieces, then
    * the count's chip (game art ruling R70). */
  private val WarbandRowLength = (WarbandsDrawn - 1) * WarbandStep + 1 +
    WarbandCountGap + WarbandCountLength

  /** Where warband piece `at` stands in a site's warband row: a square of
    * the row's height, from the row's left, so a piece keeps its place
    * however many stand there (R70). */
  def siteWarbandPiece(column: Int, row: Int, at: Int): MatRect =
    val warbands = siteWarbandRow(column, row)
    MatRect(warbands.x + warbands.h * WarbandStep * at, warbands.y,
      warbands.h, warbands.h)

  /** Where the count's chip stands in a site's warband row: after the
    * last piece drawn, to the row's end (R70). */
  def siteWarbandCount(column: Int, row: Int): MatRect =
    val warbands = siteWarbandRow(column, row)
    val left = siteWarbandPiece(column, row, WarbandsDrawn - 1).right +
      warbands.h * WarbandCountGap
    MatRect(left, warbands.y, warbands.right - left, warbands.h)

  /** The row a site's warbands stand in: inside the card's top edge, a
    * fifth of its height, ending just left of the die the card prints
    * (site pieces ruling R70). It is as long as three pieces and the
    * count, however many stand there, so a piece keeps its place. */
  def siteWarbandRow(column: Int, row: Int): MatRect =
    val frame = siteFrame(column, row)
    val die = siteDefenseBadge(column, row)
    val height = frame.h * 0.21
    val width = height * WarbandRowLength
    MatRect(die.x - frame.w * 0.01 - width, frame.y + frame.h * 0.015,
      width, height)

  /** The corner a site's loose tokens stand in, where the card prints
    * its starting resources: inside its top edge, from its left to just
    * short of the warbands, as tall as their row (game art ruling R74).
    * Its size caps the tokens', so tokens set large on the zoomed-out
    * map never reach the warbands. */
  def siteTokenCorner(column: Int, row: Int): MatRect =
    val frame = siteFrame(column, row)
    val warbands = siteWarbandRow(column, row)
    val gap = frame.w * 0.01
    MatRect(frame.x + gap, warbands.y, warbands.x - gap - (frame.x + gap),
      warbands.h)

  /** Where the card prints its defense die, which the drawn site shows
    * as its defense badge (game art ruling R80). */
  def siteDefenseBadge(column: Int, row: Int): MatRect =
    onSiteCard(column, row, DieLeft, DieTop, DieRight, DieBottom)

  /** Where every site card prints its die, in the image's own pixels:
    * the same on all 24. */
  private val DieLeft = 666.0
  private val DieTop = 14.0
  private val DieRight = 754.0
  private val DieBottom = 102.0

  /** A site card's image, in its own pixels, and the shield it prints its
    * powers in at its lower left: the same on every site card
    * (`docs/catalog/asset-proportions.md`). The shield's red line, where
    * a card prints two powers side by side, and the line under the
    * Coast's ship, where an island prints "+2" below it. */
  private val SiteImageW = 770.0
  private val SiteImageH = 596.0
  private val ShieldLeft = 21.0
  private val ShieldRight = 160.0
  private val ShieldTop = 425.0
  private val ShieldSplitX = 90.0
  private val ShieldSplitY = 527.0

  /** A rectangle of a site card's image, on the mat: the image covers
    * the card's box, scaled to the box's width and trimmed evenly at the
    * top and the foot. */
  private def onSiteCard(column: Int, row: Int, left: Double, top: Double,
      right: Double, bottom: Double): MatRect =
    val card = siteCard(column, row)
    val scale = card.w / SiteImageW
    val trim = (SiteImageH * scale - card.h) / 2
    def y(value: Double): Double =
      card.y + math.max(0, math.min(card.h, value * scale - trim))
    MatRect(card.x + left * scale, y(top), (right - left) * scale,
      y(bottom) - y(top))

  /** Where a site card prints its starting resources, in the image's own
    * pixels: the same box on the five that print any (game art ruling
    * R76), with a little room round the drawn tokens. */
  private val PrintedResourcesLeft = 10.0
  private val PrintedResourcesTop = 10.0
  private val PrintedResourcesRight = 146.0
  private val PrintedResourcesBottom = 116.0

  /** The box the table covers over a site card's printed starting
    * resources, so the print never stands in for tokens taken. */
  def sitePrintedResources(column: Int, row: Int): MatRect =
    onSiteCard(column, row, PrintedResourcesLeft, PrintedResourcesTop,
      PrintedResourcesRight, PrintedResourcesBottom)

  /** The shield a site's card prints its powers in. */
  def sitePowerShield(column: Int, row: Int): MatRect =
    onSiteCard(column, row, ShieldLeft, ShieldTop, ShieldRight, SiteImageH)

  /** Where a power's kind stands when a card prints two side by side,
    * left first (game art ruling R55). */
  private val ShieldOrder = Vector("enduring", "mountain", "river", "coast")

  /** Each power's part of the shield, in the order of `kinds`. One power
    * takes the whole shield. An island's two are the Coast's ship above
    * and the Island's "+2" below; any other two stand left and right of
    * the shield's red line, in `ShieldOrder`. More than two, which no
    * card prints, share the shield left to right. */
  def sitePowerRegions(kinds: Vector[String], column: Int, row: Int)
      : Vector[MatRect] =
    def part(left: Double, top: Double, right: Double, bottom: Double) =
      onSiteCard(column, row, left, top, right, bottom)
    kinds match
      case Vector() => Vector.empty
      case Vector(_) => Vector(sitePowerShield(column, row))
      case Vector(_, _) if kinds.contains("island") =>
        kinds.map(kind =>
          if kind == "island" then
            part(ShieldLeft, ShieldSplitY, ShieldRight, SiteImageH)
          else part(ShieldLeft, ShieldTop, ShieldRight, ShieldSplitY))
      case Vector(_, _) =>
        def rank(kind: String): Int =
          Option(ShieldOrder.indexOf(kind)).filter(_ >= 0)
            .getOrElse(ShieldOrder.size)
        val leftFirst = rank(kinds(0)) <= rank(kinds(1))
        val left = part(ShieldLeft, ShieldTop, ShieldSplitX, SiteImageH)
        val right = part(ShieldSplitX, ShieldTop, ShieldRight, SiteImageH)
        if leftFirst then Vector(left, right) else Vector(right, left)
      case many =>
        val step = (ShieldRight - ShieldLeft) / many.size
        many.indices.toVector.map(at => part(ShieldLeft + at * step,
          ShieldTop, ShieldLeft + (at + 1) * step, SiteImageH))

  def cardSlot(column: Int, row: Int, slot: Int): MatRect =
    val frame = siteFrame(column, row)
    MatRect(frame.right + SlotGap + slot * (CardW + SlotGap), frame.y,
      CardW, CardH)

  /** A relic lies in a card slot, at its top. */
  def relicSlot(column: Int, row: Int, slot: Int): MatRect =
    cardSlot(column, row, slot).copy(h = CardW)

  /** The festival marker lying over a site's cards: a band across the
    * middle of its three slots, half a gap short of their ends, where a
    * denizen prints nothing (its name and marks are at its top, its tokens
    * at its foot). */
  def festivalMarker(column: Int, row: Int): MatRect =
    val first = cardSlot(column, row, 0)
    val last = cardSlot(column, row, SlotsPerSite - 1)
    val h = CardH * 0.18
    MatRect(first.x + SlotGap / 2, first.y + (CardH - h) / 2,
      last.right - first.x - SlotGap, h)

  /** A site's frame and its three slots together: one site's whole row. */
  def siteRow(column: Int, row: Int): MatRect =
    val frame = siteFrame(column, row)
    MatRect(frame.x, frame.y,
      cardSlot(column, row, SlotsPerSite - 1).right - frame.x, CardH)

  /** A site's row and the whole of its site card, which reaches past the
    * row by the frame's line: the row grown by that line on every side.
    * A box that shows one row alone takes this rectangle. */
  def siteRowWithCard(column: Int, row: Int): MatRect =
    val span = siteRow(column, row)
    MatRect(span.x - FrameLine, span.y - FrameLine, span.w + 2 * FrameLine,
      span.h + 2 * FrameLine)

  /** A region's discard pile: a card on its side, at the region's upper
    * right. */
  def discard(column: Int): MatRect =
    MatRect(FrameLeft(column) + 932, 80, CardH, CardW)

  /** The band for a region's name: from just left of its frames, where the
    * mat's lettering starts, to short of its discard, so the longest name
    * keeps one line at the glance size. */
  def regionName(column: Int): MatRect =
    MatRect(FrameLeft(column) - 25, 60, 900, 240)

  /** The chip under a region's name that prints the cost to travel from
    * it: from the boot to the cost of its farthest region. Its top meets
    * the name's band. */
  def regionTravelCosts(column: Int): MatRect =
    MatRect(FrameLeft(column) + 78, 300, 490, 86)

  /** The chip that prints the cost to search a region's discard, left of
    * the discard and level with the travel chip. */
  def regionSearchCost(column: Int): MatRect =
    MatRect(FrameLeft(column) + 705, 300, 170, 86)

  /** The chips over the Visions Drawn cells that print the world deck's
    * search cost: over the first cell, the next two and the last three. */
  val worldSearchCosts: Vector[MatRect] = Vector(MatRect(768, 1590, 177, 97),
    MatRect(983, 1590, 264, 97), MatRect(1278, 1590, 375, 97))

  val relicDeck: MatRect = MatRect(881, 1913, CardW, CardW)
  /** The world deck lies on its side, as the discards do. */
  val worldDeck: MatRect = MatRect(1278, 1913, CardH, CardW)
  val roundWheel: MatRect = MatRect(62, 1602, 642, 642)
  /** The tracker's line of text, in the clear band over the Cradle's foot. */
  val trackNote: MatRect = MatRect(71, 1500, 1790, 80)
  val visionCells: Vector[MatRect] =
    Vector(805.0, 1000.0, 1120.0, 1295.0, 1415.0, 1535.0)
      .map(x => MatRect(x, 1690, 103, 159))
  val visionsLabel: MatRect = MatRect(1680, 1650, 210, 150)

  val FavorBankSuits: Vector[String] =
    Vector("discord", "arcane", "order", "hearth", "beast", "nomad")
  private val BankCentre =
    Vector(2438.0, 2839.0, 3241.0, 3642.0, 4044.0, 4449.0)

  /** The suit's place in the row of banks, if it has one. */
  private def bankAt(suit: String): Option[Int] =
    Option(FavorBankSuits.indexOf(suit)).filter(_ >= 0)

  /** The circle the mat prints for a suit's favor: a square about it. */
  def favorBankCircle(suit: String): Option[MatRect] =
    bankAt(suit).map(at => MatRect(BankCentre(at) - 93, 2155 - 93, 186, 186))

  /** The suit's emblem the mat prints beside the circle: a square about
    * its ring, centred 151 px left of the circle's centre and 27 px
    * above it, radius 61. */
  def favorBankEmblem(suit: String): Option[MatRect] =
    bankAt(suit).map(at => MatRect(BankCentre(at) - 151 - 61, 2128 - 61, 122, 122))

  /** A suit's emblem and its bank circle, as one box. */
  def favorBank(suit: String): Option[MatRect] =
    bankAt(suit).map(at => MatRect(BankCentre(at) - 217, 2050, 310, 240))
