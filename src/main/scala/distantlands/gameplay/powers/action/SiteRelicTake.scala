package distantlands.gameplay.powers.action

import distantlands.gameplay.{AskOne, NoteSupport, OptionKind}
import distantlands.model._

/** Taking a relic from a site, as Barbed Net and Skeleton Key do.
  *
  * Every relic at the site is recorded as a `Peek`, so the player may
  * identify it, and then the player chooses one, as Recover asks. It moves
  * to the player's board facedown, as a recovered relic does. With no relic
  * at the site nothing else happens.
  *
  * The relic question separates the peek step from the take step, and a
  * note covers only the step before it. So the peek has its own covering
  * line, `used.peeked`, as Scryer's does, and the take has the `used` line.
  *
  * The take is required, so a relic a restriction refuses (Ancient
  * Bloodline) is marked on the question rather than skipped.
  *
  * @param reach the site the power reaches for the player, if any. With
  *   none, nothing is peeked, asked or written.
  */
final class SiteRelicTake(power: PowerId, decisionId: String, heading: String,
    reach: (ReadyGame, PlayerId) => Option[SiteId]):
  /** "{Red} peeked at the relics at {site}: {relics}." */
  /** The take's own lines, declared in the set of the power that
    * carries this take. */
  val notes: NoteSet = NoteSet(power)
  val peeked: NoteKey = notes.key("used.peeked", Vector(NotePart.Arg(0),
    NotePart.Text(" peeked at the relics at "), NotePart.Arg(1),
    NotePart.Text(": "), NotePart.Arg(2), NotePart.Text(".")))
  /** "{Red} took {relic} facedown from {site}." */
  val took: NoteKey = notes.key(NoteKey.Used, Vector(NotePart.Arg(0),
    NotePart.Text(" took "), NotePart.Arg(1),
    NotePart.Text(" facedown from "), NotePart.Arg(2), NotePart.Text(".")))
  /** "{site} held no relic." */
  val bare: NoteKey = notes.key("used.none", Vector(NotePart.Arg(0),
    NotePart.Text(" held no relic.")))
  def keys: Vector[NoteKey] = notes.declared
  /** The relic choice, which the take's line names. */
  def narrated: Set[String] = Set(decisionId)

  /** A relic at the site to take. */
  private val taking = AskOne(decisionId, OptionKind.relic)

  def steps(player: PlayerId, source: DecisionOptionRef): Vector[Operation] =
    Vector[Operation](
      BuildOps((live, _) => Right(here(live, player).toVector.flatMap(
        (site, relics) => relics.map(relic =>
          Peek(player, relic, Location.Site(site)))))),
      Note(power, states => for
        card <- PowerSourceRef.of(source)
        (site, relics) <- here(states.now, player)
        if relics.nonEmpty
      yield peeked(card, NoteArg.Player(player), NoteArg.Site(site),
        NoteArg.Cards(relics)), covers = true),
      Note(power, states => for
        card <- PowerSourceRef.of(source)
        (site, relics) <- here(states.now, player)
        if relics.isEmpty
      yield bare(card, NoteArg.Site(site))),
      Branch((live, _) => ask(live, player)),
      BuildOps((live, pending) => take(live, player, pending),
        required = true),
      Note(power, tookNote(_, player, source)))

  /** The site the power reaches and the relics there, in the site's order. */
  private def here(ready: ReadyGame, actor: PlayerId)
      : Option[(SiteId, Vector[RelicId])] = for
    site <- reach(ready, actor)
    state <- ready.game.current.map.sites.get(site)
  yield (site, state.relics.map(_.id))

  private def ask(ready: ReadyGame, actor: PlayerId): Vector[Operation] =
    here(ready, actor).filter(_._2.nonEmpty).toVector.map((_, relics) =>
      taking.ask(actor, relics)(DecisionQuery.ChooseOne(_,
        heading = Some(heading))))

  private def take(ready: ReadyGame, actor: PlayerId, pending: PendingTree)
      : Either[OathViolation, Vector[CoreOperation]] = here(ready, actor) match
    case Some((site, relics)) if relics.nonEmpty =>
      for
        chosen <- taking.required(pending.answered)
        relic <- Either.cond(relics.contains(chosen), chosen,
          OathViolation.InvalidEventOrder(s"${DecisionOptionRef.Relic(chosen)
            .wireId} is not a relic at the actor's site"))
      yield Vector[CoreOperation](Move(Piece.Card(relic),
        PositionedLocation(Location.Site(site)),
        PositionedLocation(Location.PlayArea(actor)),
        resultingOrientation = Some(Orientation.FaceDown), by = Some(actor)))
    case _ => Right(Vector.empty)

  /** The relic the take step gave the player. */
  private def tookNote(states: NoteStates, actor: PlayerId,
      source: DecisionOptionRef): Option[LogNote] = for
    card <- PowerSourceRef.of(source)
    step <- states.previous
    relic <- NoteSupport.relicsGained(step, actor).headOption
    site <- reach(states.now, actor)
  yield took(card, NoteArg.Player(actor), NoteArg.Card(relic),
    NoteArg.Site(site))
