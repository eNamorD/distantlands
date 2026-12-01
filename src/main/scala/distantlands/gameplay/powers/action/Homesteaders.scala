package distantlands.gameplay.powers.action

import distantlands.catalog.{Denizen, ExecutableCatalog, PrintedPower}
import distantlands.gameplay.LookupOne
import distantlands.gameplay.powers.{PlayerFacts, SiteRoom}
import distantlands.model._

object HomesteadersCard extends Denizen(DenizenId("127"), "Homesteaders", Suit.Hearth):
  val power = PrintedPower(PowerId("denizen.homesteaders"),
    persistent = false, cost = Cost.free,
    text = "**ACTION:** Move one of your faceup advisers to your site.")
  val powers: Vector[PrintedPower] = Vector(power)

/** Homesteaders (card 127), ACTION, free: move one of the player's faceup
  * advisers to the pawn's site.
  *
  * The candidates are the player's faceup denizen advisers, Homesteaders
  * included, in adviser order, read live, and only while the pawn's site
  * has room ([[SiteRoom]]). The move is one `Move` in a required batch, so
  * the restriction-icon rule hides an adviser-only adviser and the Locked
  * rule a locked one; the question shows Continue when nothing can be
  * chosen, with no candidate too. The card carries its favor and secrets.
  * After Continue one line says nothing moved.
  */
case object Homesteaders extends PaidAction(HomesteadersCard.power):
  val decisionId: String = "power.homesteaders.adviser"
  private val notes = NoteSet(id)
  override def noteKeys: Vector[NoteKey] = notes.declared
  /** "Moved {card} to {site}." */
  val moved: NoteKey = notes.key(NoteKey.Used, Vector(NotePart.Text("Moved "),
    NotePart.Arg(0), NotePart.Text(" to "), NotePart.Arg(1),
    NotePart.Text(".")))
  /** "No adviser could be moved." */
  val nothing: NoteKey = notes.key("used.none", Vector(
    NotePart.Text("No adviser could be moved.")))

  override def narratedDecisions: Set[String] = Set(decisionId)

  def build(catalog: ExecutableCatalog, ready: ReadyGame, player: PlayerId,
      source: DecisionOptionRef)
      : Either[OathViolation, Operation] = Right(Sequence(Vector[Operation](
    Branch((live, _) => ask(catalog, live, player)),
    BuildOps((live, pending) => move(catalog, live, player, pending),
      required = true),
    Note(this.id, movedNote(_, player, source)))))

  /** The faceup adviser to move. */
  private val moving = LookupOne[DenizenId](decisionId, card =>
    DecisionOption.Denizen(DecisionOptionRef.Denizen(card)))

  /** The player's faceup denizen advisers, in adviser order, while the
    * pawn's site has room. */
  private def candidates(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId)
      : Vector[DenizenId] =
    val room = ready.game.current.pawnSite(actor)
      .exists(SiteRoom.hasRoom(catalog, ready, _))
    if !room then Vector.empty else faceup(ready, actor)

  /** The player's faceup denizen advisers, in adviser order. */
  private def faceup(ready: ReadyGame, actor: PlayerId): Vector[DenizenId] =
    PlayerFacts.player(ready, actor).toOption.toVector
      .flatMap(_.advisers.collect {
        case DenizenState(id, Orientation.FaceUp, _) => id })

  private def ask(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId): Vector[Operation] =
    Vector(moving.ask(actor, candidates(catalog, ready, actor))(
      DecisionQuery.ChooseOne(_,
        heading = Some("Homesteaders: move a faceup adviser to your site")))
      .copy(passWhenEmpty = true))

  /** No answer means no adviser could be moved. */
  private def move(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId, pending: PendingTree)
      : Either[OathViolation, Vector[CoreOperation]] =
    moving.chosen(pending.answered, candidates(catalog, ready, actor)) match
      case None => Right(Vector.empty)
      case Some(card) => ready.game.current.pawnSite(actor)
        .map(site => Vector[CoreOperation](Move(Piece.Card(card),
          PositionedLocation(Location.PlayArea(actor)),
          PositionedLocation(Location.Site(site))))).toRight(
          OathViolation.InvalidEventOrder(
            s"${DecisionOptionRef.Denizen(card).wireId} is not an adviser " +
              "Homesteaders can move"))

  /** Written when the chosen adviser now stands at the pawn's site. The
    * answer is read among the faceup advisers before the move, a superset
    * of those offered. */
  private def movedNote(states: NoteStates, actor: PlayerId,
      source: DecisionOptionRef): Option[LogNote] =
    PowerSourceRef.of(source).map(card => (for
      (before, _) <- states.previous
      chosen <- moving.chosen(states.answered, faceup(before, actor))
      site <- states.now.game.current.pawnSite(actor)
      if states.now.game.current.map.sites.get(site)
        .exists(_.denizens.exists(_.id == chosen))
    yield moved(card, NoteArg.Card(chosen), NoteArg.Site(site)))
      .getOrElse(nothing(card)))
