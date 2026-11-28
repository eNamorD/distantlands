package distantlands.server

import java.nio.file.{Files, Path}

/** The art layer's rules (game art design, "`ArtLayer`"). The suite pins
  * declarations; that an image covers its box and hides only that box's
  * printed content is covered by the browser check. */
class StylesheetArtSuite extends StylesheetText:
  test("the image fills its box, keeps its proportions and sizes nothing"):
    val image = rule(".art")
    Vector("position: absolute", "inset: 0", "width: 100%", "height: 100%",
      "object-fit: contain", "z-index: -1", "pointer-events: none")
      .foreach(part => assert(image.contains(part), part))

  test("a box holding an image isolates its stacking, so the image lies " +
      "over the box's fill and under everything else in it"):
    assert(artRules.contains(":has(> .art) { isolation: isolate; }"))

  /** Every box kind that answers for printed content of its own. */
  private val boxes =
    ".card-face, .card-hover-summary, .site, .deck-card, .mat-board, " +
      ".card-plate"

  test("printed content is hidden with opacity, by its nearest box"):
    assert(rule(".printed").contains("opacity: var(--printed-opacity, 1)"))
    assert(artRules.contains(s":is($boxes) { --printed-opacity: 1; }"))
    assert(artRules.contains(
      s":is($boxes).art-ready { --printed-opacity: 0; }"))

  test("the art layer hides nothing with display or visibility, and " +
      "moves nothing"):
    Vector("display: none", "visibility: hidden", "transition", "animation")
      .foreach(part => assert(!artRules.contains(part), part))

  test("no other rule sets a printed element's opacity"):
    val rules = """([^{}]+)\{([^{}]*)\}""".r
    val setters = rules.findAllMatchIn(uncommented).filter(found =>
      found.group(1).contains(".printed") &&
        found.group(2).contains("opacity")).map(_.group(1).trim).toVector
    assertEquals(setters, Vector(".printed", ".end-die-idle.printed",
      ".map-compact .card-header.printed > *,\n" +
        ".map-compact .card-header.printed > .card-emblems > *"))

  /** Opacity reaches nothing through an element with no box. On the
    * compact map a card's header and its emblems column are
    * `display: contents`, so their parts take the box's answer
    * themselves; found in the slice 1 browser check, where a ready card
    * on the zoomed-out map kept its drawn name over the image. */
  test("on the compact map a card header's parts hide with their box"):
    assert(css.contains(".map-compact .card-header { display: contents; }"))
    assert(css.contains(".map-compact .card-emblems { display: contents; }"))
    assert(rule(".map-compact .card-header.printed > *,\n" +
      ".map-compact .card-header.printed > .card-emblems > *")
      .contains("opacity: var(--printed-opacity, 1)"))

  /** A Vision's image is landscape and its back portrait. Whichever does
    * not match the box it is in is turned a quarter and sized to the
    * box: its width is the box's height. */
  test("a Vision's face is turned in its denizen box, and its back in " +
      "the overlay's landscape box"):
    val turned = rule(".card-face-vision:not(.card-face-down) > .art,\n" +
      ".card-face-vision > .card-hover-summary > .art")
    Vector("inset: auto", "top: 50%", "left: 50%",
      "width: calc(100% / (var(--ratio-denizen)))",
      "height: calc(100% * (var(--ratio-denizen)))",
      "transform: translate(-50%, -50%) rotate(-90deg)")
      .foreach(part => assert(turned.contains(part), part))
    val upright = rule(
      ".card-overlay-body > .card-face-vision:not(.card-face-down) > .art")
    Vector("inset: 0", "width: 100%", "height: 100%", "transform: none")
      .foreach(part => assert(upright.contains(part), part))
    val back = rule(
      ".card-overlay-body > .card-face-vision.card-face-down > .art")
    Vector("inset: auto", "top: 50%", "left: 50%",
      "width: calc(100% * (var(--ratio-denizen)))",
      "height: calc(100% / (var(--ratio-denizen)))",
      "transform: translate(-50%, -50%) rotate(-90deg)")
      .foreach(part => assert(back.contains(part), part))

  /** The declarations of every rule whose selector list names
    * `selector`. */
  private def rulesNaming(selector: String): Vector[String] =
    val rules = """([^{}]+)\{([^{}]*)\}""".r
    rules.findAllMatchIn(uncommented).filter(_.group(1).split(",")
      .exists(_.trim == selector)).map(_.group(2)).toVector

  test("the Settings button and Close wear the Control face, with the " +
      "touch size"):
    Vector(".settings-toggle", ".settings-close").foreach { selector =>
      val face = rulesNaming(selector).mkString(" ")
      Vector("background: var(--raised)", "border: 1px solid var(--brass-line)",
        "border-radius: 4px", "min-height: 30px", "min-height: 44px")
        .foreach(part => assert(face.contains(part), s"$selector $part"))
    }

  test("the settings dialog sits where the development panel does and " +
      "hides when hidden"):
    val panel = rule(".settings-panel")
    Vector("position: fixed", "z-index: 50", "right: 12px", "top: 48px")
      .foreach(part => assert(panel.contains(part), part))
    assert(rule(".settings-panel[hidden]").contains("display: none"))

  test("the switch is a full-width control of touch height; on, it wears " +
      "the selection colours; withheld, it dims"):
    val control = rule(".setting-switch")
    Vector("width: 100%", "min-height: 44px", "background: var(--raised)",
      "border: 1px solid var(--brass-line)")
      .foreach(part => assert(control.contains(part), part))
    val on = rule(""".setting-switch[aria-checked="true"]""")
    Vector("border-color: var(--selection)",
      "background: var(--selection-fill)")
      .foreach(part => assert(on.contains(part), part))
    assert(rule(""".setting-switch[aria-disabled="true"]""")
      .contains("opacity: 0.5"))

  test("a hidden reason takes no room"):
    assert(rule(".setting-reason[hidden]").contains("display: none"))

  /** The idle end die is printed and dimmed. `.printed` sets opacity
    * too, later in the sheet, so the dimming carries the art layer's
    * answer itself (slice 1 review). */
  test("the idle end die stays dimmed, and hides with the mat"):
    assert(rule(".end-die-idle.printed")
      .contains("opacity: calc(0.4 * var(--printed-opacity, 1))"))
    assert(css.indexOf(".end-die-idle.printed {") >
      css.indexOf(".printed { opacity"))
    assert(!css.contains(".end-die-idle { opacity"))
  test("a pile on its side turns its back a quarter, as a Vision is " +
      "turned, and sizes it to the pile"):
    val turned = rule(".mat-board .deck-sideways > .art")
    Vector("inset: auto", "top: 50%", "left: 50%",
      "width: calc(100% * (var(--ratio-denizen)))",
      "height: calc(100% / (var(--ratio-denizen)))",
      "transform: translate(-50%, -50%) rotate(-90deg)")
      .foreach(part => assert(turned.contains(part), part))

  test("a pile's count stays readable over its back"):
    val count = rule(".deck-card.art-ready > .pile-count")
    Vector("background: var(--chip-ground)", "border-radius",
      "box-shadow: 0 0 0 0.3em var(--chip-ground)")
      .foreach(part => assert(count.contains(part), part))
    // A ground that takes no room: the count's box is the same with art
    // and without (slice 2 browser check).
    assert(!count.contains("padding"))

  test("the mat's image fills the board"):
    assert(rule(".mat-board > .art").contains("object-fit: fill"))

  test("a plate is a positioned box, so its image fills it"):
    assert(rule(".card-plate:has(> .art)").contains("position: relative"))

  /** Found in the slice 2 browser check: a bank's own pill covered the
    * emblem and the circle the mat prints for it. */
  test("over the mat a favor bank drops its own pill"):
    val bank = rule(
      """.mat-board.art-ready .favor-bank:not([class*="board-option"])""")
    Vector("border-color: transparent", "background: none")
      .foreach(part => assert(bank.contains(part), part))

  /** Words on a site's art keep a ground (R34, rewritten by R51): opaque
    * Base, a fill and a shadow of one colour, so nothing moves. A piece's
    * picture has none. */
  test("what lies on a site's card or on the mat in play keeps a ground " +
      "over the art, without moving"):
    val tokens = rule(".site.art-ready .site-tokens")
    // Opaque Base, not the name band's translucent fill: the black
    // player's colour measured 4.17 : 1 on the translucent ground over
    // white art; on Base every player colour is 6.6 : 1 or better.
    Vector("background: var(--chip-ground)", "box-shadow: 0 0 0 3px var(--chip-ground)",
      "border-radius: 3px").foreach(part =>
      assert(tokens.contains(part), part))
    // A pawn's name and a force's count each have a chip (R72, which
    // rewrites R61); the pieces have none and are outlined instead.
    val words = rule(".site.art-ready :is(.pawn-name, .site-force-count)")
    Vector("background: var(--chip-ground)",
      "box-shadow: 0 0 0 0.15em var(--chip-ground)",
      "text-shadow: var(--chip-text-edge)", "color: var(--cream-bright)")
      .foreach(part => assert(words.contains(part), part))
    Vector(tokens, words).foreach(ground =>
      Vector("padding", "margin", "width", "height", "border:").foreach(
        part => assert(!ground.contains(part), part)))
    // The pawn's own layer stays, painted only by a decision's fill.
    val layer = rule(".mat-board .pawn-ground")
    Vector("position: absolute", "inset: 0", "z-index: -1",
      "border-radius: inherit").foreach(part =>
      assert(layer.contains(part), part))
    assert(rule(""".mat-board .pawn[class*="board-option"] > .pawn-ground""")
      .contains("inset: var(--option-ring)"))
    // No art rule paints a piece, its row, its force or its ground.
    Vector(".site.art-ready .site-pawns", ".site.art-ready .pawn {",
      ".site.art-ready .pawn:not(", ".site.art-ready .pawn-piece {",
      ".site.art-ready .site-warbands", ".site.art-ready .pawn-ground",
      ".site.art-ready .site-force {", ".site.art-ready .pawn:is(")
      .foreach(gone => assert(!css.contains(gone), gone))
    // The tracker's lines are chips on Base over the mat (R41): the
    // owner could not read them through a halo.
    val line = rule(".mat-board.art-ready .track-note > p")
    Vector("background: var(--chip-ground)", "box-shadow: 0 0 0 0.25em var(--chip-ground)",
      "border-radius: 0.2em").foreach(part =>
      assert(line.contains(part), part))
    Vector("padding", "margin", "width", "height").foreach(part =>
      assert(!line.contains(part), part))
    assert(!css.contains("text-shadow: 0 0 3px var(--base)"))

  test("a pile on the mat that holds an image is a positioned box"):
    assert(rule(".mat-board .deck-card:has(> .art)")
      .contains("position: relative"))

  /** A glyph keeps its svg and holds its image inside it (R22). */
  test("a ready glyph hides its sprite, and a ready restriction banner " +
      "its drawn parts but not its chain"):
    assert(rule(".token-glyph.art-ready > use").contains("opacity: 0"))
    assert(rule(".restriction-mark.art-ready > " +
      ":not(.art, .restriction-mark-chain)").contains("opacity: 0"))

  test("a pawn's drawn disc hides under its picture and keeps its room"):
    assert(rule(".pawn-piece.art-ready::before").contains("opacity: 0"))
    val piece = rule(".mat-board .pawn-piece")
    Vector("position: relative", "width: 100%", "height: 36.5cqh")
      .foreach(part => assert(piece.contains(part), part))
    assert(rule(".mat-board .pawn-piece::before")
      .contains("background: currentColor"))

  test("the black pawn and the black warband get a light edge (R27)"):
    val edge = rule(""".token-warband > .art[href$="warband-black.png"],""" +
      "\n" + """.pawn-piece > .art[src$="pawn-black.png"]""")
    assert(edge.contains("filter: drop-shadow(0 0 1px var(--cream))"))
    // On a site every piece is outlined along its shape instead (R72,
    // which rewrites R66): four hard shadows, Bright Cream, and the
    // Empire's in gold. The outline's rule outranks the light edge.
    val outline = rule(".site.art-ready :is(.pawn-piece, .site-force) .art")
    Vector("drop-shadow(var(--edge) 0 0 var(--edge-colour))",
      "drop-shadow(calc(var(--edge) * -1) 0 0 var(--edge-colour))",
      "drop-shadow(0 var(--edge) 0 var(--edge-colour))",
      "drop-shadow(0 calc(var(--edge) * -1) 0 var(--edge-colour))")
      .foreach(part => assert(outline.contains(part), part))
    assert(rule(".site.art-ready .pawn-piece > .art")
      .contains("--edge-colour: var(--cream-bright)"))
    assert(rule(".site.art-ready .site-force .art")
      .contains("--edge-colour: var(--cream-bright)"))
    assert(rule(".site.art-ready .site-force.force-empire .art")
      .contains("--edge-colour: var(--empire-edge)"))
    assert(css.contains("--empire-edge: var(--token-favor);"))
    // Drawn, a site's warband glyph wears the same outline (R79), so
    // the pieces part from each other and from the card.
    val drawn = rule(".site:not(.art-ready) .site-force > .token-warband")
    Vector("--edge: 2.4cqh", "--edge-colour: var(--cream-bright)",
      "drop-shadow(var(--edge) 0 0 var(--edge-colour))",
      "drop-shadow(0 calc(var(--edge) * -1) 0 var(--edge-colour))")
      .foreach(part => assert(drawn.contains(part), part))
    assert(rule(".site:not(.art-ready) .site-force.force-empire > " +
      ".token-warband").contains("--edge-colour: var(--empire-edge)"))
    assertEquals(css.split("black.png", -1).length - 1, 2)

  /** The pieces on a site are a share of the site at every zoom (R48 to
    * R52): each row is a container of its own size, and every length in
    * it is a share of the row. No rule sets a piece against the map's
    * scale or the glance size. */
  test("a site's pieces are sized as shares of their rows, at every zoom"):
    val pawns = rule(".mat-board .site-pawns")
    // Two rows of three on seven columns (R69): a pawn takes two, the
    // lower row starts at the second, and the box is MatLayout's.
    Vector("container-type: size", "display: grid",
      "grid-template-columns: repeat(7, 1fr)",
      "grid-template-rows: repeat(2, 1fr)").foreach(part =>
      assert(pawns.contains(part), part))
    val pawn = rule(".mat-board .pawn")
    Vector("grid-row: 1", "flex-direction: column", "font-size: 10cqh")
      .foreach(part => assert(pawn.contains(part), part))
    Vector(1 -> "1 / 3", 2 -> "3 / 5", 3 -> "5 / 7", 4 -> "2 / 4",
      5 -> "4 / 6", 6 -> "6 / 8").foreach { (at, columns) =>
      assert(rule(s".mat-board .pawn:nth-child($at)")
        .contains(s"grid-column: $columns"), at.toString)
    }
    assert(rule(".mat-board .pawn:nth-child(n+4)").contains("grid-row: 2"))
    val layout = Files.readString(Path.of("frontend", "src", "main", "scala",
      "distantlands", "frontend", "MatLayout.scala"))
    assert(layout.contains("val PawnGridColumns = 7"))
    val name = rule(".mat-board .pawn-name")
    Vector("overflow: hidden", "text-overflow: ellipsis",
      "white-space: nowrap").foreach(part => assert(name.contains(part), part))
    assert(rule(".mat-board .site-warbands").contains("container-type: size"))
    // R74: the loose tokens are capped by their corner, whatever the
    // glance size asks for, so they never reach the warbands.
    // R77: the name's band starts right of the power shield, as the card
    // prints it, and holds the requirement at its right (R78).
    val band = rule(".mat-board .site-name-band")
    Vector("left: calc(var(--face-left) + var(--shield-reach, 0%))",
      "width: calc(var(--face-w) - var(--shield-reach, 0%))",
      "display: flex", "flex-wrap: wrap-reverse")
      .foreach(part => assert(band.contains(part), part))
    assert(rule(".site.art-ready .site-name-band").contains("background: none"))
    val siteName = rule(".mat-board .site-name")
    Vector("text-align: left", "text-overflow: ellipsis")
      .foreach(part => assert(siteName.contains(part), part))
    assert(!siteName.contains("position: absolute"))
    // R81: the band's words are a share of the band at every zoom, so the
    // name and the requirement keep one line however far out the map is.
    assert(band.contains("container-type: inline-size"))
    assert(siteName.contains("font-size: 6.4cqw"))
    assert(rule(".mat-board .site-footer").contains("font-size: 5.2cqw"))
    assert(!css.contains(".map-compact .mat-board .site-name"))
    // R80: the defense is a badge where the card prints its die, a die's
    // outline of the defense colour holding the count, at every zoom; the
    // dice stay what assistive technology reads.
    assert(rule(".mat-board .site-defense").contains("clip-path: inset(50%)"))
    val badge = rule(".mat-board .site-defense-short")
    Vector("container-type: size", "background: var(--die-defense)",
      "clip-path: polygon(").foreach(part => assert(badge.contains(part), part))
    assert(rule(".mat-board .site-defense-short > .site-defense-count")
      .contains("font-size: 62cqh"))
    assert(rule(".mat-board .site-defense-short > .token-glyph")
      .contains("display: none"))
    assert(!css.contains(".map-tiny .mat-board .site-defense"))
    // R82: a label takes two lines, and a lone power's part is the
    // shield's shape.
    val label = rule(".mat-board .site-power > .printed")
    Vector("-webkit-line-clamp: 2", "white-space: normal")
      .foreach(part => assert(label.contains(part), part))
    assert(rule(".mat-board .site-power:only-child")
      .contains("border-radius:"))
    // R83: a drawn face takes a little of its site's tint.
    assert(rule(".site-face").contains(
      "color-mix(in srgb, var(--site-tint, var(--site)) 18%, var(--site))"))
    assert(rule(".mat-board .site-token-corner").contains("container-type: size"))
    assert(rule(".mat-board .site-token-corner > .site-tokens").contains(
      "font-size: min(var(--glance-text, 1em), 60cqh, 24cqw)"))
    val force = rule(".mat-board .site-force")
    assert(force.contains("font-size: 55cqh"))
    // Up to three pieces, each after the first half under the one before
    // (R70): two row heights, and the count's chip, in a row 3.3 long.
    assert(!force.contains("gap"))
    assert(rule(".mat-board .site-force > .token-warband + .token-warband")
      .contains("margin-left: -50cqh"))
    assert(layout.contains("private val WarbandRowLength = 3.3"))
    assert(!force.contains("wrap"))
    val warband = rule(".mat-board .site-force > .token-warband")
    Vector("width: 100cqh", "height: 100cqh")
      .foreach(part => assert(warband.contains(part), part))
    // R50: the name is hidden from sight on the tiny map alone.
    assert(rule(".map-tiny .mat-board .pawn-name")
      .contains("clip-path: inset(50%)"))
    assert(!css.contains(".map-compact .mat-board .pawn"))
    // The old forms and their steps against the glance size are gone.
    Vector(".pawn-dot", ".pawn-long", ".pawn-initial", ".site-forces",
      ".site-powers", ".map-tiny .mat-board .site-pawns",
      ".map-compact .mat-board .site-pawns").foreach(gone =>
      assert(!css.contains(gone), gone))
    val sized = """(?s)\.(?:pawn|pawn-piece|pawn-name|site-force|""" +
      """site-warbands|site-pawns)[^{}]*\{[^{}]*(glance|map-scale)"""
    assert(sized.r.findFirstIn(uncommented).isEmpty)

  test("the Visions Drawn marker, the Usurper's mark and the festival " +
      "plate hide what they draw when their picture is ready"):
    assert(rule(".vision-marker.art-ready::after").contains("opacity: 0"))
    val limiter = rule(".round-tracker .limiter-marker.art-ready,\n" +
      ".round-tracker .limiter-marker.art-ready + .limiter-diamond")
    assert(limiter.contains("fill: transparent"))
    assert(limiter.contains("stroke: transparent"))
    assert(rule(".festival-plate-printed.art-ready > :not(.art)")
      .contains("opacity: 0"))

  /** A site's powers are buttons on the shield the card prints (R53,
    * R54): drawn, each is an outlined box with its label, cut where it
    * does not fit; over the site's art the outline goes with the print
    * and nothing else is painted, so the print shows through. The hit
    * area is the button's box alone. */
  test("a power button is its part of the shield: outlined when drawn, " +
      "clear over the art"):
    val drawn = rule(".mat-board .site-power")
    Vector("border: 1px solid var(--line)", "overflow: hidden",
      "padding: 0 3cqw", "font-size: 15cqh")
      .foreach(part => assert(drawn.contains(part), part))
    assert(rule(".mat-board .site-shield").contains("container-type: size"))
    val label = rule(".mat-board .site-power > .printed")
    Vector("overflow: hidden", "-webkit-line-clamp: 2")
      .foreach(part => assert(label.contains(part), part))
    assertEquals(rule(".site.art-ready .site-power").replaceAll("\\s+", " "),
      ".site.art-ready .site-power { border-color: transparent; ")
    val ring = rule(".mat-board .site-power:is(:hover, :focus-visible)")
    assert(ring.contains("outline: var(--option-ring) solid " +
      "var(--cream-focus)"))
    // No pseudo-element or padding box grows the target past the print.
    assert(!css.contains(".site-power::"))
    assert(!rule(".site-power").contains("min-width"))
    // The drawn name's band starts right of the shield (R77).
    assert(rule(".mat-board .site-name-band").contains(
      "left: calc(var(--face-left) + var(--shield-reach, 0%))"))

  /** The mat's cost strips: dark chips like the mat's, whose glyphs and
    * numbers are a share of the chip at every zoom, so they keep the place
    * the mat prints them in. */
  test("the mat's cost strips are chips whose contents scale with them"):
    val strip = rule(".mat-board :is(.travel-costs, .search-cost)")
    Vector("display: flex", "container-type: size", "align-items: center")
      .foreach(part => assert(strip.contains(part), part))
    assert(rule(".mat-board .cost-number").contains("font-size: 88cqh"))
    assert(rule(".mat-board .search-cost").contains("justify-content: center"))
    assert(rule(".mat-board .cost-emblem").contains("height: 80cqh"))

  /** The review's finding: the requirement's footer spanned the face's
    * width over the name band and covered the top third of every power
    * button on a site with a requirement. The footer has no action: it
    * takes no pointer, and it stands in the name's band (R78), which
    * starts right of the shield (R77). */
  test("the requirement's footer does not cover the power shield"):
    val footer = rule(".mat-board .site-footer")
    Vector("pointer-events: none", "flex: none")
      .foreach(part => assert(footer.contains(part), part))
    assert(!footer.contains("position"), footer)
    assert(rule(".mat-board .site-name-band").contains(
      "left: calc(var(--face-left) + var(--shield-reach, 0%))"))

  /** The review's finding: on the tiny map a cost badge moved to the
    * face's left foot, over the shield. It starts right of the shield's
    * reach and keeps inside the row. */
  test("on the tiny map a cost badge starts right of the power shield"):
    val badge = rule(".map-tiny .mat-board .site > .target-detail-badge")
    Vector("left: calc(var(--face-left) + var(--shield-reach, 0%))",
      "max-width: calc(100% - var(--shield-reach, 0%))", "right: auto")
      .foreach(part => assert(badge.contains(part), part))

  /** Over the mat an empty slot's dashed line was lost (R44). */
  test("an empty card slot shows on the mat, and an offered one keeps " +
      "its ring"):
    val slot = rule(
      """.mat-board.art-ready .card-slot-empty:not([class*="board-option"])""")
    Vector("border-color: var(--cream-bright)",
      "box-shadow: inset 0 0 0 calc(2px / var(--map-scale, 1)) var(--base)")
      .foreach(part => assert(slot.contains(part), part))
    // One pixel on the board is a sixth of one on a phone's screen at
    // Fit, so the line's width follows the map's scale, with art on and
    // off alike (R44). The slot's box is border-box: it does not grow.
    // The owner asked for both lines twice as thick (R64).
    assert(rule(".mat-board .card-slot-empty")
      .contains("border-width: calc(2px / var(--map-scale, 1))"))
    Vector("padding", "margin", "width", "height").foreach(part =>
      assert(!slot.contains(part), part))

  test("an empty pile on a ready mat drops its fill, so the mat's slot " +
      "shows (R21)"):
    val empty = rule(".mat-board.art-ready .deck-card.pile-empty")
    Vector("border-color: transparent", "background: none")
      .foreach(part => assert(empty.contains(part), part))

  test("a die face's crop is a square as tall as its chip, centred, " +
      "showing only the face; the chip keeps its size (R25)"):
    val chip = rule(".die-face:has(> .art-crop)")
    assert(chip.contains("position: relative"))
    val crop = rule(".art-crop")
    Vector("position: absolute", "top: 0", "bottom: 0", "left: 50%",
      "aspect-ratio: 1", "overflow: hidden", "transform: translateX(-50%)")
      .foreach(part => assert(crop.contains(part), part))
    val sheet = rule(".art-crop > .art")
    Vector("z-index: auto", "max-width: none", "object-fit: fill",
      "right: auto", "bottom: auto")
      .foreach(part => assert(sheet.contains(part), part))
    // The glyphs hide; the doubler's own "×2" too, since its side of the
    // sheet prints it.
    assert(rule(".die-face.art-ready > svg").contains("opacity: 0"))
    assert(rule(".die-face.art-ready").contains("color: transparent"))
    Vector("width", "height", "padding", "margin").foreach(part =>
      assert(!rule(".die-face.art-ready").contains(part), part))

  /** The title files are the landscape card stored on its side (seen in
    * the slice 3 browser check), so the image is turned a quarter and
    * fitted to the plate, which keeps its ratio (R28). */
  test("the title's image is turned upright and fitted to its plate"):
    val title = rule(".card-plate-oathkeeper-title > .art")
    Vector("inset: auto", "top: 50%", "left: 50%",
      "width: calc(100% / (var(--ratio-oathkeeper-title)))",
      "height: calc(100% * (var(--ratio-oathkeeper-title)))",
      "transform: translate(-50%, -50%) rotate(-90deg)")
      .foreach(part => assert(title.contains(part), part))

  /** `.art` gives every image the whole of its box, and a stylesheet
    * outranks an SVG size attribute: an SVG image with a size of its own
    * must set it as an inline style (`ArtLayer.attachMark`). The slice 3
    * review saw the Usurper's piece drawn as large as the wheel. Glyph
    * images want the whole glyph and need nothing more. */
  test("no art rule but the layer's own sizes an image, so an inline " +
      "size is the only override"):
    val rules = """([^{}]+)\{([^{}]*)\}""".r
    val sizing = rules.findAllMatchIn(uncommented).filter(found =>
      found.group(1).split(",").exists(_.trim.endsWith(".art")) &&
        """(?<![-\w])(width|height)\s*:""".r.findFirstIn(found.group(2))
          .nonEmpty).map(_.group(1).trim.replaceAll("\\s+", " ")).toVector
    assertEquals(sizing, Vector(".art",
      ".card-face-vision:not(.card-face-down) > .art, " +
        ".card-face-vision > .card-hover-summary > .art",
      ".card-overlay-body > .card-face-vision:not(.card-face-down) > .art",
      ".card-overlay-body > .card-face-vision.card-face-down > .art",
      ".mat-board .deck-sideways > .art",
      ".card-plate-oathkeeper-title > .art"))
    val source = Files.readString(Path.of("frontend", "src", "main", "scala",
      "distantlands", "frontend", "ArtLayer.scala"))
    assert(source.contains(
      """s"width: ${width}px; height: ${height}px;""""))

  test("an empty pile's count keeps its ground on a ready mat"):
    val count = rule(
      ".mat-board.art-ready .deck-card.pile-empty > .pile-count")
    Vector("background: var(--chip-ground)", "border-radius: 0.3em",
      "box-shadow: 0 0 0 0.3em var(--chip-ground)")
      .foreach(part => assert(count.contains(part), part))
    assert(!count.contains("padding"))

  /** The round marker (R40): one new colour, named once. Over a ready
    * mat the current wedge keeps its border and drops its fill, which
    * would hide the wedge the mat prints. */
  test("the round marker is silver, and over the mat the current wedge " +
      "is a border alone"):
    assertEquals(css.split("--round-marker:", -1).length - 1, 1)
    assert(rule(".round-marker").contains("fill: var(--round-marker)"))
    val current = rule(".mat-board.art-ready .round-current")
    assert(current.contains("fill: none"))
    assert(!current.contains("stroke"))
    assert(rule(".round-current").contains("stroke: var(--cream-bright)"))

  /** The frontend's renderer sources, read from disk as the stylesheet
    * is: the frontend's own test runner has no file access. */
  private val rendererSources: String =
    val folder = Path.of("frontend", "src", "main", "scala", "distantlands",
      "frontend")
    val listing = Files.list(folder)
    try
      import scala.jdk.CollectionConverters.*
      listing.iterator().asScala.filter(_.toString.endsWith(".scala"))
        .map(Files.readString(_)).mkString("\n")
    finally listing.close()

  /** Every class a renderer gives an element together with `printed`:
    * the other words of each string literal that holds the word, with a
    * `$`{...}` interpolation cut to the stem before it. An element marked
    * with `classList.add("printed")` writes no such literal, so its
    * classes are listed by hand below; add a class there when a renderer
    * marks an element that way. */
  private val printedTogetherWith: Set[String] =
    val literal = "\"([^\"\\n]*\\bprinted\\b[^\"\\n]*)\"".r
    val written = literal.findAllMatchIn(rendererSources)
      .flatMap(_.group(1).replaceAll("\\$\\{[^}]*\\}", " ").split("\\s+"))
      .map(_.stripSuffix("-")).filter(word =>
        word.matches("[a-z][a-z0-9-]*") && word != "printed").toSet
    // The favor bank's suit glyph (`WorldBoardRenderer.favorBanks`).
    written ++ Set("token-glyph")

  /** `.printed`'s opacity is the art layer's. A rule that sets opacity on
    * an element that is also printed would win or lose against it by
    * source order, so it must carry the layer's answer itself, by
    * multiplying with `--printed-opacity`. The slice 1 review found the
    * idle end die undimmed for want of this. */
  test("every opacity rule on a class drawn together with printed " +
      "multiplies by the art layer's answer"):
    assert(printedTogetherWith("end-die-idle"), printedTogetherWith)
    assert(printedTogetherWith("card-header"), printedTogetherWith)
    val rules = """([^{}]+)\{([^{}]*)\}""".r
    val setsOpacity = """(?<![-\w])opacity\s*:""".r
    val offenders = rules.findAllMatchIn(uncommented).filter { found =>
      val declarations = found.group(2)
      setsOpacity.findFirstIn(declarations).nonEmpty &&
        !declarations.contains("var(--printed-opacity") &&
        found.group(1).split(",").exists { selector =>
          // The selector's subject: its last compound.
          val subject = selector.trim.split("""[\s>+~]+""").last
          """\.([a-z][a-z0-9-]*)""".r.findAllMatchIn(subject)
            .exists(name => printedTogetherWith(name.group(1)))
        }
    }.map(_.group(1).trim).toVector
    assertEquals(offenders, Vector.empty)

  /** The classes `BoardOptions` can mark as an option (`decorate`,
    * `control`, `card`): a site's row, a pawn, a favor bank, a pile's
    * body, a card or banner face, a card slot and a player's summary. A
    * marked element shows its state with `border-color`, `box-shadow` and
    * `background` (`.board-option` and its states, one class each), so a
    * heavier art rule that sets one of them on such an element would wipe
    * the ring, the hover glow and the selected fill. Add a class here
    * when a renderer starts marking it. */
  private val optionTargets = Set("site", "pawn", "favor-bank", "deck-body",
    "card-face", "banner-face", "card-slot-empty", "player-summary")

  /** The slice 2 review found a pawn offered as a target with no ring
    * over site art: the ground under live state had been set on the pawn
    * itself. */
  test("no art rule paints an element a decision can mark, unless it " +
      "leaves marked ones alone"):
    val rules = """([^{}]+)\{([^{}]*)\}""".r
    val paints = """(?<![-\w])(background|box-shadow|border-color)\s*:""".r
    val block = artRules.replaceAll("(?s)/\\*.*?\\*/", "")
    val offenders = rules.findAllMatchIn(block).filter { found =>
      paints.findFirstIn(found.group(2)).nonEmpty &&
        found.group(1).split(",(?![^(]*\\))").exists { selector =>
          val subject = selector.trim.split("""[\s>+~]+(?![^(]*\))""").last
          // What a `:has()` names is a descendant, not the subject.
          val own = subject.replaceAll(""":has\([^)]*\)""", "")
          !subject.contains(""":not([class*="board-option"])""") &&
            """\.([a-z][a-z0-9-]*)""".r.findAllMatchIn(own)
              .exists(name => optionTargets(name.group(1)))
        }
    }.map(_.group(1).trim).toVector
    assertEquals(offenders, Vector.empty)

  /** Everything the art layer does to the page stands in one block, so a
    * reader, and these guards, see all of it. A stray edit once added a
    * site to three card rules outside it. */
  test("no rule outside the art block names art-ready, and the box list " +
      "stands only in the two rules that set the printed opacity"):
    val from = css.indexOf("/* The host's art, laid")
    val to = css.indexOf("/* Document level, above .game-pane", from)
    val outside = css.substring(0, from) + css.substring(to)
    assert(!outside.contains("art-ready"))
    assert(!outside.contains("--printed-opacity"))
    assertEquals(css.split(java.util.regex.Pattern.quote(s":is($boxes)"), -1)
      .length - 1, 2)
    // No shorter list of the same boxes hides in another rule.
    assertEquals(css.split(java.util.regex.Pattern.quote(
      ":is(.card-face, .card-hover-summary, .site"), -1).length - 1, 2)


  /** R73: a card's image covered the ring drawn inside it, so an offered
    * card was hard to find. The ring is drawn over the image, twice as
    * wide, under the badge, and a line and a glow stand outside at rest. */
  test("an offered card's ring lies over its image, with a line and a " +
      "glow outside it"):
    val layer = rule(".card-face.board-option::after")
    Vector("position: absolute", "inset: 0", "z-index: 1",
      "pointer-events: none",
      "box-shadow: inset 0 0 0 calc(var(--option-ring) * 2) var(--option-line)")
      .foreach(part => assert(layer.contains(part), part))
    val outside = rule(".card-face.board-option")
    Vector("0 0 0 var(--option-ring) var(--option-line)",
      "var(--option-glow)").foreach(part => assert(outside.contains(part), part))
    assert(rule(".card-face.board-option-unavailable::after")
      .contains("content: none"))
    // The pick's badge lies over the ring's layer.
    assert(rule(".card-face.board-option-selected::before, " +
      ".site.board-option-selected::before,\n" +
      ".card-face.board-option-locked::before, " +
      ".site.board-option-locked::before,\n" +
      ".card-face.board-option-played::before, " +
      ".site.board-option-played::before").contains("z-index: 2"))

  /** R68: no lineage is purple, so purple is the Empire's alone and its
    * glyph needs no ring (rewrites the game art slice 1 ruling R7). */
  test("the Empire's warband glyph wears no ring"):
    assert(!css.contains(".force-empire .token-warband"))

  /** R76: over art, a site card's printed starting resources lie under a
    * frosted plate, so the print never stands in for tokens taken. With
    * art off the table draws the card, which prints none, and the cover
    * draws nothing. The blur is a share of the cover, so it hides the
    * print at every zoom. */
  test("a site card's printed starting resources are frosted over art " +
      "only"):
    val cover = rule(".mat-board .site-print-cover")
    Vector("pointer-events: none", "container-type: size")
      .foreach(part => assert(cover.contains(part), part))
    Vector("background", "filter").foreach(part =>
      assert(!cover.contains(part), part))
    val frosted = rule(".site.art-ready .site-print-cover::before")
    Vector("backdrop-filter: blur(", "cqh)", "var(--chip-ground)")
      .foreach(part => assert(frosted.contains(part), part))
    assert(artRules.contains(".site.art-ready .site-print-cover::before"))
