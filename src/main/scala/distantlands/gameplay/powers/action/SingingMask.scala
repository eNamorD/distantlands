package distantlands.gameplay.powers.action

import distantlands.catalog.{ExecutableCatalog, PrintedPower, Relic}
import distantlands.gameplay.{AskOne, NoteSupport, OptionKind}
import distantlands.gameplay.powers.PowerAnswers
import distantlands.model._

object SingingMaskCard extends Relic(RelicId("R28"), "Singing Mask", value = 54, defense = 1):
  val power = PrintedPower(PowerId("relic.singing-mask"),
    persistent = false, cost = Cost(secret = 1),
    text = "**ACTION:** Choose a denizen at your site. Move up to " +
      "[favor] [favor] between the matching favor bank and the " +
      "People's Favor.")
  val powers: Vector[PrintedPower] = Vector(power)

/** Singing Mask (relic R28), ACTION: place 1 secret on this relic, choose a
  * denizen at your site, and move up to 2 favor between the matching favor
  * bank and the People's Favor, whoever holds it.
  *
  * Three questions, read live after the cost. The card: each faceup denizen
  * and ruined edifice at the pawn's site, in site order ([[SiteCards]]),
  * whose suit's bank or the People's Favor holds favor. The direction, only
  * when both hold favor; otherwise the side that holds favor gives. The
  * amount, from 0 to 2, at most what the giving side holds. The move is one
  * `Move`. With no card to choose nothing is asked, and with nothing moved
  * one line says so. No generic line exists for the move.
  */
case object SingingMask extends PaidAction(SingingMaskCard.power):
  val cardDecisionId: String = "power.singing-mask.card"
  val directionDecisionId: String = "power.singing-mask.direction"
  val amountDecisionId: String = "power.singing-mask.amount"
  /** The most favor it moves. */
  val Most: Int = 2
  val toBanner: DecisionOptionRef.Button =
    DecisionOptionRef.Button("to-peoples-favor")
  val toBank: DecisionOptionRef.Button = DecisionOptionRef.Button("to-bank")
  private val notes = NoteSet(id)
  override def noteKeys: Vector[NoteKey] = notes.declared
  /** "Moved {n favor} from {the Beast bank} to the {People's Favor}." */
  val moved: NoteKey = notes.key(NoteKey.Used, Vector(NotePart.Text("Moved "),
    NotePart.Arg(0), NotePart.Text(" from "), NotePart.Arg(1),
    NotePart.Text(" to the "), NotePart.Arg(2), NotePart.Text(".")))
  /** "Moved {n favor} from the {People's Favor} to {the Beast bank}." */
  val returned: NoteKey = notes.key("used.returned", Vector(
    NotePart.Text("Moved "), NotePart.Arg(0), NotePart.Text(" from the "),
    NotePart.Arg(1), NotePart.Text(" to "), NotePart.Arg(2),
    NotePart.Text(".")))
  /** "No favor moved." */
  val nothing: NoteKey = notes.key("used.none", Vector(
    NotePart.Text("No favor moved.")))

  private val siteCards = new SiteCards(Suit.all.toSet)
  private val banner =
    PositionedLocation(Location.OnBanner(Banner.PeoplesFavor))

  override def narratedDecisions: Set[String] =
    Set(cardDecisionId, directionDecisionId, amountDecisionId)

  /** A card at the pawn's site: a denizen or a ruined edifice. */
  private val picking =
    AskOne(cardDecisionId, OptionKind.denizen.or(OptionKind.edifice))
  /** The way favor moves for `suit`: `true` onto the People's Favor, which
    * is offered first. */
  private def direction(suit: Suit) = AskOne(directionDecisionId,
    OptionKind.yesNo(toBanner, "Move favor to the People's Favor",
      toBank, s"Move favor to the $suit bank"))
  private val ways: Vector[Boolean] = Vector(true, false)

  /** The card as the card question offers it. */
  private def picked(card: SiteDenizenState): Either[DenizenId, EdificeId] =
    card match
      case denizen: DenizenState => Left(denizen.id)
      case edifice: EdificeState => Right(edifice.id)

  def build(catalog: ExecutableCatalog, ready: ReadyGame, player: PlayerId,
      source: DecisionOptionRef)
      : Either[OathViolation, Operation] = Right(Sequence(Vector[Operation](
    Branch((live, _) => askCard(catalog, live, player)),
    Branch((live, pending) => askDirection(catalog, live, player, pending)),
    Branch((live, pending) => askAmount(catalog, live, player, pending)),
    BuildOps((live, pending) => Right(move(catalog, live, player, pending))),
    Note(this.id, movedNote(_, source)))))

  private def stock(ready: ReadyGame, suit: Suit): Int =
    ready.banks.favor.getOrElse(suit, 0)

  private def onBanner(ready: ReadyGame): Int =
    ready.game.current.banners.peoplesFavor.favor

  /** The cards at the pawn's site with favor to move, each with its suit. */
  private def cards(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId)
      : Vector[(SiteDenizenState, Suit)] =
    ready.game.current.pawnSite(actor).toVector
      .flatMap(siteCards.at(catalog, ready, _))
      .filter((_, suit) => stock(ready, suit) > 0 || onBanner(ready) > 0)

  private def askCard(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId): Vector[Operation] =
    cards(catalog, ready, actor) match
      case Vector() => Vector.empty
      case found => Vector(picking.ask(actor, found.map(_._1).map(picked))(
        DecisionQuery.ChooseOne(_,
          heading = Some("Singing Mask: choose a card at your site"))))

  /** The chosen card's suit. */
  private def suitChosen(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId,
      pending: PendingTree): Option[Suit] = for
    answer <- picking.chosen(pending.answered)
    (_, suit) <- cards(catalog, ready, actor)
      .find((card, _) => picked(card) == answer)
  yield suit

  /** The ways favor can move for `suit`, toward the People's Favor first:
    * `true` onto it. */
  private def directions(ready: ReadyGame, suit: Suit): Vector[Boolean] =
    Option.when(stock(ready, suit) > 0)(true).toVector ++
      Option.when(onBanner(ready) > 0)(false)

  private def askDirection(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId,
      pending: PendingTree): Vector[Operation] =
    suitChosen(catalog, ready, actor, pending).toVector.flatMap(suit =>
      if directions(ready, suit).size < 2 then Vector.empty
      else Vector(direction(suit).ask(actor, ways)(DecisionQuery.ChooseOne(_,
        heading = Some("Singing Mask: choose which way the favor moves")))))

  /** The chosen suit and its way: the only open one, or the answer. */
  private def way(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId, pending: PendingTree)
      : Option[(Suit, Boolean)] =
    suitChosen(catalog, ready, actor, pending).flatMap(suit =>
      directions(ready, suit) match
        case Vector(only) => Some(suit -> only)
        case Vector(_, _) => direction(suit).chosen(pending.answered)
          .map(suit -> _)
        case _ => None)

  /** The favor the giving side holds. */
  private def giving(ready: ReadyGame, suit: Suit, ontoBanner: Boolean): Int =
    if ontoBanner then stock(ready, suit) else onBanner(ready)

  private def askAmount(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId,
      pending: PendingTree): Vector[Operation] =
    way(catalog, ready, actor, pending).toVector.map((suit, ontoBanner) =>
      Decide(amountDecisionId, actor, DecisionQuery.ChooseAmount(0,
        math.min(Most, giving(ready, suit, ontoBanner)),
        Some("Singing Mask: move up to 2 favor"), "Move favor")))

  private def move(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId, pending: PendingTree)
      : Vector[CoreOperation] = (for
    (suit, ontoBanner) <- way(catalog, ready, actor, pending)
    amount <- PowerAnswers.amount(pending.answered, amountDecisionId)
    if amount > 0
    bank = PositionedLocation(Location.FavorBank(suit))
  yield
    if ontoBanner then Move(Piece.Favor(amount), bank, banner)
    else Move(Piece.Favor(amount), banner, bank)).toVector

  /** The move the step before the note made, or that none did. */
  private def movedNote(states: NoteStates, source: DecisionOptionRef)
      : Option[LogNote] = PowerSourceRef.of(source).map(card =>
    states.previous.flatMap(restated(card, _)).getOrElse(nothing(card)))

  /** Favor onto the People's Favor from the bank that lost it, or off it to
    * the bank that gained it. */
  private def restated(card: PowerSourceRef, step: NoteSupport.Step)
      : Option[LogNote] =
    val (before, after) = step
    val change = onBanner(after) - onBanner(before)
    if change > 0 then NoteSupport.bankPaid(step).map(suit => moved(card,
      NoteArg.Amount(change, NoteUnit.Favor), NoteArg.Bank(suit),
      NoteArg.Banner(Banner.PeoplesFavor)))
    else if change < 0 then Suit.all.find(suit =>
        stock(after, suit) > stock(before, suit)).map(suit => returned(card,
      NoteArg.Amount(-change, NoteUnit.Favor),
      NoteArg.Banner(Banner.PeoplesFavor), NoteArg.Bank(suit)))
    else None
