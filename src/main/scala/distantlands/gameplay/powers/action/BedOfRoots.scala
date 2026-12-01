package distantlands.gameplay.powers.action

import distantlands.catalog.{Denizen, ExecutableCatalog, PrintedPower, SiteOnly}
import distantlands.gameplay.{AskOne, EffectiveSuit, NoteSupport, OptionKind}
import distantlands.gameplay.powers.PlayerFacts
import distantlands.model._

object BedOfRootsCard extends Denizen(DenizenId("212"), "Bed of Roots", Suit.Beast) with SiteOnly:
  val power = PrintedPower(PowerId("denizen.bed-of-roots"),
    persistent = false, cost = Cost(favorBurnt = 3),
    text = "**ACTION:** Bury a faceup adviser you have _(even if " +
      "locked)_ to gain [secret] [secret].")
  val powers: Vector[PrintedPower] = Vector(power)

/** Bed of Roots (card 212, site-only), ACTION: burn 3 favor, then bury a
  * faceup adviser you have, even if locked, to gain 2 secrets.
  *
  * The candidates are the player's faceup denizen advisers, in adviser
  * order. A Vision is not an adviser of that kind, and a facedown adviser is
  * not faceup. `Bury` ignores locked. The question is always asked, and
  * with no candidate it is its Continue screen. The bury and the gain run as one required
  * batch, so the gain comes only with the bury. The bury uses the standard
  * returns: favor to the card's suit bank, secrets to the player facedown.
  * With no candidate the cost stays paid and nothing else happens.
  *
  * Its line names the card and the secrets gained, not those returned, and
  * covers the generic Buried and gain lines.
  */
case object BedOfRoots extends PaidAction(BedOfRootsCard.power):
  val decisionId: String = "power.bed-of-roots.adviser"
  val Gained: Int = 2
  private val notes = NoteSet(id)
  override def noteKeys: Vector[NoteKey] = notes.declared
  /** "{Red} buried {card} and gained {n secrets}." */
  val buried: NoteKey = notes.key(NoteKey.Used, Vector(NotePart.Arg(0),
    NotePart.Text(" buried "), NotePart.Arg(1),
    NotePart.Text(" and gained "), NotePart.Arg(2), NotePart.Text(".")))
  /** "{Red} had no faceup adviser." */
  val bare: NoteKey = notes.key("used.none", Vector(NotePart.Arg(0),
    NotePart.Text(" had no faceup adviser.")))

  /** The adviser to bury. */
  private val burial = AskOne(decisionId, OptionKind.denizen)

  /** The player's faceup denizen advisers, in adviser order. */
  private def candidates(ready: ReadyGame, player: PlayerId)
      : Vector[DenizenState] =
    PlayerFacts.player(ready, player).toOption.toVector.flatMap(_.advisers
      .collect { case card @ DenizenState(_, Orientation.FaceUp, _) => card })

  override def narratedDecisions: Set[String] = Set(decisionId)

  def build(catalog: ExecutableCatalog, ready: ReadyGame, player: PlayerId,
      source: DecisionOptionRef)
      : Either[OathViolation, Operation] = Right(Sequence(Vector[Operation](
    Branch((live, _) => ask(live, player)),
    BuildOps((live, pending) => bury(catalog, live, player, pending),
      required = true),
    Note(this.id, buriedNote(_, player, source), covers = true))))

  private def ask(ready: ReadyGame, player: PlayerId): Vector[Operation] =
    Vector(burial.ask(player, candidates(ready, player).map(_.id))(
      DecisionQuery.ChooseOne(_,
        heading = Some("Bed of Roots: bury one of your faceup advisers to " +
          "gain 2 secrets"))).copy(passWhenEmpty = true))

  /** No answer means the player had no faceup adviser to offer. */
  private def bury(catalog: ExecutableCatalog,
      ready: ReadyGame, player: PlayerId, pending: PendingTree)
      : Either[OathViolation, Vector[CoreOperation]] =
    burial.chosen(pending.answered) match
      case None => Right(Vector.empty)
      case Some(card) =>
        for
          chosen <- candidates(ready, player).find(_.id == card)
            .toRight(OathViolation.InvalidEventOrder(
              s"${DecisionOptionRef.Denizen(card).wireId} is not a faceup " +
                "adviser Bed of Roots can bury"))
          suit = EffectiveSuit.of(catalog, ready, chosen.id)
          _ <- Either.cond(chosen.tokens.favor == 0 || suit.isDefined, (),
            OathViolation.InvalidEventOrder(
              s"no suit is known for ${chosen.id.value}"))
        yield Bury.standard(BuryableCard.Denizen(chosen.id),
          PositionedLocation(Location.PlayArea(player)), suit,
          chosen.tokens.favor, chosen.tokens.secrets, player) :+
          Gain.Secrets(player, Gained)

  /** The adviser the step before the note took from the player, read where
    * it stood before. No adviser taken means there was none to bury. */
  private def buriedNote(states: NoteStates, player: PlayerId,
      source: DecisionOptionRef): Option[LogNote] =
    PowerSourceRef.of(source).map(card => (for
      step <- states.previous
      chosen <- candidates(step._1, player).find(before =>
        !candidates(step._2, player).exists(_.id == before.id))
    yield buried(card, NoteArg.Player(player), NoteArg.Card(chosen.id),
      NoteArg.Amount(NoteSupport.secrets(step, player) -
        chosen.tokens.secrets, NoteUnit.Secret)))
      .getOrElse(bare(card, NoteArg.Player(player))))
