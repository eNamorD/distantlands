package distantlands.gameplay.powers.action

import distantlands.catalog.{ExecutableCatalog, PrintedPower, Relic}
import distantlands.gameplay.LookupOne
import distantlands.gameplay.powers.PlayerFacts
import distantlands.model._

object MagicCarpetCard extends Relic(RelicId("R39"), "Magic Carpet", value = 51, defense = 1):
  val power = PrintedPower(PowerId("relic.magic-carpet"),
    persistent = false, cost = Cost.free,
    text = "**ACTION:** Place your pawn at any site. Then, discard " +
      "Magic Carpet or give it to a player at a different site.")
  val powers: Vector[PrintedPower] = Vector(power)

/** Magic Carpet (relic R39), ACTION, no cost: place your pawn at any site,
  * then discard the Carpet or give it to a player whose pawn is at a site
  * different from your new one.
  *
  * The first decision names the site, and the move is skipped when it is the
  * current site. The second is a live `Branch` after the move, so it reads the
  * new pawn site. It is not asked when nobody is eligible: the Carpet is then
  * discarded.
  */
case object MagicCarpet extends PaidAction(MagicCarpetCard.power):
  val siteDecisionId: String = "power.magic-carpet.site"
  val fateDecisionId: String = "power.magic-carpet.fate"
  val discard: DecisionOptionRef.Button = DecisionOptionRef.Button("discard")
  /** The player given the Carpet, or `None` to discard it. */
  private val fate = LookupOne[Option[PlayerId]](fateDecisionId, {
    case Some(taker) => DecisionOption.Player(DecisionOptionRef.Player(taker))
    case None => DecisionOption.Button(discard, "Discard Magic Carpet")
  })
  private val notes = NoteSet(id)
  val placed: NoteKey = PawnMoves.placedKey(notes, NoteKey.Used)
  val givenAway: NoteKey = notes.key("given", Vector(NotePart.Text("Given to "),
    NotePart.Arg(0), NotePart.Text(".")))
  val discarded: NoteKey = notes.key("discarded", Vector(
    NotePart.Text("Discarded.")))
  override def noteKeys: Vector[NoteKey] = notes.declared
  override def narratedDecisions: Set[String] =
    Set(siteDecisionId, fateDecisionId)

  def build(catalog: ExecutableCatalog, ready: ReadyGame, player: PlayerId,
      source: DecisionOptionRef)
      : Either[OathViolation, Operation] = source match
    case DecisionOptionRef.Relic(carpet) => Right(Sequence(Vector[Operation](
      PawnMoves.siteChoice(siteDecisionId, player,
        ready.game.current.map.inPlay,
        "Magic Carpet: choose the site to place your pawn at"),
      BuildOps((state, pending) => PawnMoves.chosenSite(pending,
        siteDecisionId).flatMap(PawnMoves.relocate(state, player, _))),
      Note(id, PawnMoves.placedNote(placed, source, player)),
      Branch((state, _) => ask(state, player)),
      BuildOps((state, pending) => settle(state, player, carpet, pending)),
      Note(id, fateNote(_, source)))))
    case other => Left(OathViolation.InvalidEventOrder(
      s"${other.kind} is not a relic source"))

  /** The fate question is not asked when nobody may take the Carpet, and it
    * is then discarded. */
  private def fateNote(states: NoteStates, source: DecisionOptionRef)
      : Option[LogNote] = PowerSourceRef.of(source).map(card =>
    taker(states.answered, states.now) match
      case Some(taker) => givenAway(card, NoteArg.Player(taker))
      case None => discarded(card))

  /** The player given the Carpet, if one was. Every seated player is a
    * superset of the takers offered. */
  private def taker(answered: Vector[Answered], ready: ReadyGame)
      : Option[PlayerId] =
    fate.chosen(answered, None +: ready.game.current.players.map(player =>
      Some(player.player))).flatten

  private def ask(ready: ReadyGame, player: PlayerId): Vector[Operation] =
    val takers = PawnMoves.atOtherSites(ready, player)
    if takers.isEmpty then Vector.empty
    else Vector(fate.ask(player, None +: takers.map(Some(_)))(
      DecisionQuery.ChooseOne(_,
      heading = Some("Magic Carpet: discard it, or give it to a player at " +
        "another site"))))

  private def settle(ready: ReadyGame, player: PlayerId, carpet: RelicId,
      pending: PendingTree): Either[OathViolation, Vector[CoreOperation]] =
    for
      held <- PlayerFacts.player(ready, player)
      relic <- held.relics.find(_.id == carpet).toRight(
        OathViolation.InvalidEventOrder(
          s"${carpet.value} is not held by ${player.value}"))
    yield taker(pending.answered, ready) match
      case Some(taker) => Vector[CoreOperation](
        Give(Piece.Card(carpet), player, Location.PlayArea(player),
          Location.PlayArea(taker)))
      case _ => Vector[CoreOperation](Discard.Relic(carpet,
        PositionedLocation(Location.PlayArea(player)), relic.tokens.secrets,
        player))
