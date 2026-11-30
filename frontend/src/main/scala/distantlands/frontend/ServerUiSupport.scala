package distantlands.frontend

import distantlands.protocol._
import org.scalajs.dom
import scala.scalajs.js
import CardInspection.Request

/** A trusted seat's page: the game it is in and the player whose seat it is. */
private[frontend] final case class SeatPage(gameId: String, playerId: String)

private[frontend] object ServerUiSupport:
  /** The count a player hovers to learn, then why the rest are unavailable. */
  private[frontend] def secretSummaryLines(available: Int, total: Int,
      facedown: Int, committed: Int): Vector[String] =
    Vector(s"$available/$total secrets available",
      s"$facedown facedown on board, $committed committed to cards")

  /** A card's face and what opening it does: a card printing a power the
    * viewer rules opens with their consent grid (consent slice 3), on a
    * site or on a board (Ancient Bloodline); any other opens as itself. */
  private[frontend] def ruledCard(details: CardDetails, links: SitePowerLinks)
      : (dom.html.Button, Option[dom.html.Element => Unit]) =
    val face = CardFace.render(details)
    val ruled = links.cardGrid(details).map(grid =>
      (origin: dom.html.Element) =>
        CardInspection.open(Request.RuledCard(details, grid, origin)))
    ruled.foreach(open => face.onclick = _ => open(face))
    (face, ruled)

  private[frontend] def forceText(forces: SiteForces): String =
    s"${forces.label} x${forces.count}"

  private[frontend] def forceCssClass(forces: SiteForces): String =
    s"force-${forceKey(forces)}"

  /** Whose a force is, in one word: a player's colour, "empire" or
    * "bandit". The force's class and its piece both read it. */
  private[frontend] def forceKey(forces: SiteForces): String = forces match
    case exile: SiteForces.Exile => exile.color.key
    case _: SiteForces.Imperial => "empire"
    case _: SiteForces.Bandit => "bandit"

  /** A site relic the viewer cannot identify. Same box as a real relic, so
    * learning what it is -- which a negotiation can do mid-game -- swaps the
    * contents of a box that does not move.
    */
  private[frontend] def facedownCard(cardKind: String): dom.Element =
    val node = element("span", s"card-face ${CardFace.boxClass(cardKind)} card-face-down")
    node.setAttribute("role", "img")
    node.setAttribute("aria-label", s"Facedown $cardKind")
    node.appendChild(text("span", "card-back-letter printed", CardFace.backLetter(cardKind)))
    ArtLayer.attach(node, art.ArtCatalog.cardBack(cardKind))
    node

  private[frontend] def emptySlot(cardKind: String, label: String = "")
      : dom.Element =
    val node = element("span",
      s"card-face ${CardFace.boxClass(cardKind)} card-slot-empty")
    node.setAttribute("role", "img")
    node.setAttribute("aria-label",
      if label.isEmpty then s"Empty $cardKind slot" else label)
    node

  /** Empty slot `at`, which a card play may fill: it carries its index and
    * is marked when an option names `key`. */
  private[frontend] def openSlot(options: BoardOptions, cardKind: String,
      label: String, at: Int, key: String): dom.Element =
    val node = emptySlot(cardKind, label)
    node.setAttribute("data-slot-index", at.toString)
    options.decorate(node, Vector(key))
    node

  /** A deck drawn as a card, with the top card's back letter and the count
    * on its face: the part a decision rings, with its cost badge under the
    * card. `deckFigure` hangs the caption below it. A deck opens nothing: a
    * deck's order is nobody's to see.
    */
  private[frontend] def deckBody(count: Int,
      topCardKind: Option[String]): dom.Element =
    val body = element("div", "deck-body")
    body.appendChild(deckCard(count, topCardKind))
    body

  /** A pile whose cards a player may list, drawn as `deckBody` is: a button
    * that opens them top first in the card overlay, the way a log line's
    * card list opens (`CardInspection.Request.Cards`), disabled while the pile
    * is empty.
    */
  private[frontend] def openableDeck(count: Int, topCardKind: Option[String],
      title: String, cards: Vector[CardDetails]): dom.html.Button =
    val node = button("", "deck-body pile-open")
    node.setAttribute("aria-label",
      s"$title, $count ${if count == 1 then "card" else "cards"}")
    node.disabled = count == 0
    node.onclick = _ => CardInspection.open(Request.Cards(s"$title ($count)", cards, node))
    node.appendChild(deckCard(count, topCardKind))
    node

  /** `body` (or the box holding it and its inspect button) with `caption`
    * under it, outside what a decision rings.
    */
  private[frontend] def deckFigure(caption: String,
      body: dom.Element): dom.Element =
    val figure = element("div", "deck-figure")
    figure.appendChild(body)
    // The mat prints the slot's name, so the caption is printed content.
    figure.appendChild(text("span", "deck-caption printed", caption))
    figure

  /** Lays the back of a pile's top card over the pile drawn in `pile`
    * (game art design, "Card faces"): the kind's back when the viewer may
    * know the kind and the pile holds a card. A pile that lies on its
    * side is marked `deck-sideways`, with art or without, so the
    * stylesheet turns its back a quarter. */
  private[frontend] def pileBack(pile: dom.Element, count: Int,
      topCardKind: Option[String], sideways: Boolean): Unit =
    Option(pile.querySelector(".deck-card")).foreach { card =>
      if sideways then card.classList.add("deck-sideways")
      if count > 0 then
        ArtLayer.attach(card, topCardKind.flatMap(art.ArtCatalog.cardBack))
    }

  private def deckCard(count: Int, topCardKind: Option[String]): dom.Element =
    val card = element("span", s"deck-card ${pileCardClasses(count)}")
    val symbol = pileSymbol(count, topCardKind)
    val letter = text("span", "deck-letter printed",
      if symbol.isEmpty then "\u00a0" else symbol)
    letter.setAttribute("role", "img")
    letter.setAttribute("aria-label", topCardLabel(count, topCardKind))
    card.appendChild(letter)
    card.appendChild(text("span", "pile-count", s"×$count"))
    card

  private def topCardLabel(count: Int, topCardKind: Option[String]): String =
    if count == 0 then "Empty pile"
    else topCardKind match
      case Some("denizen") => "Denizen card on top"
      case Some("vision") => "Vision card on top"
      case Some("relic") => "Relic card on top"
      case _ => "Facedown card; type hidden"

  /** The pile shows the same back letter a facedown card of that kind would,
    * so `CardFace` owns the mapping. An empty pile, or one whose top the
    * viewer may not identify, shows nothing.
    */
  private[frontend] def pileSymbol(count: Int, topCardKind: Option[String]): String =
    if count == 0 then "" else topCardKind.fold("")(CardFace.backLetter)

  private[frontend] def pileCardClasses(count: Int): String =
    if count == 0 then "pile-empty" else "pile-back"

  private[frontend] final case class ViewerPresentation(
      showGameplayControls: Boolean,
      waitingForPlayerIds: Vector[String],
      waitingForDisplayNames: Vector[String],
      playerId: String
  )

  private[frontend] def viewerPresentation(
      value: GameProjection,
      playerId: String
  ): ViewerPresentation =
    val finished = value.oathkeeper.exists(_.winnerPlayerId.nonEmpty) &&
      value.walkerDecision.isEmpty && value.walkerWaiting.isEmpty
    val (showGameplayControls, waitingFor) =
      // A finished game hides every control, except for a walk parked after
      // it: the winner's Start Chronicle decision, and the Chronicle's own.
      if finished then (false, Vector.empty[String])
      // A parked walker `Decide`'s owner is projected `walkerDecision`
      // regardless of whose turn it is, and everyone else is projected
      // `walkerWaiting` naming every player who may answer (see
      // WalkerDecisionProjector.project/waiting). Reading
      // `activeParticipantId` instead of these two fields would leave an
      // off-turn owner with no panel -- and the active player waiting on
      // them right back -- since neither side is the other's active
      // participant.
      else if value.walkerDecision.nonEmpty then (true, Vector.empty[String])
      else value.walkerWaiting match
        case Some(waiting) => (false, waiting.playerIds)
        case None => value.activeParticipantId match
          case Some(active) if active != playerId => (false, Vector(active))
          case _ => (true, Vector.empty[String])
    ViewerPresentation(showGameplayControls, waitingFor,
      waitingFor.map(playerDisplayName(value, _)), playerId)

  /** A banner's printed name from its key. */
  private[frontend] def bannerLabel(key: String): String = key match
    case "peoples-favor" => "People's Favor"
    case "darkest-secret" => "Darkest Secret"
    case other => other

  private[frontend] def playerColorClass(value: GameProjection,
      playerId: String): String =
    PlayerColorCss.of(value.players.find(_.playerId == playerId).map(_.color))

  private[frontend] def winnerBanner(value: GameProjection,
      winner: String, victory: String): dom.Element =
    val banner = element("div", s"victory-banner ${playerColorClass(value, winner)}")
    banner.setAttribute("role", "status")
    banner.appendChild(playerReference(value, winner))
    banner.appendChild(dom.document.createTextNode(s" wins — $victory"))
    banner

  private[frontend] def playerReference(
      value: GameProjection,
      playerId: String
  ): dom.Element =
    val node = text("span", s"player-ref ${playerColorClass(value, playerId)}",
      playerDisplayName(value, playerId))
    node.setAttribute("data-player-id", playerId)
    node

  private[frontend] def protocolNegotiationTerms(value: NegotiationTermsInput): NegotiationTerms =
    NegotiationTerms(
      value.transfers.map(v => NegotiationTransfer(
        v.recipientPlayerId, v.favor, v.relicIds, v.advisers, v.siteIds,
        v.secrets)),
      value.disclosures.map { disclosure =>
        val information: NegotiationInformation = disclosure.kind match {
          case "adviser" => NegotiationInformation.Adviser(
            disclosure.ownerPlayerId.get,
            WorldCard(disclosure.cardKind.get, disclosure.cardId))
          case "held-relic" => NegotiationInformation.HeldRelic(
            disclosure.ownerPlayerId.get, disclosure.cardId)
          case "site-relic" => NegotiationInformation.SiteRelic(
            disclosure.siteId.get, disclosure.cardId)
        }
        NegotiationDisclosure(disclosure.recipientPlayerId, information)
      },
      value.citizenshipPlayerIds, value.promises, value.bindingPromises)

  private[frontend] def playerDisplayName(
      value: GameProjection,
      playerId: String
  ): String =
    value.players.find(_.playerId == playerId)
      .fold(playerId)(_.displayName)

  private[frontend] def freshGameId(): String =
    s"manual-${js.Date.now().toLong}-${(js.Math.random() * 1000000).toInt}"

  /** The seat whose page `pathname` is: `/games/{game}/seats/{player}`,
    * each segment percent-encoded and non-empty. */
  private[frontend] def seatPage(pathname: String): Option[SeatPage] =
    def decoded(encoded: String): Option[String] =
      try Option(js.URIUtils.decodeURIComponent(encoded)).filter(_.nonEmpty)
      catch { case scala.util.control.NonFatal(_) => None }
    pathname.split("/", -1).toVector match
      case Vector("", "games", game, "seats", player) =>
        for gameId <- decoded(game); playerId <- decoded(player)
        yield SeatPage(gameId, playerId)
      case _ => None

  private[frontend] def queryParameter(name: String): Option[String] =
    dom.window.location.search.stripPrefix("?").split("&").toVector
      .flatMap { pair =>
        pair.split("=", 2).toVector match
          case Vector(key, value) if key == name =>
            Some(js.URIUtils.decodeURIComponent(value))
          case _ => None
      }.headOption.filter(_.nonEmpty)

  private[frontend] def sessionUrl(gameId: String, playerId: String): String =
    s"/?mode=server&gameId=${js.URIUtils.encodeURIComponent(gameId)}" +
      s"&playerId=${js.URIUtils.encodeURIComponent(playerId)}"

  private[frontend] def updateUrl(gameId: String, playerId: String): Unit =
    dom.window.history.replaceState(null, "", sessionUrl(gameId, playerId))

  /** A text box named `label` for assistive technology, holding `value`. */
  private[frontend] def textField(className: String, label: String,
      value: String): dom.html.Input =
    val node = dom.document.createElement("input").asInstanceOf[dom.html.Input]
    node.className = className
    node.setAttribute("aria-label", label)
    node.setAttribute("autocomplete", "off")
    node.value = value
    node

  private[frontend] def button(label: String, className: String): dom.html.Button =
    val node =
      dom.document.createElement("button").asInstanceOf[dom.html.Button]
    node.className = className
    node.textContent = label
    node

  /** A card's name, as a run of words that opens the card in the overlay. */
  private[frontend] def cardLink(card: CardDetails): dom.html.Button =
    val node = button(card.name, "card-link")
    node.onclick = _ => CardInspection.open(Request.Card(card, node))
    node

  private[frontend] def text(tag: String, className: String, value: String): dom.Element =
    val node = element(tag, className)
    node.textContent = value
    node

  /** `fraction` as a CSS percentage: four decimals at most and no trailing
    * zeros, the form the CSSOM reads a percentage back in. */
  private[frontend] def percent(fraction: Double): String =
    f"${fraction * 100}%.4f".reverse.dropWhile(_ == '0')
      .dropWhile(_ == '.').reverse + "%"

  /** An empty line that screen readers announce when its text changes. */
  private[frontend] def statusLine(className: String): dom.Element =
    val node = text("p", s"status $className".trim, "")
    node.setAttribute("role", "status")
    node

  private[frontend] def svgElement(tag: String): dom.Element =
    dom.document.createElementNS("http://www.w3.org/2000/svg", tag)

  private[frontend] def element(tag: String, className: String): dom.Element =
    val node = dom.document.createElement(tag)
    if className.nonEmpty then node.setAttribute("class", className)
    node
