package distantlands.gameplay.chronicle

import distantlands.catalog.ExecutableCatalog
import distantlands.gameplay.{AskMany, OptionKind}
import distantlands.gameplay.actions.{CardPlay, ProcedureNotes}
import distantlands.gameplay.chronicle.legacies.{Rival, RivalCard}
import distantlands.model._

/** Shape Empire, the Throne's second step (CR p. 37, Chronicle rulings 6, 9,
  * 11, 14 and 24). The Throne holder chooses the sites that stay in the Empire,
  * all of them to start with and at least one, and every site left out loses
  * all their warbands; with no site, they clear their pawn's site and place
  * one there. Then every denizen at a site they do not rule
  * is discarded, except intact edifices, cards at Enduring sites and,
  * while Hall of Bandits is on the map, ruined edifices at bandit sites
  * (`ShapeEmpireExemptions`). Iron Hand's Exile holder, read when the step
  * is reached, performs it in the Throne holder's place, over the sites
  * they rule (Legacy Chronicle powers design, ruling 19; R31). */
object ShapeEmpire:
  val removeDecisionId: String = "chronicle.shape-empire.remove"
  /** The sites that stay in the Empire. */
  private val keep = AskMany(removeDecisionId, OptionKind.site)
  /** The cards Rival's holder keeps from the discard. */
  private def rivalKeep(rival: PlayerId) =
    AskMany(Rival.decisionId(rival), siteCard)

  private val noteId = ProcedureNotes.id(TriggeredProcedureRef.ChronicleThrone)
  private val notes = NoteSet(noteId)
  val discarded: NoteKey = notes.key("discarded", Vector(NotePart.Arg(0),
    NotePart.Text(" was discarded from "), NotePart.Arg(1)))
  def noteKeys: Vector[NoteKey] = notes.declared

  def steps(catalog: ExecutableCatalog): Vector[Operation] = Vector(
    Branch((state, _) => ChronicleLegacyRules.shaper(state).fold(
      violation => Vector(ChronicleTasks.failing(violation)),
      removal(state, _))),
    Branch((state, _) => ChronicleLegacyRules.shaper(state).fold(
      violation => Vector(ChronicleTasks.failing(violation)),
      discards(catalog, state, _))))

  private def removal(state: ReadyGame, holder: PlayerId): Vector[Operation] =
    val current = state.game.current
    current.player(holder)
      .flatMap(PlayerForceKind.of(state, _)) match
      case None => Vector(ChronicleTasks.failing(OathViolation
        .InvalidEventOrder(s"${holder.value} has no warbands")))
      case Some(kind) =>
        val ruled = ChronicleTasks.ruled(state, holder).flatMap(site =>
          current.map.sites(site).forces match
            case SiteForces.Occupied(`kind`, count) => Some(site -> count)
            case _ => None)
        if ruled.isEmpty then fallback(state, holder, kind)
        else if ruled.size <= 1 then Vector.empty
        else keepSome(holder, kind, ruled)

  /** With no site ruled: clear the pawn's site and place one warband. */
  private def fallback(state: ReadyGame, holder: PlayerId, kind: ForceKind)
      : Vector[Operation] =
    state.game.current.pawnSite(holder) match
      case None => Vector(ChronicleTasks.failing(OathViolation
        .InvalidEventOrder(s"${holder.value} has no pawn on the map")))
      case Some(site) =>
        val at = PositionedLocation(Location.Site(site))
        val cleared = state.game.current.map.sites(site).forces match
          case SiteForces.Occupied(present, count) =>
            Vector(Kill(Piece.Warbands(present, count), at))
          case SiteForces.Empty => Vector.empty
        Vector(BuildOps((_, _) => Right(cleared :+ Move(
          Piece.Warbands(kind, 1),
          PositionedLocation(Location.WarbandBank(kind)), at)),
          required = true))

  /** The holder chooses the sites that stay in the Empire, all of them
    * to start with, and at least one. Each site left out loses every
    * warband of the holder's: a site is kept or given up whole (Chronicle
    * ruling 24), so one warband may not be shed from a site that stays. */
  private def keepSome(holder: PlayerId, kind: ForceKind,
      ruled: Vector[(SiteId, Int)]): Vector[Operation] =
    val sites = ruled.map(_._1)
    Vector(
      keep.ask(holder, sites)(options => DecisionQuery.ChooseMany(1,
        options.size, options,
        heading = Some("Choose sites in the next Empire."),
        confirm = Some(CountedConfirm("Keep", "site", "sites")),
        selected = options)),
      BuildOps((_, pending) => keep.required(pending.answered)
        .map(kept => ruled.collect {
          case (site, count) if !kept.contains(site) =>
            Move(Piece.Warbands(kind, count),
              PositionedLocation(Location.Site(site)),
              PositionedLocation(Location.WarbandBank(kind)))
        }), required = true))

  /** The cards at sites the holder does not rule, but those
    * `ShapeEmpireExemptions` keeps, are discarded. Rival's holder, read when
    * the discard is reached, first keeps any of them, ruined edifices
    * included (Legacy Chronicle powers design, ruling 9; R8): the
    * question's options are the cards this Branch read, so a walk resumed
    * there finds the same ones. */
  private def discards(catalog: ExecutableCatalog, state: ReadyGame,
      holder: PlayerId): Vector[Operation] =
    val current = state.game.current
    val cards = current.map.inPlay.filterNot(site =>
      ChronicleTasks.rules(state, holder, site) ||
        ShapeEmpireExemptions.enduring(catalog, site))
      .flatMap(site => current.map.regionOf(site).toVector.flatMap(region =>
        current.map.sites(site).denizens
          .filterNot(ShapeEmpireExemptions.banditRuin(state, site, _))
          .flatMap(card => discardOf(catalog, site, region, card, holder)
            .map(op => (site, card, op)))))
    if cards.isEmpty then Vector.empty
    else ChronicleLegacyRules.protector(state) match
      case None => discarding(cards)
      case Some(rival) => Vector(
        rivalKeep(rival).ask(rival, cards.map((_, card, _) => idOf(card)))(
          DecisionQuery.ChooseMany(0, cards.size, _,
            heading = Some("Rival: you may keep any of these cards from " +
              "being discarded"),
            confirm = Some(CountedConfirm("Keep", "card", "cards",
              Some("Keep none"))))),
        Branch((_, pending) =>
          val kept = rivalKeep(rival).chosen(pending.answered)
            .getOrElse(Vector.empty).toSet
          val (keeping, lost) = cards.partition((_, card, _) =>
            kept(idOf(card)))
          discarding(lost) ++ Option.when(keeping.nonEmpty)(Note(noteId, _ =>
            Some(Rival.protectedWith.sourceless(NoteArg.Player(rival),
              NoteArg.Number(keeping.size), NoteArg.Card(RivalCard.id)))))
            .toVector))

  /** One batch discarding `cards`, then each card's line. */
  private def discarding(cards: Vector[(SiteId, SiteDenizenState,
      CoreOperation)]): Vector[Operation] =
    if cards.isEmpty then Vector.empty
    else BuildOps((_, _) => Right(cards.map(_._3)), required = true) +:
      cards.map((site, card, _) => Note(noteId, _ => Some(
        discarded.sourceless(NoteArg.Card(card.id), NoteArg.Site(site)))))

  /** A site card, offered and read back by its id: a denizen or an
    * edifice. */
  val siteCard: OptionKind[Either[DenizenId, EdificeId]] =
    OptionKind.denizen.or(OptionKind.edifice)

  /** The id `card`'s option carries, as [[siteCard]] reads it. */
  def idOf(card: SiteDenizenState): Either[DenizenId, EdificeId] = card match
    case DenizenState(id, _, _) => Left(id)
    case EdificeState(id, _, _) => Right(id)

  /** A site card as a decision option. */
  def option(card: SiteDenizenState): DecisionOption =
    siteCard.option(idOf(card))

  /** Where Shape Empire sends `card`, discarded from `site` in `region` by
    * `actor`: a denizen to the next region's discard, a ruined edifice to
    * the set-aside list; an intact edifice is never discarded. */
  def discardOf(catalog: ExecutableCatalog, site: SiteId,
      region: Region, card: SiteDenizenState, holder: PlayerId)
      : Option[Discard.Denizen | Discard.RuinedEdifice] =
    val at = PositionedLocation(Location.Site(site))
    card match
      case DenizenState(id, _, tokens) => catalog.denizen(id).map(denizen =>
        Discard.Denizen(id, at, CardPlay.nextRegion(region), denizen.suit,
          tokens.favor, tokens.secrets, holder))
      case EdificeState(id, EdificeSide.Ruined, tokens) =>
        catalog.edifice(id).map(edifice => Discard.RuinedEdifice(id, at,
          edifice.suit, tokens.favor, tokens.secrets, holder))
      case EdificeState(_, EdificeSide.Intact, _) => None
