package distantlands.gameplay.powers.action

import distantlands.catalog.{ExecutableCatalog, PrintedPower, Relic}
import distantlands.gameplay.{AskOne, LookupOne, SiteRulers}
import distantlands.gameplay.powerresolver.QueuedStarts
import distantlands.gameplay.powers.PowerAnswers
import distantlands.model._

object ImperialSealCard extends Relic(RelicId("R26"), "Imperial Seal", value = 35, defense = 2):
  val power = PrintedPower(PowerId("relic.imperial-seal"),
    persistent = false, cost = Cost(secret = 1),
    text = "**ACTION:** If no Imperial pawns are at your site, move any " +
      "number of Imperial warbands from your site to any Imperial " +
      "site or Imperial player board.")
  val powers: Vector[PrintedPower] = Vector(power)

/** Imperial Seal (R26): "ACTION: If no Imperial pawns are at your site,
  * move any number of Imperial warbands from your site to any Imperial site
  * or Imperial player board." (catalog batch 10, slice 1).
  *
  * An Imperial user's own pawn always stands at their site, so only an
  * Exile's menu lists it. The menu shows it disabled with the reason while
  * an Imperial pawn stands at the user's site, or no Imperial warbands are
  * there. After the secret it asks how many, from 1, then one
  * destination (ruling 4): another Imperial site
  * ([[SiteRulers.imperialSites]]) or an Imperial player's board. Its line
  * covers the generic move line: "Moved 2 Imperial warbands to {site}." or
  * "... to {Purple}'s board."
  */
case object ImperialSeal extends PaidAction(ImperialSealCard.power):
  val countDecisionId: String = "power.imperial-seal.count"
  val destinationDecisionId: String = "power.imperial-seal.destination"
  private val notes = NoteSet(id)
  /** "Moved {0} Imperial warband(s) to {1}." */
  val toSite: NoteKey = notes.key(NoteKey.Used, Vector(
    NotePart.Text("Moved "), NotePart.Arg(0), NotePart.Text(" Imperial "),
    NotePart.Plural(0, "warband", "warbands"), NotePart.Text(" to "),
    NotePart.Arg(1), NotePart.Text(".")))
  /** "Moved {0} Imperial warband(s) to {1}'s board." */
  val toBoard: NoteKey = notes.key("used.board", Vector(
    NotePart.Text("Moved "), NotePart.Arg(0), NotePart.Text(" Imperial "),
    NotePart.Plural(0, "warband", "warbands"), NotePart.Text(" to "),
    NotePart.Arg(1), NotePart.Text("'s board.")))
  override def noteKeys: Vector[NoteKey] = notes.declared
  override def narratedDecisions: Set[String] =
    Set(countDecisionId, destinationDecisionId)
  val ImperialPawnHere: String = "An Imperial pawn is at your site"
  val NoImperialWarbands: String = "No Imperial warbands at your site"
  val NowhereToGo: String = "No Imperial site or board to move them to"

  /** The Imperial warbands at `site`. */
  def imperialAt(ready: ReadyGame, site: SiteId): Int =
    ready.game.current.warbandsAt(site, ForceKind.Imperial)

  private def imperialPawnAt(ready: ReadyGame, site: SiteId): Boolean =
    ready.game.current.players.exists(state =>
      ready.game.current.pawnSite(state.player).contains(site) &&
        Imperials.isImperial(ready, state.player))

  /** Where the warbands go: an Imperial site, or an Imperial's board. */
  private val destination = LookupOne[Either[SiteId, PlayerId]](
    destinationDecisionId, {
      case Left(other) => DecisionOption.Site(DecisionOptionRef.Site(other))
      case Right(board) =>
        DecisionOption.Player(DecisionOptionRef.Player(board))
    })

  /** Where the warbands at `site` may go. */
  private def destinations(ready: ReadyGame, site: SiteId)
      : Vector[Either[SiteId, PlayerId]] =
    SiteRulers.imperialSites(ready).filterNot(_ == site).map(Left(_)) ++
      Imperials.players(ready).map(Right(_))

  /** An Imperial user's own pawn is always at their site, so their role
    * can never use it. */
  override def listed(ready: ReadyGame, player: PlayerId): Boolean =
    !Imperials.isImperial(ready, player)

  override def usable(catalog: ExecutableCatalog, ready: ReadyGame,
      player: PlayerId, source: DecisionOptionRef): Boolean =
    listed(ready, player) && ready.game.current.pawnSite(player).isDefined

  override def refusal(catalog: ExecutableCatalog, ready: ReadyGame,
      player: PlayerId, source: DecisionOptionRef, starts: QueuedStarts)
      : Option[String] =
    ready.game.current.pawnSite(player).flatMap(site =>
      if imperialPawnAt(ready, site) then Some(ImperialPawnHere)
      else if imperialAt(ready, site) == 0 then Some(NoImperialWarbands)
      else if destinations(ready, site).isEmpty then Some(NowhereToGo)
      else None)

  def build(catalog: ExecutableCatalog, ready: ReadyGame, player: PlayerId,
      source: DecisionOptionRef): Either[OathViolation, Operation] =
    ready.game.current.pawnSite(player).toRight(
      OathViolation.StartUnavailable("Your pawn is not on the map")).map(
      site => Sequence(Vector[Operation](
        Branch((live, _) => Vector(Decide(countDecisionId, player,
          DecisionQuery.ChooseAmount(1, imperialAt(live, site),
            Some("Imperial Seal: move how many Imperial warbands?"),
            "Move")))),
        Branch((live, _) => Vector(destination.ask(player,
          destinations(live, site))(DecisionQuery.ChooseOne(_,
            heading = Some("Imperial Seal: move them where?"))))),
        BuildOps((live, pending) => moved(live, site, pending),
          required = true),
        Note(id, movedNote(_, site, source), covers = true))))

  private def moved(ready: ReadyGame, site: SiteId, pending: PendingTree)
      : Either[OathViolation, Vector[CoreOperation]] = for
    count <- PowerAnswers.amount(pending, countDecisionId)
      .toRight(AskOne.missing(countDecisionId))
    chosen <- destination.required(pending.answered,
      destinations(ready, site))
    to = chosen.fold(Location.Site(_), Location.PlayArea(_))
  yield Vector(Move(Piece.Warbands(ForceKind.Imperial, count),
    PositionedLocation(Location.Site(site)), PositionedLocation(to)))

  /** The move just made, read as the warbands that left `site`. */
  private def movedNote(states: NoteStates, site: SiteId,
      source: DecisionOptionRef): Option[LogNote] = for
    card <- PowerSourceRef.of(source)
    (before, _) <- states.previous
    count = imperialAt(before, site) - imperialAt(states.now, site)
    if count > 0
    to <- destination.chosen(states.answered, destinations(before, site))
  yield to match
    case Left(other) =>
      toSite(card, NoteArg.Number(count), NoteArg.Site(other))
    case Right(board) =>
      toBoard(card, NoteArg.Number(count), NoteArg.Player(board))
