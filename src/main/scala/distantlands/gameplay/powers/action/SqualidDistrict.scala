package distantlands.gameplay.powers.action

import distantlands.catalog.ExecutableCatalog
import distantlands.gameplay.actions.CardPlay
import distantlands.gameplay.actions.negotiation.FestivalDistrictCard
import distantlands.gameplay.powers.AskMany
import distantlands.model._

/** Squalid District (E21, ruined), ACTION: place 1 favor on this card and
  * burn 1, discard any number of your facedown advisers, then draw that
  * many denizens from the bottom of the world deck as facedown advisers
  * (catalog batch 9, slice 9).
  *
  * The question is a choose-many over the user's facedown adviser slots,
  * which names no facedown card. Each chosen adviser is discarded as card
  * play discards one, to the region after the pawn's; a Vision goes the
  * same way. Then as many cards are drawn from the deck's bottom into the
  * play area facedown, as Horned Mask takes a card, whatever they are: a
  * Vision drawn becomes a facedown adviser and advances the Visions Drawn
  * track, once per Vision, since the draw is no Search (owner's ruling,
  * catalog batch 9, "Rulings made while implementing"). The deck running
  * out draws fewer. With no facedown adviser nothing is asked and the cost
  * stays paid. Its line: "Discarded 2 facedown advisers and drew 2 cards
  * facedown." The intact face, Festival District, is a
  * Negotiation power
  * ([[distantlands.gameplay.actions.negotiation.NegotiationAdvisers]]).
  */
case object SqualidDistrict
    extends PaidAction(FestivalDistrictCard.ruined.power):
  val decisionId: String = "power.squalid-district.advisers"
  val heading: String = "Squalid District: discard which facedown advisers?"
  private val notes = NoteSet(id)
  override def noteKeys: Vector[NoteKey] = notes.declared
  /** "Discarded {2} facedown advisers and drew {2} cards facedown." */
  val swapped: NoteKey = notes.key(NoteKey.Used, Vector(
    NotePart.Text("Discarded "), NotePart.Arg(0),
    NotePart.Plural(0, " facedown adviser and drew ",
      " facedown advisers and drew "), NotePart.Arg(1),
    NotePart.Plural(1, " card facedown.", " cards facedown.")))
  /** "Discarded no adviser." */
  val nothing: NoteKey = notes.key("used.none", Vector(
    NotePart.Text("Discarded no adviser.")))

  /** A facedown adviser of the user: its slot and its card. */
  final case class Facedown(slot: Int, card: WorldCardId)

  /** The user's facedown advisers, in adviser order. */
  def facedown(ready: ReadyGame, player: PlayerId): Vector[Facedown] =
    ready.game.current.player(player).toVector
      .flatMap(_.advisers.zipWithIndex).collect {
        case (DenizenState(card, Orientation.FaceDown, _), slot) =>
          Facedown(slot, card)
        case (VisionState(card, Orientation.FaceDown), slot) =>
          Facedown(slot, card)
      }

  /** The facedown advisers `player` discards, each by its slot. */
  private def discarding(player: PlayerId) = AskMany[Facedown](decisionId,
    held => DecisionOption.AdviserSlot(
      DecisionOptionRef.AdviserSlot(player, held.slot)))

  /** The line, read from the step: what left the advisers and what the
    * deck gave back. The advisers before the step are those offered. */
  private def line(player: PlayerId)(states: NoteStates): Option[LogNote] =
    val card = PowerSourceRef.Card(FestivalDistrictCard.id)
    states.previous.map { (before, after) =>
      val chosen = discarding(player).chosen(states.answered,
        facedown(before, player)).fold(0)(_.size)
      if chosen == 0 then nothing(card)
      else
        val deckBefore = before.game.current.commonCards.worldDeck.size
        val drawnCount = deckBefore - after.game.current.commonCards
          .worldDeck.size
        swapped(card, NoteArg.Number(chosen), NoteArg.Number(drawnCount))
    }

  override def narratedDecisions: Set[String] = Set(decisionId)

  def build(catalog: ExecutableCatalog, ready: ReadyGame, player: PlayerId,
      source: DecisionOptionRef)
      : Either[OathViolation, Operation] = Right(Sequence(Vector[Operation](
    Branch((live, _) => Option.when(facedown(live, player).nonEmpty)(
      discarding(player).ask(player, facedown(live, player))(
        DecisionQuery.ChooseMany(0, facedown(live, player).size, _,
          heading = Some(heading)))).toVector),
    BuildOps((live, pending) => swap(catalog, live, player, pending),
      required = true),
    Note(id, line(player)))))

  private def swap(catalog: ExecutableCatalog,
      ready: ReadyGame, player: PlayerId, pending: PendingTree)
      : Either[OathViolation, Vector[CoreOperation]] =
    val offered = facedown(ready, player)
    val chosen = discarding(player).chosen(pending.answered, offered)
      .getOrElse(Vector.empty)
    val held = offered.filter(chosen.contains)
    for
      region <- CardPlay.discardRegion(ready, player).toRight(
        OathViolation.PawnSiteMissing(player))
      discards <- OathViolation.traverse(held)(adviser =>
        discard(catalog, adviser.card, player, region))
    yield discards ++ drawn(ready, player, held.size)

  private def discard(catalog: ExecutableCatalog,
      card: WorldCardId, player: PlayerId, region: Region)
      : Either[OathViolation, CoreOperation] =
    val from = PositionedLocation(Location.PlayArea(player))
    card match
      case vision: VisionId =>
        Right(Discard.Vision(vision, from, region))
      case denizen: DenizenId => catalog.suitOf(denizen)
        .toRight(OathViolation.UnknownWorldCard(denizen))
        .map(suit => Discard.Denizen(denizen, from, region, suit, 0, 0,
          player, required = true, cause = Some(DiscardCause(id))))

  /** Up to `count` cards from the deck's bottom, bottom first, each into
    * the play area facedown; each Vision among them advances the Visions
    * Drawn track. Each card is at the bottom when its turn comes, which is
    * the end the move names. */
  private def drawn(ready: ReadyGame, player: PlayerId, count: Int)
      : Vector[CoreOperation] =
    ready.game.current.commonCards.worldDeck.reverse.take(count)
      .flatMap(card => Move(Piece.Card(card),
        PositionedLocation(Location.Deck(CardDeck.World),
          StackPosition.Bottom),
        PositionedLocation(Location.PlayArea(player)),
        resultingOrientation = Some(Orientation.FaceDown),
        by = Some(player)) +:
        Option.when(card.isInstanceOf[VisionId])(AdvanceVisionsDrawn)
          .toVector)
