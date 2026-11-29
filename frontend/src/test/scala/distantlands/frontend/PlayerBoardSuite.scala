package distantlands.frontend

import distantlands.frontend.Dom.{all, click, firstMatch}
import distantlands.frontend.TestBoards.*
import distantlands.model.PlayerColor
import distantlands.protocol.reference.ReferenceAid
import distantlands.testkit.Unwrap.{as, present}

import org.scalajs.dom

/** The players pane is the one pane that must never scroll, so what a board
  * spends its lines on is pinned here.
  */
class PlayerBoardSuite extends munit.FunSuite:
  override def afterEach(context: AfterEach): Unit = PlayerAid.reset()

  private val board = quietBoard("red")
  private val oak = CardDetails("a1", "denizen", "Old Oak",
    suit = Some("order"), orientation = Some("face-up"))

  private val redExile = GamePlayer("red", "Red", "Exile", PlayerColor.Red)

  /** The players pane of a game with red alone, whose pawn stands at
    * "site:woods", holding `playerBoard`. `supplyMaximum` is the Supply
    * track's ceiling.
    */
  private def render(playerBoard: PlayerBoard, supplyMaximum: Int)
      : dom.Element =
    WorldBoardRenderer.playerBoards(
      TestProjections.actingProjection(players = Vector(redExile))
        .copy(pawnLocations = Vector(GamePawn("red", "site:woods")),
          playerBoards = Vector(playerBoard), supplyMaximum = supplyMaximum),
      "red")

  test("name, role and resources share one line, and the location is gone"):
    val node = render(board.standingAt("site:woods"), supplyMaximum = 7)
    val identity = firstMatch(node, ".player-identity")
      .getOrElse(fail("no identity"))
    assert(identity.textContent.contains("Red"), identity.textContent)
    assertEquals(firstMatch(identity, ".player-role").map(_.textContent),
      Some("Exile"))
    assertEquals(all(identity, ".resources").size, 1)
    assertEquals(all(node, ".player-location"), Vector.empty)

  /** Red and blue at the table, with the tracks naming `first` (if any) as
    * the first player, as the players pane renders it for red.
    */
  private def renderWithFirstPlayer(first: Option[String]): dom.Element =
    val blueChancellor = GamePlayer("blue", "Blue", "Chancellor", PlayerColor.Blue)
    WorldBoardRenderer.playerBoards(
      TestProjections.actingProjection(players = Vector(redExile, blueChancellor))
        .copy(tracks = first.map(id =>
          distantlands.protocol.projection.GameTracksProjection(round = 1,
            visionsDrawn = 0, usurperLimited = false, limiterRound = 0,
            firstPlayerId = id))),
      "red")

  private def identityOf(node: dom.Element, id: String): dom.Element =
    firstMatch(node, s""".player-board[data-player-id="$id"] .player-identity""")
      .getOrElse(fail(s"no identity for $id"))

  /** Red an Exile, Blue the Chancellor and Purple a Citizen, as the
    * players pane renders them for red. */
  private def renderRoles(): dom.Element =
    WorldBoardRenderer.playerBoards(TestProjections.actingProjection(
      players = Vector(redExile,
        GamePlayer("blue", "Blue", "Chancellor", PlayerColor.Blue),
        GamePlayer("purple", "Purple", "Citizen", PlayerColor.Purple))),
      "red")

  private def rolesAsk(node: dom.Element, id: String): Vector[dom.Element] =
    all(identityOf(node, id), ".aid-button")

  test("a Citizen's and the Chancellor's role get a ? after it; an " +
      "Exile's does not"):
    val node = renderRoles()
    assertEquals(rolesAsk(node, "red"), Vector.empty)
    Vector("blue", "purple").foreach { id =>
      val asks = rolesAsk(node, id)
      assertEquals(asks.map(_.getAttribute("aria-label")),
        Vector("Laws and Restrictions of Citizenship"), id)
      assertEquals(asks.map(_.getAttribute(HoverTip.Attribute)),
        Vector("Laws and Restrictions of Citizenship"), id)
      assert(asks.head.previousElementSibling.classList
        .contains("player-role"), id)
    }

  test("the role's ? opens the Citizenship section"):
    var opened = Vector.empty[String]
    PlayerAid.onOpen((anchor, _) => opened :+= anchor)
    click(rolesAsk(renderRoles(), "blue").head)
    assertEquals(opened, Vector(ReferenceAid.citizenship.anchor))
    assertEquals(opened, Vector("citizenship"))

  test("with Player aid off, no role gets a ?"):
    PlayerAid.setEnabled(false)
    assertEquals(all(renderRoles(), ".aid-button"), Vector.empty)

  /** Only a game with no Empire can start with someone other than the
    * Chancellor, so there the badge says something the role does not.
    */
  test("a first player who is not the Chancellor has a First Player badge after the role"):
    val node = renderWithFirstPlayer(Some("red"))
    val red = identityOf(node, "red")
    assertEquals(all(red, ".player-first-badge").map(_.textContent),
      Vector("First Player"))
    assertEquals(firstMatch(red, ".player-role")
      .map(_.nextElementSibling.getAttribute("class")),
      Some("player-first-badge"))
    assertEquals(all(identityOf(node, "blue"), ".player-first-badge"),
      Vector.empty)

  /** With the Empire in play the Chancellor is always the first player, and
    * the role already says so.
    */
  test("a Chancellor who is the first player has no First Player badge"):
    assertEquals(all(renderWithFirstPlayer(Some("blue")), ".player-first-badge"),
      Vector.empty)

  test("an Imperial role reads in the Empire's purple, an Exile's does not"):
    val node = renderWithFirstPlayer(None)
    def roleOf(id: String) = firstMatch(node,
      s""".player-board[data-player-id="$id"] .player-role""")
      .getOrElse(fail(s"no role for $id"))
    assert(roleOf("blue").classList.contains("role-imperial"))
    assert(!roleOf("red").classList.contains("role-imperial"))

  test("without tracks no board carries the First Player badge"):
    assertEquals(all(renderWithFirstPlayer(None), ".player-first-badge"),
      Vector.empty)

  /** The track has a ceiling, so Supply reads against it: "7/7" says the
    * Act cannot buy any more of it, where "7" alone says nothing.
    */
  test("warbands, favor and secrets are glyphs, supply stays words"):
    // Red has 3 warbands, 2 favor and 1 of 2 secrets faceup, and 7 Supply
    // against a track that holds 7.
    val tracked = board.withWarbands(3).withFavor(2)
      .withSecrets(faceUp = 1, faceDown = 1).withSupply(7)
    val resources = firstMatch(render(tracked, supplyMaximum = 7),
      ".resources").getOrElse(fail("no resources"))
    assertEquals(all(resources, ".token-glyph").map(_.getAttribute("aria-label")),
      Vector("warband", "favor", "secret"))
    assertEquals(all(resources, ".resource").map(_.textContent),
      Vector("3", "2", "1/2", "Supply 7/7"))
    assertEquals(all(resources, ".resource").head.getAttribute("aria-label"),
      "Warbands 3")

  /** Game art ruling R75: the warbands on a board are drawn as the piece
    * the player places, in their own colour for an Exile and in the
    * Empire's purple for the Chancellor and a Citizen, whose warbands are
    * Imperial. */
  test("a board's warbands are the piece in the colour its player places"):
    def warbandGlyph(player: GamePlayer): dom.Element =
      val node = WorldBoardRenderer.playerBoards(
        TestProjections.actingProjection(players = Vector(player))
          .copy(playerBoards = Vector(quietBoard(player.playerId)
            .withWarbands(2))), player.playerId)
      firstMatch(node, ".resources .token-warband")
        .getOrElse(fail("no warband"))
    Vector(redExile -> "force-red",
      GamePlayer("blue", "Blue", "Chancellor", PlayerColor.Blue) ->
        "force-empire",
      GamePlayer("blue", "Blue", "Citizen", PlayerColor.Blue) ->
        "force-empire").foreach { (player, colour) =>
      assert(warbandGlyph(player).classList.contains(colour),
        s"${player.role}: ${warbandGlyph(player).getAttribute("class")}")
    }

  /** Two labelled rows cost more height than the pane has, and the box shape
    * already says which card is a relic, exactly as it does at a site. A
    * revealed Vision is a player state, not a card in the hand, so it sits
    * in the slots row instead (see the slots-row tests below).
    */
  test("advisers and relics share one unlabelled row; a revealed vision does not"):
    val node = WorldBoardRenderer.playerBoards(
      TestProjections.actingProjection(players = Vector(redExile))
        .copy(playerBoards = Vector(board.withAdvisers(oak)
          .withRelics(CardDetails("r1", "relic", "Crown",
            orientation = Some("face-up")))
          .copy(revealedVisions = Vector(CardDetails("v1", "vision", "Vision",
            orientation = Some("face-up")))))),
      "red")
    assertEquals(all(node, ".board-cards").size, 1)
    assertEquals(all(node, ".board-cards .card-face").map(_.getAttribute("class")),
      Vector("card-face card-face-denizen",
        "card-face card-face-denizen card-slot-empty",
        "card-face card-face-denizen card-slot-empty",
        "card-face card-face-relic"))
    assertEquals(all(node, ".board-cards strong"), Vector.empty)
    assertEquals(firstMatch(node, ".board-cards")
      .map(_.getAttribute("aria-label")), Some("Cards in play"))

  /** The strip is where a player looks for who holds what, so the title sits
    * on its holder's line and nowhere else.
    */
  private def titled(side: String): dom.Element =
    WorldBoardRenderer.playerBoards(
      TestProjections.actingProjection(players = Vector(redExile,
        GamePlayer("blue", "Blue", "Exile", PlayerColor.Blue)))
        .copy(playerBoards = Vector(board, board.copy(playerId = "blue")),
          oathkeeper = Some(OathkeeperStatus("supremacy", Some("blue"), side,
            usurperLimited = true, winnerPlayerId = None))),
      "red")

  test("the Oathkeeper badge sits on its holder's line only"):
    val node = titled("oathkeeper")
    val badges = all(node, ".player-title")
    assertEquals(badges.map(_.textContent), Vector("Oathkeeper"))
    assertEquals(badges.map(_.closest(".player-board").getAttribute(
      "data-player-id")), Vector("blue"))
    assertEquals(badges.map(_.getAttribute("data-tip")),
      Vector("Oathkeeper of Supremacy"))

  test("the badge reads Usurper once the title flips"):
    assertEquals(all(titled("usurper"), ".player-title")
      .map(badge => badge.textContent -> badge.classList.contains("title-usurper")),
      Vector("Usurper" -> true))

  /** The seating vector is already the cyclic turn order, so anchoring it on
    * the viewer gives turn order from their own seat -- and it stays put as
    * turns pass, unlike an active-player anchor.
    */
  test("the viewer's seat leads, and the rest follow in turn order"):
    val seats = Vector("red", "blue", "white", "black")
      .map(id => GamePlayer(id, id.capitalize, "Exile", PlayerColor.Red))
    assertEquals(WorldBoardRenderer.seatOrder(seats, Some("white"))
      .map(_.playerId), Vector("white", "black", "red", "blue"))
    assertEquals(WorldBoardRenderer.seatOrder(seats, Some("red"))
      .map(_.playerId), Vector("red", "blue", "white", "black"))

  test("a viewer who holds no seat leaves the order alone"):
    val seats = Vector("red", "blue")
      .map(id => GamePlayer(id, id.capitalize, "Exile", PlayerColor.Red))
    assertEquals(WorldBoardRenderer.seatOrder(seats, None).map(_.playerId),
      Vector("red", "blue"))
    assertEquals(WorldBoardRenderer.seatOrder(seats, Some("ghost"))
      .map(_.playerId), Vector("red", "blue"))

  /** The seat the client holds decides, in both modes: a trusted session
    * adopts its seat from the projection's viewer before rendering and will
    * not display a projection that disagrees with it, so the projected
    * viewer is never the more correct answer -- only sometimes present.
    */
  test("the rendered strip leads with the seat the client holds"):
    val seats = Vector("red", "blue", "white")
      .map(id => GamePlayer(id, id.capitalize, "Exile", PlayerColor.Red))
    def strip(viewer: Option[String], seat: String): Vector[String] =
      all(WorldBoardRenderer.playerBoards(
        TestProjections.actingProjection(players = seats)
          .copy(viewerPlayerId = viewer),
        seat), ".player-board")
        .map(_.getAttribute("data-player-id"))
    assertEquals(strip(Some("white"), "white"), Vector("white", "red", "blue"))
    // A development session holds a seat but is named by no viewer.
    assertEquals(strip(None, "blue"), Vector("blue", "white", "red"))

  private def resourceShowing(rendered: dom.Element, token: String): dom.Element =
    present(all(rendered, ".resource").find(resource =>
      all(resource, ".token-glyph").exists(_.getAttribute("aria-label") == token)),
      s"the $token resource")

  /** The count alone cannot say which secrets are spendable, so the note
    * answers that first and gives the reasons on a line of their own; the
    * accessible name speaks both lines as sentences.
    */
  test("the secrets note puts the available count above the breakdown"):
    // Red owns 2 secrets: 1 faceup and 1 facedown, none committed.
    val owned = board.withSecrets(faceUp = 1, faceDown = 1, committed = 0)
    val secrets = resourceShowing(render(owned, supplyMaximum = 7), "secret")
    assertEquals(secrets.getAttribute("data-tip"),
      "1/2 secrets available\n1 facedown on board, 0 committed to cards")
    assertEquals(secrets.getAttribute("aria-label"),
      "1/2 secrets available. 1 facedown on board, 0 committed to cards")

  /** The favor glyph carries no word beside it, so its note names it. */
  test("the favor note names the resource"):
    val favor = resourceShowing(render(board, supplyMaximum = 7), "favor")
    assertEquals(favor.getAttribute("data-tip"), "Favor")

  /** A title and a Vision are states of the player, not cards in a hand, so
    * they get a row of their own between the identity line and the cards.
    */
  private def renderWith(playerBoard: PlayerBoard,
      oathkeeper: Option[OathkeeperStatus]): dom.Element =
    WorldBoardRenderer.playerBoards(
      TestProjections.actingProjection(players = Vector(redExile))
        .copy(playerBoards = Vector(playerBoard), oathkeeper = oathkeeper),
      "red")

  test("the title and the Vision sit in their own row, not among the cards"):
    val vision = CardDetails("vision:vision-of-faith", "vision",
      "Vision of Faith", orientation = Some("face-up"),
      rulesText = Some("Wake: You win if you hold the **Darkest Secret**."))
    val node = renderWith(board.copy(revealedVisions = Vector(vision)),
      Some(OathkeeperStatus("devotion", Some("red"), "oathkeeper",
        usurperLimited = false, None)))
    assertEquals(all(node, ".player-identity .player-title"), Vector.empty)
    val slots = firstMatch(node, ".player-slots")
      .getOrElse(fail("no slots row"))
    assertEquals(all(slots, ".player-title").size, 1)
    assertEquals(firstMatch(slots, ".player-slot-vision")
      .map(_.textContent), Some("Vision of Faith"))
    assertEquals(all(slots, ".player-slot-vision .vision-eye").size, 1)
    assert(!all(node, ".board-cards .card-face")
      .map(_.getAttribute("data-card-id"))
      .contains("vision:vision-of-faith"))

  test("each revealed Vision has its own pill in the slots row"):
    val faith = CardDetails("vision:vision-of-faith", "vision",
      "Vision of Faith", orientation = Some("face-up"))
    val conquest = faith.copy(cardId = "vision:vision-of-conquest",
      name = "Vision of Conquest")
    val node = renderWith(board.copy(revealedVisions = Vector(faith, conquest)),
      None)
    assertEquals(all(node, ".player-slots .player-slot-vision")
      .map(_.textContent), Vector("Vision of Faith", "Vision of Conquest"))

  test("a revealed Vision's pill shows the warbands on it"):
    val faith = CardDetails("vision:vision-of-faith", "vision",
      "Vision of Faith", orientation = Some("face-up"),
      warbands = Vector(SiteForces.Exile(1, "p2", PlayerColor.Blue,
        "Blue Warbands")))
    val node = renderWith(board.copy(revealedVisions = Vector(faith)), None)
    val marks = all(node, ".player-slot-vision .player-slot-vision-warband")
    assertEquals(marks.size, 1)
    assert(marks.head.classList.contains("force-blue"))
    assertEquals(marks.head.getAttribute("data-tip"), "Blue Warbands x1")
    assertEquals(firstMatch(node, ".player-slot-vision")
      .map(_.getAttribute("aria-label")),
      Some("Vision of Faith, Blue Warbands x1"))

  test("a revealed Vision's tile names the card and nothing else"):
    val faith = CardDetails("vision:vision-of-faith", "vision",
      "Vision of Faith", orientation = Some("face-up"))
    val node = renderWith(board.copy(revealedVisions = Vector(faith)), None)
    assertEquals(all(node, ".player-slot-vision .vision-tile-kind"),
      Vector.empty)
    assertEquals(all(node, ".player-slot-vision .vision-tile-name")
      .map(_.textContent), Vector("Vision of Faith"))

  test("a player with neither a title nor a Vision has no slots row"):
    assertEquals(all(render(board, supplyMaximum = 7), ".player-slots"),
      Vector.empty)

  /** Red's board with a revealed Vision of Faith and the Oathkeeper title of
    * Devotion, and the titles the inspector is asked to open while `act`
    * clicks inside it.
    */
  private def opensOnClick(act: dom.Element => Unit): Vector[String] =
    var opened = Vector.empty[String]
    CardInspection.onOpen:
      case CardInspection.Request.Text(title, _, _, _, _, _) => opened = opened :+ title
      case CardInspection.Request.Festival(title, _, _, _, _, _) =>
        opened = opened :+ title
      case CardInspection.Request.FestivalMarker(_, _) =>
        opened = opened :+ FestivalMarker.Title
      case CardInspection.Request.Supply(_, _) =>
        opened = opened :+ SupplyAtRest.title
      case CardInspection.Request.Card(card, _) => opened = opened :+ card.name
      case CardInspection.Request.Cards(title, _, _) => opened = opened :+ title
      case CardInspection.Request.Confirm(question, _, _) =>
        opened = opened :+ question
      case CardInspection.Request.Choices(question, _, _) =>
        opened = opened :+ question
      case CardInspection.Request.Power(title, _, _, _, _) =>
        opened = opened :+ title
      case CardInspection.Request.RuledCard(card, _, _) =>
        opened = opened :+ card.name
    val vision = CardDetails("vision:vision-of-faith", "vision",
      "Vision of Faith", orientation = Some("face-up"))
    val node = renderWith(board.copy(revealedVisions = Vector(vision)),
      Some(OathkeeperStatus("devotion", Some("red"), "oathkeeper",
        usurperLimited = false, None)))
    act(node)
    CardInspection.clear()
    opened

  test("the title pill opens the Oath text"):
    assertEquals(opensOnClick(node =>
      as[dom.html.Button](firstMatch(node, ".player-slots .player-title")
        .getOrElse(fail("no title pill"))).click()),
      Vector("Oathkeeper of Devotion"))

  test("the title pill opens with the Oathkeeper title's plate"):
    var plates = Vector.empty[Option[String]]
    CardInspection.onOpen:
      case CardInspection.Request.Text(_, _, _, plate, _, _) => plates :+= plate
      case _ => ()
    val node = renderWith(board, Some(OathkeeperStatus("devotion",
      Some("red"), "oathkeeper", usurperLimited = false, None)))
    as[dom.html.Button](firstMatch(node, ".player-slots .player-title")
      .getOrElse(fail("no title pill"))).click()
    CardInspection.clear()
    assertEquals(plates, Vector(Some("oathkeeper-title")))

  test("the Vision pill opens its card"):
    assertEquals(opensOnClick(node =>
      as[dom.html.Button](firstMatch(node, ".player-slot-vision")
        .getOrElse(fail("no vision pill"))).click()),
      Vector("Vision of Faith"))

  test("Supply is a button that opens that board's Supply"):
    var opened = Vector.empty[SupplyAtRest.Panel]
    CardInspection.onOpen:
      case CardInspection.Request.Supply(panel, _) => opened :+= panel
      case _ => ()
    // Red has 7 Supply against a track that holds 7.
    val sevenOfSeven = board.withSupply(7)
    val supply = as[dom.html.Button](firstMatch(
      render(sevenOfSeven, supplyMaximum = 7), ".resources .supply-open")
      .getOrElse(fail("no Supply button")))
    assertEquals(supply.textContent, "Supply 7/7")
    supply.click()
    CardInspection.clear()
    assertEquals(opened.map(_.track.supply), Vector(7))
    assertEquals(opened.map(_.track.color), Vector(PlayerColor.Red))
    assertEquals(opened.map(_.elsewhere), Vector("(0 on your board, 0 on sites)"))

  test("a Chancellor's Supply button opens the track of their own bands"):
    var opened = Vector.empty[SupplyAtRest.Panel]
    CardInspection.onOpen:
      case CardInspection.Request.Supply(panel, _) => opened :+= panel
      case _ => ()
    val chancellorBands = Vector(SupplyBand(18, None, 6),
      SupplyBand(11, Some(17), 5), SupplyBand(4, Some(10), 4),
      SupplyBand(0, Some(3), 3))
    val redChancellor = GamePlayer("red", "Red", "chancellor", PlayerColor.Red)
    val node = WorldBoardRenderer.playerBoards(
      TestProjections.actingProjection(players = Vector(redChancellor))
        .copy(playerBoards = Vector(board.copy(supplyBands = chancellorBands)),
          supplyMaximum = 7,
          supplyBands = Vector(SupplyBand(9, None, 6))),
      "red")
    as[dom.html.Button](firstMatch(node, ".resources .supply-open")
      .getOrElse(fail("no Supply button"))).click()
    CardInspection.clear()
    assertEquals(opened.map(_.track.bands), Vector(chancellorBands))

  test("the Supply note names the bank and the Supply the next Rest gains"):
    val banked = board.copy(bankedWarbands = 5, restSupplyBase = 5)
    val supply = firstMatch(render(banked, supplyMaximum = 7),
      ".resources .supply-open").getOrElse(fail("no Supply button"))
    assertEquals(supply.getAttribute("data-tip"),
      "Warbands in bank: 5\nSupply gain at Rest: +5")

  /** The viewer's own board is "your" board; any other is "their". */
  test("the warbands note says where every warband is, one place a line"):
    // Red has 6 warbands on their board, 3 on sites and 5 in their bank.
    val spread = board.withWarbands(6)
      .copy(siteWarbands = 3, bankedWarbands = 5)
    val warbands = firstMatch(render(spread, supplyMaximum = 7),
      ".resources .resource").getOrElse(fail("no warbands"))
    assertEquals(warbands.getAttribute("data-tip"),
      "Warbands on your board: 6\nWarbands on sites: 3\nWarbands in bank: 5")
    assertEquals(WorldBoardRenderer.warbandsNote(spread, own = false).linesIterator
      .next(), "Warbands on their board: 6")

  test("a held banner names what it holds: favor or secrets, not resources"):
    val banners = Vector(
      distantlands.protocol.projection.BannerProjection("peoples-favor",
        "mob", Some("red"), 3),
      distantlands.protocol.projection.BannerProjection("darkest-secret",
        "wandering-flame", Some("red"), 1))
    val rendered = render(board.copy(banners = banners), supplyMaximum = 7)
    val labels = all(rendered, ".banner-face").map(_.getAttribute("aria-label"))
    assertEquals(labels.map(_.split(", ").last), Vector("3 favor", "1 secret"))
    assert(labels.forall(!_.contains("resources")), labels)

  /** A banner matters more than a relic, so it comes first among the cards
    * the player holds, after the advisers and their open slots. */
  test("a held banner sits in the card row, before the relics"):
    val node = render(board.withAdvisers(oak)
      .withRelics(CardDetails("r1", "relic", "Crown",
        orientation = Some("face-up")))
      .copy(banners = Vector(distantlands.protocol.projection.BannerProjection(
        "peoples-favor", "mob", Some("red"), 2))), supplyMaximum = 7)
    assertEquals(all(node, ".board-cards .card-face").map(_.getAttribute("class")),
      Vector("card-face card-face-denizen",
        "card-face card-face-denizen card-slot-empty",
        "card-face card-face-denizen card-slot-empty",
        "card-face card-face-relic banner-face banner-peoples-favor",
        "card-face card-face-relic"))

  test("empty adviser slots are drawn up to the player's limit"):
    def placeholders(limit: Int) = all(render(
      board.withAdvisers(oak).copy(adviserLimit = limit), supplyMaximum = 7), ".board-cards .card-slot-empty")
      .map(_.getAttribute("data-slot-index"))
    assertEquals(placeholders(3), Vector("1", "2"))
    assertEquals(placeholders(2), Vector("1"))
