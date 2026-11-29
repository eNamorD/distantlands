package distantlands.frontend

import distantlands.protocol.{GameIntent => GameCommand}
import distantlands.protocol.art.ArtCatalog
import distantlands.protocol.reference.ReferenceAid
import org.scalajs.dom
import MatPlacement.place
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
  private[frontend] def badged(target: dom.Element, keys: Vector[String],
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
        sites.appendChild(SiteRow.render(value, site, column, row,
          MatLayout.Mat, options, links))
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

  /** The Cradle's foot, as the mat prints it: the round wheel, the Visions
    * Drawn track, the relic deck and the world deck. */
  private def cradleFoot(value: GameProjection, deck: dom.Element)
      : dom.Element =
    val row = element("div", "deck-row")
    value.tracks.foreach { track =>
      row.appendChild(RoundWheel.render(value, track))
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
