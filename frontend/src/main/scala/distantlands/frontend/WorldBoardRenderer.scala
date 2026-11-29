package distantlands.frontend

import distantlands.protocol.{GameIntent => GameCommand}
import distantlands.protocol.art.ArtCatalog
import distantlands.protocol.reference.ReferenceAid
import org.scalajs.dom
import ServerUiSupport._

private[frontend] object WorldBoardRenderer:
  /** A resource as its glyph and its count, with the sentence the words used
    * to carry kept as the accessible name.
    */
  private def counted(token: String, value: String,
      accessible: String): dom.Element =
    val node = element("span", "resource")
    node.setAttribute("aria-label", accessible)
    node.appendChild(RulesTextRenderer.piece(token))
    node.appendChild(dom.document.createTextNode(value))
    node

  /** Turn order read from the viewer's own seat. The seating vector is
    * already the cyclic turn order, so anchoring it on the viewer gives who
    * plays after them without tracking the first player -- and unlike an
    * active-player anchor, the strip does not rotate under them as turns pass.
    */
  private[frontend] def seatOrder(players: Vector[GamePlayer],
      viewer: Option[String]): Vector[GamePlayer] =
    viewer.map(id => players.indexWhere(_.playerId == id)).filter(_ > 0)
      .fold(players)(at => players.drop(at) ++ players.take(at))

  def playerBoards(value: GameProjection, playerId: String,
      options: BoardOptions = BoardOptions.none,
      submit: Option[GameCommand => Unit] = None): dom.Element =
    val panel = element("section", "panel player-boards")
    val links = SitePowerLinks.of(value, submit)
    // The seat the client holds, not the projection's viewer: a trusted
    // session adopts its seat from that viewer before it renders and refuses
    // to display a projection that disagrees with it (`ServerModeUi.store`),
    // so this is the one answer that is right in both modes.
    seatOrder(value.players, Some(playerId).filter(_.nonEmpty))
      .foreach { player =>
      val section = element("section", "player-board")
      section.setAttribute("data-player-id", player.playerId)
      if value.activeParticipantId.contains(player.playerId) then
        section.classList.add("player-board-active")
        section.setAttribute("aria-label", s"${player.displayName}, active player")
      // Everything left of the cards stands for the player, so a decision
      // that picks a player lights the whole block rather than the name
      // alone. A control inside it (Supply, a title, the Vision) still
      // answers for itself.
      val playerSummary = element("div", "player-summary")
      options.decorate(playerSummary,
        Vector(BoardOptionViews.key("player", player.playerId)))
      section.appendChild(playerSummary)
      // One line for who and what they hold: the pane is a strip across the
      // top of the table, so every line it spends is a line of card.
      val identity = element("h3", "player-identity")
      identity.appendChild(playerReference(value, player.playerId))
      identity.appendChild(RoleText.span(player.role, "player-role"))
      // The laws an Imperial lives under (player aid design, "The `?`
      // beside an Imperial role"), before the First Player badge.
      if RoleText.imperial(player.role) && PlayerAid.enabled then
        identity.appendChild(PlayerAid.button(
          ReferenceAid.citizenship.text, ReferenceAid.citizenship))
      // With the Empire in play the Chancellor is always the first player
      // (a Citizen standing in becomes the Chancellor), and the role says so.
      if value.tracks.exists(_.firstPlayerId == player.playerId) &&
          player.role.toLowerCase != "chancellor" then
        identity.appendChild(text("span", "player-first-badge", "First Player"))
      playerSummary.appendChild(identity)
      value.playerBoards.find(_.playerId == player.playerId).foreach { board =>
      val resources = element("span", "resources")
      // The piece the player places (game art ruling R75): their own
      // colour for an Exile, the Empire's for the Chancellor and a
      // Citizen, whose warbands are Imperial.
      val warbands = element("span", "resource")
      warbands.setAttribute("aria-label", s"Warbands ${board.warbands}")
      val force =
        if RoleText.imperial(player.role) then "empire" else player.color.key
      val piece = RulesTextRenderer.warband(force)
      piece.classList.add(s"force-$force")
      warbands.appendChild(piece)
      warbands.appendChild(dom.document.createTextNode(board.warbands.toString))
      HoverTip.set(warbands, warbandsNote(board,
        own = player.playerId == playerId))
      resources.appendChild(warbands)
      val favor = counted("favor", board.favor.toString, s"Favor ${board.favor}")
      HoverTip.set(favor, "Favor")
      resources.appendChild(favor)
      val summary = secretSummaryLines(board.faceUpSecrets, board.totalSecrets,
        board.faceDownSecrets, board.committedSecrets)
      val secrets = counted("secret", s"${board.faceUpSecrets}/${board.totalSecrets}",
        summary.mkString(". "))
      HoverTip.set(secrets, summary.mkString("\n"))
      resources.appendChild(secrets)
      // Supply is the one figure with a rule behind it: the bank sets the
      // band, the band sets the Rest. The figure opens that rule.
      val supply = button(s"Supply ${board.supply}/${value.supplyMaximum}",
        "resource supply-open")
      HoverTip.set(supply, SupplyAtRest.note(player.role, board))
      supply.onclick = _ =>
        if SupplyAtRest.readsTrack(player.role) then
          CardInspection.openSupply(SupplyAtRest.panel(board,
            if board.supplyBands.nonEmpty then board.supplyBands
            else value.supplyBands, value.supplyMaximum, player.color,
            own = player.playerId == playerId), supply)
        else CardInspection.openText(SupplyAtRest.title,
          SupplyAtRest.citizenLines, supply)
      resources.appendChild(supply)
      identity.appendChild(resources)

      // A title and a Vision are states of the player, not cards in a hand:
      // in the physical game a Vision is played sideways, which is what this
      // row stands in for.
      val slots = element("div", "player-slots")
      value.oathkeeper.filter(_.holderPlayerId.contains(player.playerId))
        .foreach { oath =>
          val presented = distantlands.protocol.projection
            .OathkeeperPresentation.byGoal.get(oath.goal)
          val pill = button(oath.side.capitalize, s"player-title title-${oath.side}")
          val title = presented.fold(oath.goal)(_.title)
          HoverTip.set(pill, title)
          pill.onclick = _ => CardInspection.openText(title,
            presented.fold(Vector.empty[String])(_.lines), pill,
            Some("oathkeeper-title"), ArtCatalog.title(oath.side))
          slots.appendChild(pill)
        }
      // A Vision is a tile two lines tall: the Visions Drawn marker's eye
      // and the card's name. The left column has that height to spare under
      // the strip's floor, so the tile costs the strip nothing. The empty
      // slot is drawn only while the decision lights it. A reveal that
      // replaces marks every Vision it discards; one that keeps them
      // (Desecrated Ground) lights an empty slot after them.
      val visionKey = Vector(BoardOptionViews.key("revealed-vision",
        player.playerId))
      val lit = options.view(visionKey)
      val replacing = lit.exists(_.option.replaces.nonEmpty)
      board.revealedVisions.foreach { card =>
        val tile = visionTile("player-slot-vision", None, card.name)
        tile.onclick = _ => CardInspection.open(card, tile)
        // The warbands on the Vision (False Prophet's claims), one mark in
        // each claimant's colour; the card face counts them. The marks are
        // hidden from assistive technology, so the tile's name says them.
        tile.setAttribute("aria-label",
          (card.name +: card.warbands.map(forceText)).mkString(", "))
        card.warbands.foreach { forces =>
          val mark = text("span", "player-slot-vision-warband " +
            forceCssClass(forces), "●")
          mark.setAttribute("aria-hidden", "true")
          HoverTip.set(mark, forceText(forces))
          tile.appendChild(mark)
        }
        slots.appendChild(
          if replacing then options.control(tile, visionKey,
            Some(card.name -> (CardInspection.open(card, _))))
          else tile)
      }
      lit.filterNot(_ => replacing).foreach { _ =>
        val place = if player.playerId == playerId then "Place your Vision"
          else "Place Vision"
        val slot = visionTile("player-slot-vision player-slot-vision-empty",
          Some("Vision Slot"), place)
        slot.setAttribute("aria-label", "Empty Vision slot")
        slots.appendChild(options.control(slot, visionKey, None))
      }
      if slots.childNodes.length > 0 then playerSummary.appendChild(slots)

      // One row, no headings: two labelled rows cost more height than the pane
      // has, and a relic's square box already says which card is which.
      val cards = element("div", "board-cards")
      cards.setAttribute("aria-label", "Cards in play")
      board.advisers.zipWithIndex.foreach { (card, at) =>
        val (face, ruled) = ruledCard(card, links)
        cards.appendChild(options.card(face, card,
          boardCardKeys("adviser-slot", player.playerId, at, card), ruled))
      }
      (board.advisers.size until board.adviserLimit).foreach(at =>
        cards.appendChild(openSlot(options, "denizen", "Empty adviser slot",
          at, BoardOptionViews.key("adviser-slot", s"${player.playerId}:$at"))))
      // A banner matters more than a relic, so it comes first of the two.
      board.banners.foreach(banner =>
        cards.appendChild(BannerFace.place(banner, options,
          BannerFace.festivalSite(value), links)))
      board.relics.zipWithIndex.foreach { (card, at) =>
        val (face, ruled) = ruledCard(card, links)
        cards.appendChild(options.card(face, card,
          boardCardKeys("relic-slot", player.playerId, at, card), ruled))
      }
      section.appendChild(cards)
      LegacyStrip.board(board, options).foreach(section.appendChild)
      }
      panel.appendChild(section)
    }
    panel

  /** A Vision tile: the Visions Drawn marker's eye, then `kind` in small
    * capitals over `name`, or `name` alone. */
  private def visionTile(classes: String, kind: Option[String],
      name: String): dom.html.Button =
    val tile = button("", classes)
    val eye = element("span", "vision-eye")
    eye.setAttribute("aria-hidden", "true")
    eye.appendChild(drawnEye())
    ArtLayer.attach(eye, Some(ArtCatalog.visionsDrawnMarker))
    tile.appendChild(eye)
    val words = element("span", "vision-tile-words")
    kind.foreach(word => words.appendChild(text("span", "vision-tile-kind", word)))
    words.appendChild(text("span", "vision-tile-name", name))
    tile.appendChild(words)
    tile

  /** An eye of our own drawing, an almond with its pupil and a crown of
    * rays, shown until the marker's image loads and wherever it is absent.
    */
  private def drawnEye(): dom.Element =
    val svg = "http://www.w3.org/2000/svg"
    val root = dom.document.createElementNS(svg, "svg")
    root.setAttribute("viewBox", "0 0 24 24")
    root.setAttribute("class", "vision-eye-drawn")
    Vector("M2 14 Q12 4 22 14 Q12 22 2 14 Z",
        "M12 3 V6", "M5 6 L7 8.5", "M19 6 L17 8.5").foreach { d =>
      val path = dom.document.createElementNS(svg, "path")
      path.setAttribute("d", d)
      root.appendChild(path)
    }
    val pupil = dom.document.createElementNS(svg, "ellipse")
    Vector("cx" -> "12", "cy" -> "13.5", "rx" -> "1.6", "ry" -> "3")
      .foreach((name, value) => pupil.setAttribute(name, value))
    root.appendChild(pupil)
    root

  /** Where a board's warbands are, one place a line. `own` is the viewer's
    * board, which is "your" board; any other is "their". */
  private[frontend] def warbandsNote(board: PlayerBoard, own: Boolean): String =
    Vector(s"Warbands on ${if own then "your" else "their"} board: ${board.warbands}",
      s"Warbands on sites: ${board.siteWarbands}",
      s"Warbands in bank: ${board.bankedWarbands}").mkString("\n")

  /** The keys a card on a player board answers to: its slot, and the card
    * itself when the viewer may know which card it is.
    */
  private def boardCardKeys(slot: String, playerId: String, at: Int,
      card: CardDetails): Vector[String] =
    BoardOptionViews.key(slot, s"$playerId:$at") +:
      Option.unless(card.hidden)(BoardOptions.cardKey(card)).toVector

  /** The parked decision's badge for the option on `keys`, drawn inside
    * `target`: what choosing it costs (travel destination and search source
    * designs, ruling 3). */
  private def badged(target: dom.Element, keys: Vector[String],
      options: BoardOptions): Unit =
    options.view(keys).flatMap(_.option.badge).foreach { badge =>
      val chip = text("span", "target-detail-badge", "")
      RulesTextRenderer.cost(badge, chip)
      target.appendChild(chip)
    }

  /** The World pane. `options` draws the parked board decision onto its
    * sites, cards, pawns, banks and banners. The map is one board with the
    * mat's proportions; every piece is placed from `MatLayout`.
    */
  def world(
      value: GameProjection,
      options: BoardOptions,
      submit: Option[GameCommand => Unit] = None
  ): dom.Element =
    val panel = element("section", "panel world")
    panel.setAttribute("aria-label", "The World")
    // The viewer's consent grids, which site powers, the festival marker and
    // the shared banners open.
    val links = SitePowerLinks.of(value, submit)
    panel.appendChild(text("h2", "", "The World"))
    // The world deck is a Search's source and Clay Rattle's pile.
    val deckKeys = Vector(BoardOptionViews.key("deck", "world"))
    val deck = deckBody(value.worldDeckCount, value.worldDeckTopCardKind)
    pileBack(deck, value.worldDeckCount, value.worldDeckTopCardKind,
      sideways = true)
    options.decorate(deck, deckKeys)
    badged(deck, deckKeys, options)
    val regions = element("div", "regions")
    value.world.zipWithIndex.foreach { (region, at) =>
      val column = MatLayout.column(region.regionId, at)
      val section = element("section", "region")
      val name = region.regionId match
        case "cradle" => "Cradle"
        case "provinces" => "Provinces"
        case "hinterland" => "Hinterland"
        case other => other
      section.setAttribute("aria-label", name)
      val header = element("div", "region-header")
      header.appendChild(place(text("h3", "region-label printed", name),
        MatLayout.regionName(column)))
      header.appendChild(MatCostStrips.travel(column))
      header.appendChild(MatCostStrips.discardSearch(column))
      val discardTitle = s"$name discard pile"
      val discardKeys = Vector(BoardOptionViews.key("discard-pile",
        region.regionId))
      val discard = openableDeck(region.discardCount,
        region.discardTopCardKind, discardTitle, region.discardCards)
      pileBack(discard, region.discardCount, region.discardTopCardKind,
        sideways = true)
      badged(discard, discardKeys, options)
      header.appendChild(place(deckFigure("Discard", options.control(discard,
        discardKeys, Option.when(region.discardCount > 0)(discardTitle ->
          (anchor => CardInspection.openCards(
            s"$discardTitle (${region.discardCount})", region.discardCards,
            anchor))))), MatLayout.discard(column)))
      section.appendChild(header)
      val sites = element("div", "sites")
      region.sites.zipWithIndex.foreach { (site, row) =>
        val pawns = value.pawnLocations.filter(_.siteId == site.siteId)
          .map(pawn => SitePieces.pawn(value, pawn.playerId, options))
        sites.appendChild(siteRow(site, column, row, MatLayout.Mat, options,
          links, pawns))
      }
      // A slot no site fills is the frame the mat prints for it.
      (0 until region.emptySlots).foreach(extra =>
        sites.appendChild(place(emptySlot(name),
          MatLayout.siteFrame(column, region.sites.size + extra))))
      section.appendChild(sites)
      if region.regionId == "cradle" then
        section.appendChild(cradleFoot(value, deck))
      regions.appendChild(section)
    }
    val board = element("div", "mat-board")
    board.appendChild(regions)
    board.appendChild(favorBanks(value, options))
    // The mat under everything on the board.
    ArtLayer.attach(board, Some(ArtCatalog.mat))
    panel.appendChild(board)
    panel.appendChild(tableEdge(value, options, links))
    panel

  /** One site's row on the mat (Chronicle Details design, slice 3): the
    * `article.site` placed at its row inside `within`, then its face,
    * heading, cost badge, `pawns`, cards and festival marker, each placed
    * relative to the row `MatLayout.siteRow(column, row)`. `world()`
    * passes the mat; the Chronicle Details overlay passes the row itself,
    * so the row fills a box of its ratio. `links` opens the site's powers;
    * `options` marks what the parked decision offers. */
  private[frontend] def siteRow(site: GameSite, column: Int, row: Int,
      within: MatRect, options: BoardOptions, links: SitePowerLinks,
      pawns: Vector[dom.Element]): dom.Element =
    val rowRect = MatLayout.siteRow(column, row)
    val faceRect = MatLayout.siteCard(column, row)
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
    val face = place(element("div", "site-face"), faceRect, rowRect)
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
      val cover = place(element("div", "site-print-cover"),
        MatLayout.sitePrintedResources(column, row), rowRect)
      cover.setAttribute("aria-hidden", "true")
      control.appendChild(cover)
    val heading = siteHeading(site)
    Option(heading.querySelector(".site-token-corner")).foreach(corner =>
      place(corner, MatLayout.siteTokenCorner(column, row), rowRect))
    // The defense badge stands where the card prints its die (R80).
    Option(heading.querySelector(".site-defense-short")).foreach(badge =>
      place(badge, MatLayout.siteDefenseBadge(column, row), rowRect))
    control.appendChild(heading)
    // What reaching this site costs, or why it cannot be reached, comes
    // from the decision that offers it.
    badged(control, siteKeys, options)
    // The pieces in play, each row at its place on the card, and the
    // shield the card prints its powers in.
    control.appendChild(place(SitePieces.pawnRow(pawns),
      MatLayout.sitePawnRow(column, row), rowRect))
    control.appendChild(place(SitePieces.warbandRow(site),
      MatLayout.siteWarbandRow(column, row), rowRect))
    val shield = MatLayout.sitePowerShield(column, row)
    control.appendChild(place(SitePieces.powerShield(site, links, column,
      row), shield, rowRect))
    // The drawn name starts right of the shield, as the card prints it:
    // how far the shield reaches into the face, as a share of the row.
    style.setProperty("--shield-reach", MatRect(0, 0,
      shield.right - faceRect.x, 1).percentOf(MatRect(0, 0, rowRect.w, 1))
      .toMap.apply("width"))
    val details = siteDetails(site, options, links)
    placeCards(details, column, row, rowRect)
    control.appendChild(details)
    // The name and the requirement share the band the card prints at its
    // foot, right of the power shield (game art rulings R77 and R78). It
    // follows the heading, so the cost badge lies over it.
    val band = element("div", "site-name-band")
    Option(heading.querySelector(".site-name")).foreach(band.appendChild)
    Option(details.querySelector(".site-footer")).foreach(band.appendChild)
    control.insertBefore(band, heading.nextSibling)
    // Last, so it lies over the cards.
    if site.festival then
      val band = MatLayout.festivalMarker(column, row)
      control.appendChild(place(FestivalMarker.band(band, links.festivalGrid),
        band, rowRect))
    control

  /** Places `node` at `rect`, each length a percentage of `parent`, which
    * is the rectangle of the element it is positioned in. */
  private[frontend] def place[E <: dom.Element](node: E, rect: MatRect,
      parent: MatRect = MatLayout.Mat): E =
    node.classList.add("mat-slot")
    val style = node.asInstanceOf[dom.html.Element].style
    rect.percentOf(parent).foreach((property, value) =>
      style.setProperty(property, value))
    node

  /** Stands each of a site's cards in its slot, in the row's order: a
    * relic in the square top of its slot, anything else in the whole of
    * it. */
  private def placeCards(details: dom.Element, column: Int, row: Int,
      rowRect: MatRect): Unit =
    Option(details.querySelector(".site-cards")).foreach { cards =>
      (0 until cards.children.length).foreach { slot =>
        val card = cards.children(slot)
        val relic = card.classList.contains("card-face-relic") ||
          card.querySelector(".card-face-relic") != null
        place(card,
          if relic then MatLayout.relicSlot(column, row, slot)
          else MatLayout.cardSlot(column, row, slot), rowRect)
      }
    }

  /** The Cradle's foot, as the mat prints it: the round wheel, the Visions
    * Drawn track, the relic deck and the world deck. */
  private def cradleFoot(value: GameProjection, deck: dom.Element)
      : dom.Element =
    val row = element("div", "deck-row")
    value.tracks.foreach { track =>
      row.appendChild(roundTracker(value, track))
      row.appendChild(visionsDrawn(track.visionsDrawn))
    }
    // The relic deck first, as the mat prints it left of the world deck.
    val relics = deckBody(value.relicDeckCount, Some("relic"))
    pileBack(relics, value.relicDeckCount, Some("relic"), sideways = false)
    row.appendChild(place(deckFigure("Relic deck", relics),
      MatLayout.relicDeck))
    row.appendChild(place(deckFigure("World deck", deck),
      MatLayout.worldDeck))
    row

  /** The mat's six cells, each printing its number, and the marker on the
    * cell of the count. A count past the last cell stands on the last. */
  private def visionsDrawn(count: Int): dom.Element =
    val track = element("div", "visions-drawn")
    track.setAttribute("role", "img")
    track.setAttribute("aria-label", s"Visions Drawn $count")
    // The mat prints the world deck's search cost over the cells (R84).
    MatCostStrips.worldSearch.foreach(track.appendChild)
    MatLayout.visionCells.zipWithIndex.foreach { (cell, at) =>
      val printed = place(text("span", "vision-cell printed", at.toString),
        cell)
      HoverTip.set(printed, MatCostStrips.visionCellNote(at))
      track.appendChild(printed)
    }
    track.appendChild(place(text("span", "visions-drawn-label printed",
      "Visions Drawn"), MatLayout.visionsLabel))
    val current = math.max(0, math.min(count, MatLayout.visionCells.size - 1))
    val marker = place(element("span", "vision-marker"),
      MatLayout.visionCells(current))
    ArtLayer.attach(marker, Some(ArtCatalog.visionsDrawnMarker))
    track.appendChild(marker)
    track

  /** What the physical table keeps beside the mat. */
  private def tableEdge(value: GameProjection, options: BoardOptions,
      links: SitePowerLinks): dom.Element =
    val edge = element("div", "table-edge")
    LegacyStrip.publicRow(value, options).foreach(edge.appendChild)
    edge.appendChild(sharedBank(value, options, links))
    // Beside the Shared Bank, while the snapshot carries the Chronicle
    // (Chronicle Details design, slice 4).
    if value.chronicleDetails.nonEmpty then
      edge.appendChild(chronicleDetailsButton)
    edge

  /** Opens the Chronicle Details overlay through the shell's hook. */
  private def chronicleDetailsButton: dom.Element =
    val node = button("Chronicle Details", "chronicle-details-button")
    node.`type` = "button"
    node.setAttribute("aria-haspopup", "dialog")
    node.setAttribute("aria-controls", "chronicle-details")
    node.onclick = _ => ChronicleDetails.open(node)
    node

  /** A site slot of the region `regionName` that holds no site: a frame
    * with nothing in it, and nothing to choose or inspect. */
  private def emptySlot(regionName: String): dom.Element =
    // The mat prints the frame, so its outline is printed content.
    val slot = element("div", "site-slot-empty printed")
    slot.setAttribute("role", "img")
    slot.setAttribute("aria-label", s"Empty site slot, $regionName")
    slot

  /** A Stable Regime check the mat prints on the round wheel: after
    * `round`, the end die's `pips` face or better ends the game for the
    * Chancellor, read as `words`. */
  private final case class EndDieTarget(round: Int, pips: Int,
      words: String)

  private val EndDieTargets = Vector(EndDieTarget(5, 6, "6"),
    EndDieTarget(6, 5, "5 or 6"), EndDieTarget(7, 3, "3 or more"))

  /** Each face's pips, from the die's centre, laid out as the mat's. */
  private val EndDiePips: Map[Int, Vector[(Double, Double)]] =
    val d = 5.5
    Map(6 -> Vector((-d, -d), (-d, 0.0), (-d, d), (d, -d), (d, 0.0), (d, d)),
      5 -> Vector((-d, -d), (d, -d), (0.0, 0.0), (-d, d), (d, d)),
      3 -> Vector((-d, -d), (0.0, 0.0), (d, d)))

  /** The purple die the mat prints on the line after the target's round,
    * tilted along that line as the mat tilts it. It is dimmed while
    * `rolls` is false: no roll is made unless the Chancellor or a Citizen
    * is the Oathkeeper. */
  private def endDie(target: EndDieTarget, rolls: Boolean): dom.Element =
    val angle = -90.0 + target.round * 45.0
    val radians = Math.toRadians(angle)
    val (x, y) = (100.0 + 60.0 * Math.cos(radians),
      100.0 + 60.0 * Math.sin(radians))
    val die = svgElement("g")
    die.setAttribute("class",
      if rolls then "end-die printed" else "end-die end-die-idle printed")
    die.setAttribute("data-after-round", target.round.toString)
    die.setAttribute("transform",
      f"translate($x%.2f $y%.2f) rotate(${(angle - 180.0) / 2}%.1f)")
    die.setAttribute("role", "img")
    die.setAttribute("aria-label",
      s"End die after round ${target.round}: ${target.words}")
    val wins = target.pips match
      case 6 => "a 6"
      case 5 => "a 5 or 6"
      case _ => "a 3 or more"
    HoverTip.set(die, s"End of round ${target.round}: if the Chancellor or " +
      s"a Citizen is the Oathkeeper, roll the end die. The Chancellor wins " +
      s"on $wins." + (if rolls then "" else " No roll now: the Oathkeeper " +
        "is not the Chancellor or a Citizen."))
    val face = svgElement("rect")
    face.setAttribute("class", "end-die-face")
    Vector("x" -> "-10", "y" -> "-10", "width" -> "20", "height" -> "20",
      "rx" -> "3").foreach(face.setAttribute)
    die.appendChild(face)
    EndDiePips(target.pips).foreach { (px, py) =>
      val pip = svgElement("circle")
      pip.setAttribute("class", "end-die-pip")
      pip.setAttribute("cx", px.toString); pip.setAttribute("cy", py.toString)
      pip.setAttribute("r", "1.9")
      die.appendChild(pip)
    }
    die

  /** One wedge of the round wheel, in the wheel's 200 by 200 units: its
    * outline; its centre, where its number, the round marker and the
    * Usurper's token stand (game art ruling R57); a point in its rim,
    * where the limiter's drawn diamond stands clear of the number; and
    * its middle angle in degrees, clockwise from the right. */
  private[frontend] final case class RoundSegment(path: String,
      centreX: Double, centreY: Double, rimX: Double, rimY: Double,
      middle: Double)

  private[frontend] def roundSegment(round: Int): RoundSegment =
    val center = 100.0; val outer = 88.0; val inner = 49.0
    val start = Math.toRadians(-90.0 + (round - 1) * 45.0 + 2.0)
    val end = Math.toRadians(-90.0 + round * 45.0 - 2.0)
    def point(radius: Double, angle: Double) =
      (center + radius * Math.cos(angle), center + radius * Math.sin(angle))
    val (outerStartX, outerStartY) = point(outer, start)
    val (outerEndX, outerEndY) = point(outer, end)
    val (innerEndX, innerEndY) = point(inner, end)
    val (innerStartX, innerStartY) = point(inner, start)
    val middle = (start + end) / 2.0
    val (rimX, rimY) = point(82.0, middle)
    val (centreX, centreY) = point((outer + inner) / 2, middle)
    def n(value: Double) = f"$value%.2f"
    RoundSegment(s"M ${n(outerStartX)} ${n(outerStartY)} " +
      s"A ${n(outer)} ${n(outer)} 0 0 1 ${n(outerEndX)} ${n(outerEndY)} " +
      s"L ${n(innerEndX)} ${n(innerEndY)} " +
      s"A ${n(inner)} ${n(inner)} 0 0 0 ${n(innerStartX)} ${n(innerStartY)} Z",
      centreX, centreY, rimX, rimY,
      Math.toDegrees(middle))

  private def roundTracker(value: GameProjection,
      track: distantlands.protocol.projection.GameTracksProjection): dom.Element =
    val section = element("section", "round-tracker")
    val first = playerReference(value, track.firstPlayerId)
    // The lock is in the tracker's name as well as in its words, which the
    // far zoomed-out map takes out of sight.
    val lock = Option.when(track.usurperLimited)(
      s"Usurper locked until round ${track.limiterRound}")
    val empire = value.players.exists(_.role.toLowerCase == "chancellor")
    // The dice's targets are in the tracker's name too, for the far
    // zoomed-out map that takes the dice out of sight.
    val endDieWords = Option.when(empire)("end die after rounds 5, 6 and 7: " +
      EndDieTargets.map(_.words).mkString(", "))
    section.setAttribute("aria-label", s"Round ${track.round} of 8; " +
      s"Visions Drawn ${track.visionsDrawn}; " +
      lock.fold("")(words => s"$words; ") +
      endDieWords.fold("")(words => s"$words; ") +
      s"first player ${first.textContent}")
    val svg = svgElement("svg")
      .asInstanceOf[dom.svg.SVG]
    svg.setAttribute("viewBox", "0 0 200 200")
    svg.setAttribute("role", "img")
    svg.setAttribute("aria-label", s"Eight-segment round tracker, current round ${track.round}")
    (1 to 8).foreach { round =>
      val segment = roundSegment(round)
      val group = svgElement("g")
      group.setAttribute("data-round", round.toString)
      val path = svgElement("path")
      path.setAttribute("d", segment.path)
      // The wheel as printed, every segment in one fill (ruling R8); the
      // current round is a wedge of its own laid over its segment.
      path.setAttribute("class", "round-segment printed")
      val label = svgElement("text")
      label.setAttribute("x", segment.centreX.toString)
      label.setAttribute("y", segment.centreY.toString)
      label.setAttribute("text-anchor", "middle"); label.setAttribute("dominant-baseline", "middle")
      // The current round's number stands on the round marker, in Base.
      // The marker covers the number the mat prints, so this one is play
      // and shows over the mat too (R57); the others are printed.
      label.setAttribute("class",
        if round == track.round then "round-number round-number-current"
        else "round-number printed")
      label.textContent = round.toString
      group.appendChild(path)
      // The Usurper's token lies on the limiter's round and fills its
      // wedge (R33, R39): drawn, the wedge's own shape with a diamond in
      // its rim, clear of the number; with art, the token's picture, turned so its point faces the
      // hub. It lies under the current round's border and marker.
      if track.usurperLimited && round == track.limiterRound then
        val marker = svgElement("path")
        marker.setAttribute("d", segment.path)
        marker.setAttribute("class", "limiter-marker")
        // The lock's words are the whole wedge's (R58): its note shows
        // wherever the pointer is over the round, token or drawn. The
        // group has no name of its own, which nothing would announce
        // inside the wheel's picture (R67): the tracker's name and its
        // line of words carry the lock.
        lock.foreach(words => HoverTip.set(group, words))
        group.appendChild(marker)
        val diamond = svgElement("text")
        diamond.setAttribute("x", segment.rimX.toString)
        diamond.setAttribute("y", segment.rimY.toString)
        diamond.setAttribute("text-anchor", "middle")
        diamond.setAttribute("dominant-baseline", "middle")
        diamond.setAttribute("class", "limiter-diamond")
        diamond.textContent = "◆"
        group.appendChild(diamond)
        // The file stands point up: turned by the wedge's angle less a
        // quarter, the point faces the hub.
        ArtLayer.attachMark(group, marker, Some(ArtCatalog.usurperMarker),
          segment.centreX, segment.centreY, 54, 55, segment.middle - 90)
      if round == track.round then
        val current = svgElement("path")
        current.setAttribute("d", segment.path)
        current.setAttribute("class", "round-current")
        group.appendChild(current)
        // The game's silver round marker, at the centre of the current
        // round's wedge (R40, R57).
        val disc = svgElement("circle")
        disc.setAttribute("cx", segment.centreX.toString)
        disc.setAttribute("cy", segment.centreY.toString)
        disc.setAttribute("r", "16")
        disc.setAttribute("class", "round-marker")
        group.appendChild(disc)
      group.appendChild(label)
      svg.appendChild(group)
    }
    // Over every segment, so the current round's wedge never hides one.
    if empire then
      val rolls = value.oathkeeper.flatMap(_.holderPlayerId)
        .flatMap(id => value.players.find(_.playerId == id))
        .exists(holder => RoleText.imperial(holder.role))
      EndDieTargets.foreach(target => svg.appendChild(endDie(target, rolls)))
    section.appendChild(place(svg, MatLayout.roundWheel))
    // The tracker's words, in the clear band the mat leaves over the
    // Cradle's foot.
    val note = place(element("div", "track-note"), MatLayout.trackNote)
    val summary = text("p", "track-summary",
      s"Visions Drawn ${track.visionsDrawn} · First player ")
    summary.appendChild(first)
    note.appendChild(summary)
    // Beside the marker the tracker already draws on that round, rather than
    // in the action panel, which is about this turn rather than the game.
    lock.foreach(words => note.appendChild(text("p", "usurper-notice", words)))
    section.appendChild(note)
    section

  private def favorBanks(value: GameProjection,
      options: BoardOptions): dom.Element =
    val banks = element("div", "favor-banks")
    banks.setAttribute("aria-label", "Favor banks")
    value.favorBanks.foreach { bank =>
      val box = text("span", s"favor-bank suit-${bank.suit}", "")
      // The symbol first, as on a card: a player matching a bank against a
      // card's suit reads the shape, not the word.
      val suit = RulesTextRenderer.glyph(s"suit-${bank.suit}")
      suit.classList.add("printed")
      box.appendChild(suit)
      // The suit's name is printed beside the mat's circle; the count is
      // play. Together they read as before: "Arcane: 3".
      box.appendChild(text("span", "printed", s"${bank.suit.capitalize}: "))
      // The favor fills the circle the mat prints for it, and its count
      // stands over it, as large as it can be read (R42).
      val token = element("span", "favor-bank-token")
      token.appendChild(RulesTextRenderer.piece("favor"))
      val count = text("span", "favor-bank-count", bank.count.toString)
      // Two figures are set smaller where the count fills its circle.
      count.setAttribute("data-figures", bank.count.toString.length.toString)
      token.appendChild(count)
      box.appendChild(token)
      options.decorate(box,
        Vector(BoardOptionViews.key("favor-bank", bank.suit)))
      for
        whole <- MatLayout.favorBank(bank.suit)
        emblem <- MatLayout.favorBankEmblem(bank.suit)
        circle <- MatLayout.favorBankCircle(bank.suit)
      do
        place(box, whole)
        place(suit, emblem, whole)
        place(token, circle, whole)
      banks.appendChild(box)
    }
    banks

  private def sharedBank(value: GameProjection,
      options: BoardOptions, links: SitePowerLinks): dom.Element =
    val section = element("section", "shared-bank")
    section.appendChild(text("h3", "", "Shared Bank"))
    // The oath and its holder on lines of their own: run together, the
    // holder wrapped mid-phrase in the bank's column.
    value.oathkeeper.foreach { oath =>
      val status = element("p", "oathkeeper-status")
      // The Oath is a printed card: its goal opens the card's words, as the
      // title pill on its holder's board does, so an unheld Oath can be read
      // too (implementation ruling R2).
      val presented = distantlands.protocol.projection
        .OathkeeperPresentation.byGoal.get(oath.goal)
      val title = presented.fold(oath.goal)(_.title)
      // The goal's card, at its ratio (game art ruling R37): its image
      // where the host's art has one, its title on the plate otherwise.
      val goal = button("", "oathkeeper-goal card-plate card-plate-oath-goal")
      goal.`type` = "button"
      goal.setAttribute("aria-label", title)
      HoverTip.set(goal, title)
      goal.appendChild(text("span", "card-name printed", title))
      // The zoomed-out edge shows the goal's own word in short, as a
      // banner shows its name's initials.
      val short = text("span", "card-name-short printed",
        CardFace.initials(title.stripPrefix("Oathkeeper of ")))
      short.setAttribute("aria-hidden", "true")
      goal.appendChild(short)
      ArtLayer.attach(goal, ArtCatalog.oathGoal(oath.goal))
      goal.onclick = _ => CardInspection.openText(title,
        presented.fold(Vector.empty[String])(_.lines), goal, Some("oath-goal"),
        ArtCatalog.oathGoal(oath.goal))
      status.appendChild(goal)
      status.appendChild(text("span", "oathkeeper-holder",
        s"${oath.side.capitalize}: ${oath.holderPlayerId.getOrElse("unheld")}"))
      section.appendChild(status)
    }
    if value.banners.nonEmpty then
      val banners = element("div", "shared-banners")
      value.banners.foreach(banner =>
        banners.appendChild(BannerFace.place(banner, options,
          BannerFace.festivalSite(value), links)))
      section.appendChild(banners)
    // The Reliquary, facedown, while it holds a relic (Legacy in-play
    // powers ruling 9): a face only where its viewer may peek. Each relic
    // is keyed by its card when known, so Golden Key's question marks it.
    if value.reliquary.nonEmpty then
      val reliquary = EvenRows.watch(element("div", "shared-reliquary"))
      reliquary.setAttribute("aria-label", "Reliquary")
      reliquary.appendChild(text("h4", "shared-reliquary-label", "Reliquary"))
      value.reliquary.foreach(card => reliquary.appendChild(options.card(
        CardFace.render(card), card,
        Option.unless(card.hidden)(BoardOptions.cardKey(card)).toVector)))
      section.appendChild(reliquary)
    section
