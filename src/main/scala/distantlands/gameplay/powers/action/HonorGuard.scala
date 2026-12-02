package distantlands.gameplay.powers.action

import distantlands.catalog.{AdviserOnly, Denizen, ExecutableCatalog,
  PrintedPower}
import distantlands.gameplay.{AskOne, EffectiveSuit, OptionKind}
import distantlands.model._

object HonorGuardCard extends Denizen(DenizenId("251"), "Honor Guard", Suit.Order) with AdviserOnly:
  val power = PrintedPower(PowerId("denizen.honor-guard"),
    persistent = false, cost = Cost(favor = 2, favorBurnt = 1),
    text = "**ACTION:** Choose a player with no [suit-order] advisers " +
      "whose pawn is at your site. Bury a faceup adviser they have.")
  val powers: Vector[PrintedPower] = Vector(power)

/** Honor Guard (card 251, adviser-only), ACTION: place 2 favor on this card
  * and burn 1, then choose a player with no Order advisers whose pawn is at
  * your site, and bury a faceup adviser they have.
  *
  * One question, as Hunger asks: the faceup denizen advisers of every player
  * at the player's site who has no faceup Order adviser, in seat then adviser
  * order. The user holds Honor Guard, an Order adviser, so is never a
  * candidate. `Bury` ignores locked, so a locked adviser is a candidate. The
  * burial uses the standard returns: favor to the card's suit bank, secrets
  * to the player facedown. With no candidate the cost stays paid and one line
  * says so.
  *
  * Its line covers the generic Buried line.
  */
case object HonorGuard extends PaidAction(HonorGuardCard.power):
  val decisionId: String = "power.honor-guard.adviser"
  private val notes = NoteSet(id)
  override def noteKeys: Vector[NoteKey] = notes.declared
  /** "{Red} buried {card} from {Blue}'s advisers." */
  val buried: NoteKey = notes.key(NoteKey.Used, Vector(NotePart.Arg(0),
    NotePart.Text(" buried "), NotePart.Arg(1), NotePart.Text(" from "),
    NotePart.Arg(2), NotePart.Text("'s advisers.")))
  /** "No adviser could be buried." */
  val spared: NoteKey = notes.key("used.none", Vector(
    NotePart.Text("No adviser could be buried.")))

  override def narratedDecisions: Set[String] = Set(decisionId)

  def build(catalog: ExecutableCatalog, ready: ReadyGame, player: PlayerId,
      source: DecisionOptionRef)
      : Either[OathViolation, Operation] = Right(Sequence(Vector[Operation](
    Branch((live, _) => ask(catalog, live, player)),
    BuildOps((live, pending) => bury(catalog, live, player, pending)),
    Note(this.id, buriedNote(catalog, _, player, source), covers = true))))

  private final case class Candidate(owner: PlayerId, card: DenizenState)

  /** The faceup adviser to bury. */
  private val burial = AskOne(decisionId, OptionKind.denizen)

  private def ordered(catalog: ExecutableCatalog,
      ready: ReadyGame, owner: PlayerState): Boolean =
    owner.advisers.exists {
      case DenizenState(card, Orientation.FaceUp, _) =>
        EffectiveSuit.of(catalog, ready, card).contains(Suit.Order)
      case _ => false
    }

  private def candidates(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId): Vector[Candidate] =
    val site = ready.game.current.pawnSite(actor)
    for
      owner <- ready.game.current.players
      if site.nonEmpty && owner.pawnSite == site &&
        !ordered(catalog, ready, owner)
      card <- owner.advisers.collect {
        case card @ DenizenState(_, Orientation.FaceUp, _) => card }
    yield Candidate(owner.player, card)

  private def ask(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId): Vector[Operation] =
    candidates(catalog, ready, actor) match
      case Vector() => Vector.empty
      case found => Vector(burial.ask(actor, found.map(_.card.id))(
        DecisionQuery.ChooseOne(_,
          heading = Some("Honor Guard: bury a faceup adviser of a player " +
            "at your site with no Order adviser"))))

  /** No answer means no adviser could be buried. */
  private def bury(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId, pending: PendingTree)
      : Either[OathViolation, Vector[CoreOperation]] =
    burial.chosen(pending.answered) match
      case None => Right(Vector.empty)
      case Some(card) => buryOf(catalog, ready, actor, card)

  private def buryOf(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId,
      card: DenizenId): Either[OathViolation, Vector[CoreOperation]] =
    for
      chosen <- candidates(catalog, ready, actor).find(_.card.id == card)
        .toRight(OathViolation.InvalidEventOrder(
          s"${card.value} is not an adviser Honor Guard can bury"))
      suit = EffectiveSuit.of(catalog, ready, chosen.card.id)
      _ <- Either.cond(chosen.card.tokens.favor == 0 || suit.isDefined, (),
        OathViolation.InvalidEventOrder(
          s"no suit is known for ${chosen.card.id.value}"))
    yield Bury.standard(BuryableCard.Denizen(chosen.card.id),
      PositionedLocation(Location.PlayArea(chosen.owner)), suit,
      chosen.card.tokens.favor, chosen.card.tokens.secrets, actor)

  /** The chosen adviser, read where it stood before the bury step. */
  private def buriedNote(catalog: ExecutableCatalog,
      states: NoteStates, actor: PlayerId,
      source: DecisionOptionRef): Option[LogNote] =
    PowerSourceRef.of(source).flatMap(card =>
      burial.chosen(states.answered) match
        case None => Some(spared(card))
        case Some(chosen) => buriedLine(catalog, states, actor, card, chosen))

  private def buriedLine(catalog: ExecutableCatalog,
      states: NoteStates, actor: PlayerId,
      card: PowerSourceRef, chosen: DenizenId): Option[LogNote] = for
    step <- states.previous
    found <- candidates(catalog, step._1, actor).find(_.card.id == chosen)
  yield buried(card, NoteArg.Player(actor), NoteArg.Card(found.card.id),
    NoteArg.Player(found.owner))
