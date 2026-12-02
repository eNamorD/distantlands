package distantlands.gameplay.operations

import distantlands.model._

/** Knowledge follows the card (Game Log design, "Knowledge follows the
  * card"). A player who knew a card keeps knowing it when it moves, into a
  * regional discard pile too: the table saw it go in. A card that goes into
  * any other card pile (a deck, the reliquary, the set-aside relics, the
  * dispossessed, the gathering pile, the Chronicle's newly dispossessed and
  * suited reserve piles, or the atlas) is known by nobody, since no one at
  * the table tracks a card inside one.
  *
  * A card that enters a temporary hand beside another card with the same
  * back is forgotten too, with that other card: see `shuffled`.
  *
  * `CardKnowledge` is derived during replay and never journaled, so a game
  * loaded after this change re-derives the fuller knowledge.
  */
private[operations] object CardKnowledgeMoves:
  /** `moved` pairs each card's destination with where it lay before the
    * batch. */
  def follow(ready: ReadyGame, moved: Vector[(Location, LocatedCard)])
      : ReadyGame =
    val followed = moved.foldLeft(ready.knowledge) {
      case (knowledge, (to, located)) => after(knowledge, located, to) }
    val holders = moved.collect { case (Location.Hand(player), _) => player }
      .distinct
    ready.copy(knowledge = holders.foldLeft(followed)((knowledge, holder) =>
      shuffled(ready, holder).foldLeft(knowledge)(forget)))

  /** The cards of `holder`'s temporary hand that share their back with
    * another card there. A hand can be shuffled, so a player outside it
    * cannot tell such cards apart; a card alone with its back (a single
    * draw, or one Vision among Denizens) can still be told. The holder
    * knows its own hand without a record, and leaving the hand records it
    * again. (Product owner's request, 2026-11-27.) */
  private def shuffled(ready: ReadyGame, holder: PlayerId): Vector[CardId] =
    ready.game.current.temporaryHands.getOrElse(holder, Vector.empty)
      .groupBy(_.isInstanceOf[VisionId]).values
      .filter(_.size >= 2).flatten.toVector

  private def after(knowledge: CardKnowledge, located: LocatedCard,
      to: Location): CardKnowledge =
    if hidden(to) then forget(knowledge, located.id)
    else located.location.container match
      // An owner knows its own cards without a record; a move between its
      // own hand and play area is not leaving them. A card leaving a
      // temporary hand, such as a Search discard, stays known to its owner.
      case CardContainer.Player(owner, _) if !ownedBy(to, owner) =>
        remember(knowledge, owner, located.id)
      case CardContainer.Site(site, SiteCardArea.Relics) => located.id match
        case relic: RelicId => carry(knowledge, site, relic)
        case _ => knowledge
      case _ => knowledge

  private def ownedBy(to: Location, owner: PlayerId): Boolean = to match
    case Location.PlayArea(player) => player == owner
    case Location.Hand(player) => player == owner
    case _ => false

  private def hidden(to: Location): Boolean = to match
    case Location.Deck(_) | Location.Reliquary | Location.SetAsideRelics |
        Location.SetAsideEdifices | Location.Dispossessed | Location.Atlas |
        Location.CardGathering | Location.NewlyDispossessed |
        _: Location.SuitedReserve =>
      true
    case _ => false

  private def remember(knowledge: CardKnowledge, player: PlayerId,
      id: CardId): CardKnowledge = id match
    case relic: RelicId => knowledge.copy(heldRelics = knowledge.heldRelics
      .updated(player, (knowledge.heldRelics.getOrElse(player, Vector.empty)
        :+ relic).distinct))
    case card: WorldCardId => knowledge.copy(advisers = knowledge.advisers
      .updated(player, (knowledge.advisers.getOrElse(player, Vector.empty)
        :+ card).distinct))
    case _ => knowledge

  /** Every player who peeked `relic` at `site` knows it wherever it goes. */
  private def carry(knowledge: CardKnowledge, site: SiteId, relic: RelicId)
      : CardKnowledge =
    val peekers = knowledge.siteRelics.collect {
      case (player, sites)
          if sites.getOrElse(site, Vector.empty).contains(relic) => player
    }
    peekers.foldLeft(knowledge) { (known, player) =>
      val sites = known.siteRelics(player)
      remember(known.copy(siteRelics = known.siteRelics.updated(player,
        sites.updated(site, sites(site).filterNot(_ == relic)))), player, relic)
    }

  /** Nobody knows `id` any more: it went into a pile other than a regional
    * discard, its pile was shuffled, or it lies in a temporary hand with a
    * card of the same back. */
  def forget(knowledge: CardKnowledge, id: CardId): CardKnowledge =
    CardKnowledge(
      siteRelics = knowledge.siteRelics.view.mapValues(_.view
        .mapValues(_.filterNot(_ == id)).toMap).toMap,
      advisers = knowledge.advisers.view.mapValues(_.filterNot(_ == id)).toMap,
      heldRelics = knowledge.heldRelics.view
        .mapValues(_.filterNot(_ == id)).toMap)
