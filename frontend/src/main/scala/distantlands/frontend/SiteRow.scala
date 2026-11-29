package distantlands.frontend

import distantlands.protocol.art.ArtCatalog
import org.scalajs.dom
import MatPlacement.place
import ServerUiSupport._
import CardInspection.Request

/** A site's row on the mat (`CONTEXT.md`): its card, and everything the
  * card prints or holds in play, each part placed where `MatLayout` puts it
  * in the row as it is built. The world mat and the Chronicle Details Atlas
  * draw it.
  *
  * What stands on the card in play follows game art rulings R48 to R55:
  * each row of pieces is a box `MatLayout` places on the card, and every
  * length inside it is a share of that box, so a piece is the same share of
  * its site at every zoom, with art on and off. The markup is the same in
  * both; art adds its own nodes alone. */
private[frontend] object SiteRow:
  /** What a site asks of a player, which is never both at once: a site is
    * either buildable or plunderable, and the rules give no site both.
    */
  private enum SiteRequirement:
    case Forge(favor: Int, secrets: Int)
    case Recover(difficulty: Int)

  /** `site`'s row, the `article.site` placed at row `row` of mat column
    * `column` inside `within`, holding the pawns `value` puts on it. The
    * world mat passes the mat; the Chronicle Details Atlas passes the row
    * with its whole card, so the row fills a box of that ratio. `links`
    * opens the site's powers; `options` marks what the parked decision
    * offers. */
  def render(value: GameProjection, site: GameSite, column: Int, row: Int,
      within: MatRect, options: BoardOptions, links: SitePowerLinks)
      : dom.Element =
    val rowRect = MatLayout.siteRow(column, row)
    val faceRect = MatLayout.siteCard(column, row)
    def placed[E <: dom.Element](node: E, rect: MatRect): E =
      place(node, rect, rowRect)
    val control = place(element("article", "site site-readonly"), rowRect,
      within)
    control.setAttribute("aria-label", site.label)
    // The site's words are laid over its face, so the stylesheet needs
    // the face's extent in the row.
    val faceBox = faceRect.percentOf(rowRect).toMap
    val style = control.asInstanceOf[dom.html.Element].style
    style.setProperty("--face-left", faceBox("left"))
    style.setProperty("--face-w", faceBox("width"))
    // The face reaches past the row's foot by the frame's line; the name
    // band stands at the face's foot, not the row's.
    style.setProperty("--face-bottom", MatRect(0, 0, 1,
      rowRect.bottom - faceRect.bottom).percentOf(MatRect(0, 0, 1, rowRect.h))
      .toMap.apply("height"))
    val siteKeys = Vector(BoardOptionViews.key("site", site.siteId))
    options.decorate(control, siteKeys)
    // The card itself: drawn wherever its image is missing.
    val face = placed(element("div", "site-face"), faceRect)
    face.setAttribute("aria-hidden", "true")
    SiteTints.of(site.label).foreach(tint =>
      face.asInstanceOf[dom.html.Element].style.setProperty("--site-tint", tint))
    control.appendChild(face)
    // The image fills the face; the site's printed words lie in the row,
    // so the row is the box that turns ready.
    ArtLayer.attach(face, ArtCatalog.cardFace(site.label), Some(control))
    // The starting resources the card prints, covered under the live
    // tokens (game art ruling R76). The stylesheet shows it over art only.
    if site.printsStartingResources then
      val cover = placed(element("div", "site-print-cover"),
        MatLayout.sitePrintedResources(column, row))
      cover.setAttribute("aria-hidden", "true")
      control.appendChild(cover)
    control.appendChild(placed(tokenCorner(site),
      MatLayout.siteTokenCorner(column, row)))
    control.appendChild(defense(site))
    // The defense badge stands where the card prints its die (R80).
    control.appendChild(placed(defenseBadge(site),
      MatLayout.siteDefenseBadge(column, row)))
    // The name and the requirement share the band the card prints at its
    // foot, right of the power shield (game art rulings R77 and R78). The
    // cost badge follows, so it lies over the band.
    val band = element("div", "site-name-band")
    band.appendChild(text("span", "site-name printed", site.label))
    band.appendChild(footer(site))
    control.appendChild(band)
    // What reaching this site costs, or why it cannot be reached, comes
    // from the decision that offers it.
    WorldBoardRenderer.badged(control, siteKeys, options)
    // The pieces in play, each row at its place on the card, and the
    // shield the card prints its powers in.
    val pawns = value.pawnLocations.filter(_.siteId == site.siteId)
      .map(at => pawn(value, at.playerId, options))
    control.appendChild(placed(pawnRow(pawns, column, row),
      MatLayout.sitePawnRow(column, row)))
    control.appendChild(placed(warbandRow(site, column, row),
      MatLayout.siteWarbandRow(column, row)))
    val shield = MatLayout.sitePowerShield(column, row)
    control.appendChild(placed(powerShield(site, links, column, row), shield))
    // The drawn name starts right of the shield, as the card prints it:
    // how far the shield reaches into the face, as a share of the row.
    style.setProperty("--shield-reach", MatRect(0, 0,
      shield.right - faceRect.x, 1).percentOf(MatRect(0, 0, rowRect.w, 1))
      .toMap.apply("width"))
    control.appendChild(cards(site, options, links, column, row,
      rowRect))
    // Last, so it lies over the cards.
    if site.festival then
      val marker = MatLayout.festivalMarker(column, row)
      control.appendChild(placed(FestivalMarker.band(marker,
        links.festivalGrid), marker))
    control

  /** What the site holds loose, in the corner where its card prints its
    * starting resources (game art ruling R74). Present when empty, since
    * the corner's size caps the tokens'. */
  private def tokenCorner(site: GameSite): dom.Element =
    val tokens = element("span", "site-tokens")
    if site.looseFavor > 0 then
      siteToken("favor", site.looseFavor).foreach(tokens.appendChild)
    if site.looseSecrets > 0 then
      siteToken("secret", site.looseSecrets).foreach(tokens.appendChild)
    val corner = element("span", "site-token-corner")
    corner.appendChild(tokens)
    corner

  private def siteToken(token: String, count: Int): Vector[dom.Element] =
    Vector(RulesTextRenderer.piece(token),
      text("span", "site-token-count", count.toString))

  /** The defense as dice, which assistive technology reads. Dice rather
    * than a number because defense is rolled, and no site in the catalog
    * exceeds two. An undefended site says so in words, since no die at all
    * would read as missing information. */
  private def defense(site: GameSite): dom.Element =
    val node = element("span", "site-defense printed")
    node.setAttribute("aria-label", s"Defense ${site.defense}")
    if site.defense == 0 then
      node.appendChild(text("span", "site-defense-none", "0"))
    else (0 until site.defense)
      .foreach(_ => node.appendChild(RulesTextRenderer.glyph("defense-die")))
    node

  /** The defense as the badge drawn where the card prints its die
    * (implementation ruling R5, game art ruling R80): one die and the
    * count. It is for the eye; the dice keep the accessible name and the
    * hover note carries it. */
  private def defenseBadge(site: GameSite): dom.Element =
    val badge = element("span", "site-defense-short printed")
    badge.setAttribute("aria-hidden", "true")
    HoverTip.set(badge, s"Defense ${site.defense}")
    badge.appendChild(RulesTextRenderer.glyph("defense-die"))
    badge.appendChild(text("span", "site-defense-count",
      site.defense.toString))
    badge

  /** The requirement's corner of the name band. */
  private def footer(site: GameSite): dom.Element =
    val footer = element("div", "site-footer")
    site.forgeCost
      .map(cost => SiteRequirement.Forge(cost.favor, cost.secrets))
      .orElse(site.recoverDifficulty.map(SiteRequirement.Recover.apply))
      .foreach(value => footer.appendChild(requirementCorner(value)))
    footer

  /** Forge keeps its word because the catalog has no forge glyph; its price
    * is glyphs because favor and secrets do. Recover is a die-roll target
    * rather than a price, so it stays a number. */
  private def requirementCorner(value: SiteRequirement): dom.Element =
    val node = element("span", "site-requirement printed")
    value match
      case SiteRequirement.Forge(favor, secrets) =>
        node.appendChild(text("span", "site-requirement-label", "Forge"))
        (0 until favor).foreach(_ =>
          node.appendChild(RulesTextRenderer.glyph("favor")))
        (0 until secrets).foreach(_ =>
          node.appendChild(RulesTextRenderer.glyph("secret")))
      case SiteRequirement.Recover(difficulty) =>
        node.appendChild(text("span", "site-requirement-label",
          s"Recover $difficulty"))
    node

  /** The site's cards in one row, each standing in its slot in the row's
    * order: denizens and empty denizen slots, then relics and empty relic
    * slots. Capacity and relic slots always sum to three, so one row holds
    * every card a site can ever have. A relic stands in the square top of
    * its slot, anything else in the whole of it. */
  private def cards(site: GameSite, options: BoardOptions,
      links: SitePowerLinks, column: Int, row: Int,
      rowRect: MatRect): dom.Element =
    val details = element("div", "site-details")
    val cards = element("div", "site-cards")
    def stand(card: dom.Element, relic: Boolean): Unit =
      val slot = cards.children.length
      cards.appendChild(place(card,
        if relic then MatLayout.relicSlot(column, row, slot)
        else MatLayout.cardSlot(column, row, slot), rowRect))
    site.denizens.zipWithIndex.foreach { (denizen, at) =>
      denizen.details match
        case Some(details) =>
          val (face, ruled) = ruledCard(details, links)
          face.setAttribute("data-denizen-id", denizen.denizenId)
          stand(options.card(face, details,
            Vector(BoardOptions.cardKey(details), siteSlot(site, at)), ruled),
            relic = false)
        case None =>
          val back = facedownCard("denizen")
          back.setAttribute("data-denizen-id", denizen.denizenId)
          stand(back, relic = false)
    }
    (site.denizens.size until site.denizenCapacity).foreach(at =>
      stand(openSlot(options, "denizen", "Empty denizen slot", at,
        siteSlot(site, at)), relic = false))
    // Each relic in its place answers to its slot: a known one is its face,
    // an unknown one its back. A peeked relic is a real card sitting
    // face-down: CardFace gives it the knowable pip and the hover reveal.
    site.relics.relics.zipWithIndex.foreach((card, at) =>
      val slot = siteRelicSlot(site, at)
      stand(
        if card.hidden then
          val back = facedownCard("relic")
          options.decorate(back, Vector(slot))
          back
        else options.card(CardFace.render(card), card,
          Vector(BoardOptions.cardKey(card), slot)), relic = true))
    (site.relics.relics.size until site.relicCapacity)
      .foreach(_ => stand(emptySlot("relic"), relic = true))
    details.appendChild(cards)
    details

  /** The key of slot `at` in `site`'s card row. The row's order is the
    * slot order, so a card's index is its slot. */
  private def siteSlot(site: GameSite, at: Int): String =
    BoardOptionViews.key("site-slot", s"${site.siteId}:$at")

  private def siteRelicSlot(site: GameSite, at: Int): String =
    BoardOptionViews.key("site-relic-slot", s"${site.siteId}:$at")

  /** A pawn on a site: its ground, its piece, a disc of its player's
    * colour that holds the pawn's picture where the host's art has one,
    * and its player's name under it. The name is the pawn's name; the
    * piece is for the eye. A decision that offers the player marks the
    * whole pawn. */
  private def pawn(value: GameProjection, playerId: String,
      options: BoardOptions): dom.Element =
    val marker = element("span", "pawn")
    // The ground under the piece and the name together (R61): a layer of
    // the pawn's own box, which the stylesheet paints over art.
    val ground = element("span", "pawn-ground")
    ground.setAttribute("aria-hidden", "true")
    marker.appendChild(ground)
    val player = playerReference(value, playerId)
    val piece = element("span",
      s"pawn-piece ${playerColorClass(value, playerId)}")
    piece.setAttribute("aria-hidden", "true")
    marker.appendChild(piece)
    ArtLayer.attach(piece, value.players.find(_.playerId == playerId)
      .flatMap(player => ArtCatalog.pawn(player.color.key)))
    val name = element("span", "pawn-name")
    name.appendChild(player)
    marker.appendChild(name)
    HoverTip.set(marker, player.textContent)
    options.decorate(marker, Vector(BoardOptionViews.key("player", playerId)))
    marker

  /** The row a site's pawns stand in: pawn `n` in `MatLayout`'s place
    * `n`, whoever else is there (R48, R69). */
  private def pawnRow(pawns: Vector[dom.Element], column: Int, row: Int)
      : dom.Element =
    val node = element("div", "site-pawns")
    val within = MatLayout.sitePawnRow(column, row)
    pawns.zipWithIndex.foreach((pawn, at) => node.appendChild(
      place(pawn, MatLayout.sitePawnPlace(column, row, at), within)))
    node

  /** The row a site's warbands stand in: the ruler's pieces, each in its
    * `MatLayout` place, one a warband below `MatLayout.WarbandsDrawn`, or
    * that many pieces and how many, "x6", in the count's place from it.
    * The site holds one force (R49); the row is there, empty, when it
    * holds none, so the site's shape does not depend on it. The force's
    * words ("Red Exile x2") are its name and its hover note, whichever way
    * it is drawn. */
  private def warbandRow(site: GameSite, column: Int, row: Int)
      : dom.Element =
    val within = MatLayout.siteWarbandRow(column, row)
    val node = element("div", "site-warbands")
    site.forces.foreach { forces =>
      val group = element("span", s"site-force ${forceCssClass(forces)}")
      group.setAttribute("role", "img")
      group.setAttribute("aria-label", forceText(forces))
      HoverTip.set(group, forceText(forces))
      forces match
        case exile: SiteForces.Exile =>
          group.setAttribute("data-ruler-kind", "player")
          group.setAttribute("data-ruler-player-id", exile.rulerPlayerId)
        case _: SiteForces.Imperial =>
          group.setAttribute("data-ruler-kind", "empire")
        case _: SiteForces.Bandit =>
          group.setAttribute("data-ruler-kind", "bandit")
      (0 until math.min(forces.count, MatLayout.WarbandsDrawn)).foreach {
        at =>
          val drawn = RulesTextRenderer.warband(forceKey(forces))
          drawn.setAttribute("aria-hidden", "true")
          group.appendChild(place(drawn,
            MatLayout.siteWarbandPiece(column, row, at), within))
      }
      if forces.count >= MatLayout.WarbandsDrawn then
        // The slot is the count's place; the chip inside it is as wide as
        // its words.
        val slot = place(element("span", "site-force-count-slot"),
          MatLayout.siteWarbandCount(column, row), within)
        slot.setAttribute("aria-hidden", "true")
        slot.appendChild(text("span", "site-force-count", s"x${forces.count}"))
        group.appendChild(slot)
      node.appendChild(group)
    }
    node

  /** The shield a site's card prints its powers in, for the site in
    * `column` and `row`: one button a power, on the part of the shield
    * the card prints that power in (R55), in the projection's order for
    * reading and the keyboard. A button is not printed; its label is
    * (ruling R9), so over the site's art the label hides and the button
    * stays on the print. Pressing it opens the power in the inspector,
    * with the viewer's consent grid from `links`, and leaves the site's
    * own click alone. */
  private def powerShield(site: GameSite, links: SitePowerLinks, column: Int,
      row: Int): dom.Element =
    val shield = element("div", "site-shield")
    val within = MatLayout.sitePowerShield(column, row)
    val regions = MatLayout.sitePowerRegions(site.powers.map(_.kind), column,
      row)
    site.powers.zip(regions).foreach { (power, region) =>
      val item = button("", "site-power")
      item.setAttribute("aria-label", power.label)
      item.appendChild(text("span", "printed", power.label))
      HoverTip.set(item, power.description.fold(power.label)(
        description => s"${power.label}: $description"))
      item.onclick = (event: dom.MouseEvent) =>
        event.stopPropagation()
        CardInspection.open(Request.Power(power.label, power.description.toVector,
          links.grid(power), item))
      shield.appendChild(place(item, region, within))
    }
    shield
