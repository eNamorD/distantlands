package distantlands.gameplay.powers.action

import distantlands.catalog.{Denizen, ExecutableCatalog, PrintedPower, SiteOnly}
import distantlands.gameplay.EffectiveSuit
import distantlands.gameplay.powers.{AskOne, PowerAnswers, SiteRoom}
import distantlands.model._

object ResettleCard extends Denizen(DenizenId("159"), "Resettle", Suit.Nomad) with SiteOnly:
  val power = PrintedPower(PowerId("denizen.resettle"),
    persistent = false, cost = Cost.free,
    text = "**ACTION:** Move a faceup [suit-nomad] card from any " +
      "player's advisers to any site.")
  val powers: Vector[PrintedPower] = Vector(power)

/** Resettle (card 159, site-only), ACTION, free: move a faceup Nomad card
  * from any player's advisers to any site.
  *
  * Two questions. The first offers every player's faceup Nomad denizen
  * advisers, the actor's own included, in seat then adviser order, read
  * live, and only while some site in play has room ([[SiteRoom]]). The
  * second offers every site in play with room, in map order, Resettle's own
  * included. The move is one `Move` in a required batch, so the search hides
  * an adviser-only or locked adviser, which every site refuses, and the
  * first question shows Continue when nothing can be chosen, with no
  * candidate too. The card carries its favor and secrets. After Continue
  * one line says nothing moved.
  */
case object Resettle extends PaidAction(ResettleCard.power):
  val adviserDecisionId: String = "power.resettle.adviser"
  val siteDecisionId: String = "power.resettle.site"
  private val notes = NoteSet(id)
  override def noteKeys: Vector[NoteKey] = notes.declared
  /** "Moved {Blue}'s {card} to {site}." */
  val moved: NoteKey = notes.key(NoteKey.Used, Vector(NotePart.Text("Moved "),
    NotePart.Arg(0), NotePart.Text("'s "), NotePart.Arg(1),
    NotePart.Text(" to "), NotePart.Arg(2), NotePart.Text(".")))
  /** "No Nomad adviser could be moved." */
  val nothing: NoteKey = notes.key("used.none", Vector(
    NotePart.Text("No Nomad adviser could be moved.")))

  override def narratedDecisions: Set[String] =
    Set(adviserDecisionId, siteDecisionId)

  def build(catalog: ExecutableCatalog, ready: ReadyGame, player: PlayerId,
      source: DecisionOptionRef)
      : Either[OathViolation, Operation] = Right(Sequence(Vector[Operation](
    Branch((live, _) => askAdviser(catalog, live, player)),
    Branch((live, pending) => askSite(catalog, live, player, pending)),
    BuildOps((live, pending) => move(catalog, live, pending), required = true),
    Note(this.id, movedNote(catalog, _, source)))))

  private final case class Candidate(owner: PlayerId, card: DenizenId)

  /** A faceup Nomad adviser, with the player it advises. */
  private val adviser = AskOne[Candidate](adviserDecisionId, candidate =>
    DecisionOption.Denizen(DecisionOptionRef.Denizen(candidate.card)))
  /** The site to move it to. */
  private val destination = AskOne[SiteId](siteDecisionId, site =>
    DecisionOption.Site(DecisionOptionRef.Site(site)))

  /** Every player's faceup Nomad denizen advisers, in seat then adviser
    * order, while some site in play has room. */
  private def candidates(catalog: ExecutableCatalog,
      ready: ReadyGame): Vector[Candidate] =
    if SiteRoom.open(catalog, ready).isEmpty then Vector.empty
    else for
      player <- ready.game.current.players
      card <- player.advisers.collect {
        case DenizenState(id, Orientation.FaceUp, _)
            if EffectiveSuit.of(catalog, ready, id).contains(Suit.Nomad) =>
              id }
    yield Candidate(player.player, card)

  private def askAdviser(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId): Vector[Operation] =
    Vector(adviser.ask(actor, candidates(catalog, ready))(
      DecisionQuery.ChooseOne(_,
        heading = Some("Resettle: choose a faceup Nomad adviser to move")))
      .copy(passWhenEmpty = true))

  /** Asked once an adviser is chosen. */
  private def askSite(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId,
      pending: PendingTree): Vector[Operation] =
    if adviser.chosen(pending.answered, candidates(catalog, ready)).isEmpty
    then Vector.empty
    else Vector(destination.ask(actor, SiteRoom.open(catalog, ready))(
      DecisionQuery.ChooseOne(_,
        heading = Some("Resettle: choose the site to move it to"))))

  /** No adviser answer means no adviser could be moved. */
  private def move(catalog: ExecutableCatalog,
      ready: ReadyGame, pending: PendingTree)
      : Either[OathViolation, Vector[CoreOperation]] =
    // Every site in play, a superset of the sites with room offered.
    (adviser.chosen(pending.answered, candidates(catalog, ready)),
        destination.chosen(pending.answered,
          ready.game.current.map.inPlay)) match
      case (None, _) => Right(Vector.empty)
      case (Some(chosen), Some(site)) =>
        if SiteRoom.open(catalog, ready).contains(site) then
          Right(Vector[CoreOperation](Move(Piece.Card(chosen.card),
            PositionedLocation(Location.PlayArea(chosen.owner)),
            PositionedLocation(Location.Site(site)))))
        else
          val card = DecisionOptionRef.Denizen(chosen.card).wireId
          Left(OathViolation.InvalidEventOrder(
            s"Resettle cannot move $card to ${site.value}"))
      case (Some(_), None) => Left(PowerAnswers.missing(siteDecisionId))

  /** The owner is read before the move; written when the adviser now stands
    * at the chosen site. */
  private def movedNote(catalog: ExecutableCatalog, states: NoteStates,
      source: DecisionOptionRef): Option[LogNote] =
    PowerSourceRef.of(source).map(card => (for
      (before, after) <- states.previous
      // The candidates before the move are those offered; every site in
      // play is a superset of the sites with room offered.
      chosen <- adviser.chosen(states.answered, candidates(catalog, before))
      site <- destination.chosen(states.answered,
        after.game.current.map.inPlay)
      if after.game.current.map.sites.get(site)
        .exists(_.denizens.exists(_.id == chosen.card))
    yield moved(card, NoteArg.Player(chosen.owner), NoteArg.Card(chosen.card),
      NoteArg.Site(site))).getOrElse(nothing(card)))
