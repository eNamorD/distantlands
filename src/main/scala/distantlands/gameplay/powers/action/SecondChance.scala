package distantlands.gameplay.powers.action

import distantlands.catalog.{Denizen, ExecutableCatalog, PrintedPower}
import distantlands.gameplay.{LookupOne, EffectiveSuit, NoteSupport}
import distantlands.gameplay.powers.PlayerFacts
import distantlands.model._

object SecondChanceCard extends Denizen(DenizenId("181"), "Second Chance", Suit.Beast):
  val power = PrintedPower(PowerId("denizen.second-chance"),
    persistent = false, cost = Cost(secret = 1),
    text = "**ACTION:** Kill one warband on the board of a player who " +
      "has an [suit-order] or [suit-discord] adviser to gain one " +
      "warband.")
  val powers: Vector[PrintedPower] = Vector(power)

/** Second Chance (card 181), ACTION: place 1 secret on this card, then kill
  * one warband on the board of a player who has an Order or Discord adviser,
  * to gain one warband.
  *
  * The candidates are the players with a faceup Order or Discord denizen
  * adviser, the player included, in seat order. With none, the cost stays
  * paid and one line says so. The kill takes one warband from the chosen
  * board. The warband is gained only when one was killed, and in its own
  * step after the kill: a kill on the player's own board returns the warband
  * to the bank the gain takes from. The gain is best effort, so an empty
  * supply gives nothing.
  */
case object SecondChance extends PaidAction(SecondChanceCard.power):
  val decisionId: String = "power.second-chance.target"
  val Killed: Int = 1
  val Gained: Int = 1
  private val Suits: Set[Suit] = Set(Suit.Order, Suit.Discord)
  private val notes = NoteSet(id)
  override def noteKeys: Vector[NoteKey] = notes.declared
  /** "Killed {n} {Blue} warband, and {Red} gained {1 warband}." */
  val gained: NoteKey = notes.key(NoteKey.Used, Vector(NotePart.Text("Killed "),
    NotePart.Arg(0), NotePart.Text(" "), NotePart.Arg(1),
    NotePart.Plural(0, " warband, and ", " warbands, and "), NotePart.Arg(2),
    NotePart.Text(" gained "), NotePart.Arg(3), NotePart.Text(".")))
  /** "Killed {n} {Blue} warband." */
  val killedOnly: NoteKey = NoteSupport.killedKey(notes, "used.killed")
  /** "{Blue} had no warband to kill." */
  val spared: NoteKey = notes.key("used.spared", Vector(NotePart.Arg(0),
    NotePart.Text(" had no warband to kill.")))
  /** "No player had a faceup Order or Discord adviser." */
  val nobody: NoteKey = notes.key("used.none", Vector(NotePart.Text(
    "No player had a faceup Order or Discord adviser.")))

  override def narratedDecisions: Set[String] = Set(decisionId)

  /** The player whose warband to kill. */
  private val target = LookupOne[PlayerId](decisionId, player =>
    DecisionOption.Player(DecisionOptionRef.Player(player)))

  def build(catalog: ExecutableCatalog, ready: ReadyGame, player: PlayerId,
      source: DecisionOptionRef)
      : Either[OathViolation, Operation] = Right(Sequence(Vector[Operation](
    Branch((live, _) => ask(catalog, live, player, source)),
    Branch((live, pending) => strike(live, player, source, pending)))))

  /** The players with a faceup Order or Discord adviser, in seat order. */
  private def candidates(catalog: ExecutableCatalog,
      ready: ReadyGame): Vector[PlayerId] =
    ready.game.current.players.filter(_.advisers.exists {
      case DenizenState(card, Orientation.FaceUp, _) =>
        EffectiveSuit.of(catalog, ready, card).exists(Suits.contains)
      case _ => false
    }).map(_.player)

  private def ask(catalog: ExecutableCatalog, ready: ReadyGame, actor: PlayerId,
      source: DecisionOptionRef): Vector[Operation] =
    candidates(catalog, ready) match
      case Vector() =>
        Vector(Note(this.id, _ => PowerSourceRef.of(source).map(nobody(_))))
      case found => Vector(target.ask(actor, found)(DecisionQuery.ChooseOne(_,
        heading = Some("Second Chance: kill a warband on the board of a " +
          "player with a faceup Order or Discord adviser"))))

  /** Read once the target is chosen: with a warband on its board, the kill,
    * then the gain as its own step, then the line; with none, the line. */
  private def strike(ready: ReadyGame, actor: PlayerId,
      source: DecisionOptionRef, pending: PendingTree): Vector[Operation] =
    // Every player, a superset of the candidates offered.
    this.target.chosen(pending.answered,
        ready.game.current.players.map(_.player)).toVector.flatMap { target =>
      val held = PlayerFacts.player(ready, target)
        .fold(_ => 0, _.board.warbands)
      if held == 0 then Vector(Note(this.id, _ => PowerSourceRef.of(source)
        .map(spared(_, NoteArg.Player(target)))))
      else Vector(
        BuildOps((live, _) => PlayerFacts.forceKind(live, target).map(kind =>
          Vector(Kill(Piece.Warbands(kind, Killed),
            PositionedLocation(Location.PlayArea(target)))))),
        BuildOps((live, _) => PlayerFacts.forceKind(live, actor).map(kind =>
          Vector(Gain.Warbands(actor, kind, Gained)))),
        Note(this.id, gainNote(_, actor, target, source)))
    }

  /** The player's warband change in the step before the note: the gain's,
    * or nothing when the empty supply skipped it. */
  private def gainNote(states: NoteStates, actor: PlayerId, target: PlayerId,
      source: DecisionOptionRef): Option[LogNote] =
    PowerSourceRef.of(source).map { card =>
      val got = states.previous.fold(0)(NoteSupport.warbands(_, actor))
      if got > 0 then gained(card, NoteArg.Number(Killed),
        NoteArg.Player(target), NoteArg.Player(actor),
        NoteArg.Amount(got, NoteUnit.Warband))
      else killedOnly(card, NoteArg.Number(Killed), NoteArg.Player(target))
    }
