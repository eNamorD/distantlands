package distantlands.gameplay.powers.action

import distantlands.catalog.{AdviserOnly, Denizen, ExecutableCatalog,
  PrintedPower}
import distantlands.gameplay.actions.dice.RollStep
import distantlands.gameplay.powers.AskOne
import distantlands.gameplay.powers.targeting.LostTongue
import distantlands.model._

object RelicThiefCard extends Denizen(DenizenId("95"), "Relic Thief", Suit.Discord) with AdviserOnly:
  val power = PrintedPower(PowerId("denizen.relic-thief"),
    persistent = false, cost = Cost(favor = 1, secret = 1),
    text = "**ACTION:** Choose a faceup relic held by a player " +
      "whose pawn is at your site. Roll [defense-die] equal to " +
      "its defense (min 1). If you roll no [shield], take it.")
  val powers: Vector[PrintedPower] = Vector(power)

/** Relic Thief (card 95, adviser-only), ACTION: place 1 favor and 1 secret
  * on this card, then choose a faceup relic held by another player whose
  * pawn is at your site, roll defense dice equal to its defense, and take it
  * if no shield is rolled.
  *
  * The relics are read live after the cost, in seat then relic order. A
  * relic Lost Tongue keeps the player from taking is not offered: the search
  * stops at the roll, so the `Take` its restriction refuses after the roll
  * would not hide the relic, and the command would fail after the dice. The
  * roll is automatic, from the walker's dice, on its own pool. The card prints "(min 1)", so a
  * relic of defense 0 still rolls one die. "No shield" is a shield total of
  * 0, so a Doubler alone is no shield. The take is one `Take`. With no relic
  * to choose, the cost stays paid and one line says so.
  *
  * No generic line exists for the take, so the line covers nothing, and the
  * roll keeps its "Rolled" line.
  */
case object RelicThief extends PaidAction(RelicThiefCard.power):
  val decisionId: String = "power.relic-thief.relic"
  /** Its own dice pool. */
  val pool: PoolKey = PoolKey("relic-thief")
  private val notes = NoteSet(id)
  override def noteKeys: Vector[NoteKey] = notes.declared
  /** "Rolled no shield and took {relic} from {Blue}." */
  val took: NoteKey = notes.key(NoteKey.Used, Vector(
    NotePart.Text("Rolled no shield and took "), NotePart.Arg(0),
    NotePart.Text(" from "), NotePart.Arg(1), NotePart.Text(".")))
  /** "Rolled a shield; {Blue} kept {relic}." */
  val kept: NoteKey = notes.key("used.kept", Vector(
    NotePart.Text("Rolled a shield; "), NotePart.Arg(0),
    NotePart.Text(" kept "), NotePart.Arg(1), NotePart.Text(".")))
  /** "No faceup relic could be taken." */
  val nothing: NoteKey = notes.key("used.none", Vector(
    NotePart.Text("No faceup relic could be taken.")))

  private val lostTongue = LostTongue

  override def narratedDecisions: Set[String] = Set(decisionId)

  def build(catalog: ExecutableCatalog, ready: ReadyGame, player: PlayerId,
      source: DecisionOptionRef)
      : Either[OathViolation, Operation] = Right(Sequence(Vector[Operation](
    Branch((live, _) => ask(catalog, live, player)),
    Branch((live, pending) => roll(catalog, live, player, pending)),
    BuildOps((live, pending) => Right(steal(catalog, live, player, pending))),
    Note(this.id, stolenNote(_, player, source)))))

  private final case class Target(owner: PlayerId, relic: RelicId)

  /** A relic to steal, with the player holding it. */
  private val stealing = AskOne[Target](decisionId, target =>
    DecisionOption.Relic(DecisionOptionRef.Relic(target.relic)))

  /** The faceup relics of the other players at the player's site that Lost
    * Tongue leaves takeable, in seat then relic order. */
  private def targets(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId): Vector[Target] =
    for
      other <- PawnMoves.othersAtSite(ready, actor)
      if !lostTongue.protects(catalog, ready, actor, other.player)
      relic <- other.relics.collect {
        case RelicState(id, Orientation.FaceUp, _) => id }
    yield Target(other.player, relic)

  private def ask(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId): Vector[Operation] =
    targets(catalog, ready, actor) match
      case Vector() => Vector.empty
      case found => Vector(stealing.ask(actor, found)(DecisionQuery.ChooseOne(_,
        heading = Some("Relic Thief: choose a faceup relic held by a player " +
          "at your site"))))

  private def chosen(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId, pending: PendingTree)
      : Option[Target] =
    stealing.chosen(pending.answered, targets(catalog, ready, actor))

  private def defense(catalog: ExecutableCatalog, relic: RelicId): Int =
    catalog.relic(relic).fold(0)(_.defense)

  /** The chosen relic's defense dice, rolled at once: at least one. */
  private def roll(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId, pending: PendingTree)
      : Vector[Operation] = chosen(catalog, ready, actor, pending)
    .map(target => defense(catalog, target.relic).max(1)).toVector
    .flatMap(dice => Vector[Operation](ModifyDicePool(pool, dice),
      RollStep(pool, DiceSpec(DiceKind.Defense), Some(actor))))

  /** The take, when the roll shows no shield. */
  private def steal(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId, pending: PendingTree)
      : Vector[CoreOperation] =
    chosen(catalog, ready, actor, pending).filter(target =>
      RollResults.score(ready, pool) == 0)
    .toVector.map(target => Take(Piece.Card(target.relic), actor,
      Location.PlayArea(target.owner), Location.PlayArea(actor)))

  /** Whether the relic changed hands: the player holds it now, taken from
    * whoever held it before the step, or its holder kept it. */
  private def stolenNote(states: NoteStates, actor: PlayerId,
      source: DecisionOptionRef): Option[LogNote] =
    PowerSourceRef.of(source).map(card =>
      // The chosen relic is held by the actor or kept by its owner, so
      // every relic held now is a superset of those offered.
      stealing.chosen(states.answered, held(states.now)) match
        case Some(Target(holder, relic)) if holder == actor => states.previous
          .flatMap { case (before, _) => holderOf(before, relic) }
          .fold(nothing(card))(owner =>
            took(card, NoteArg.Card(relic), NoteArg.Player(owner)))
        case Some(Target(owner, relic)) =>
          kept(card, NoteArg.Player(owner), NoteArg.Card(relic))
        case None => nothing(card))

  /** Every relic a player holds, with its holder. */
  private def held(ready: ReadyGame): Vector[Target] =
    for
      player <- ready.game.current.players
      relic <- player.relics
    yield Target(player.player, relic.id)

  private def holderOf(ready: ReadyGame, relic: RelicId): Option[PlayerId] =
    ready.game.current.players.find(_.relics.exists(_.id == relic))
      .map(_.player)
