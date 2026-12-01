package distantlands.gameplay.powers.wake

import distantlands.catalog.{ExecutableCatalog, PrintedPower, Relic}
import distantlands.gameplay.{AskOne, EffectiveSuit, OptionKind}
import distantlands.gameplay.actions.{AdviserFace, CardPlay, CardPlayRules}
import distantlands.gameplay.powerresolver.PhasePower
import distantlands.gameplay.powers.{AdviserLimit, PlayerFacts}
import distantlands.model._

object HornedMaskCard extends Relic(RelicId("R06"), "Horned Mask", value = 48, defense = 2):
  val power = PrintedPower(PowerId("relic.horned-mask"),
    persistent = false, cost = Cost.free,
    text = "**WAKE:** You may take a denizen, but not an edifice, " +
      "from your site as a facedown adviser. _(Once per turn, " +
      "like all Wake powers.)_")
  val powers: Vector[PrintedPower] = Vector(power)

/** Horned Mask (relic R06), WAKE: take a non-edifice denizen from your pawn's
  * site as a facedown adviser. The engine records the once-per-turn use.
  *
  * The tree is two live `Branch`es (which denizen, then which adviser to
  * discard when the area is full) and one `BuildOps`. Each reads live state,
  * so the tree is the same whether it is derived at the start or on a resume.
  * The effect is: discard the chosen adviser when the area is full, return the
  * taken card's favor and secrets, and move the card into the play area
  * facedown in one `Move`. The restriction-icon rule then sees it land
  * facedown, so a site-only denizen can be taken: a facedown adviser has no
  * restrictions. The take is required, so a denizen a restriction refuses
  * (Ancient Bloodline) is marked on the question rather than skipped.
  *
  * The discard follows card play: a denizen or Vision goes to the next
  * region's discard pile, and a faceup locked card cannot be discarded (a
  * facedown one can). The discard is a required operation, so the walker's
  * search hides an adviser whose discard is refused, and every denizen when
  * no adviser can go.
  * "Full" is the player's adviser limit, [[AdviserLimit.of]]: 3, or 2 for a
  * holder of Silver Tongue or Insomnia. Full counts the advisers toward the
  * limit (`AdviserLimit.towardLimit`), and an adviser that does not count is
  * shown unavailable for the discard.
  */
case object HornedMask extends PhasePower:
  val id: PowerId = HornedMaskCard.power.id
  val denizenDecisionId: String = "power.horned-mask.denizen"
  val discardDecisionId: String = "power.horned-mask.discard"
  private val notes = NoteSet(id)
  override def noteKeys: Vector[NoteKey] = notes.declared
  val took: NoteKey = notes.key(NoteKey.Used, Vector(NotePart.Arg(0),
    NotePart.Text(" took "), NotePart.Arg(1),
    NotePart.Text(" as a facedown adviser.")))
  val taken: NoteKey = notes.key("taken", took.template)

  def timing: PowerTiming = PowerTiming.Wake
  override def narratedDecisions: Set[String] = Set(denizenDecisionId)

  /** The denizen at the actor's site to take. */
  private val taking = AskOne(denizenDecisionId, OptionKind.denizen)

  /** An adviser, by its card. */
  private val adviser: OptionKind[Either[DenizenId, VisionId]] =
    OptionKind.denizen.or(OptionKind.vision)

  private def cardOf(held: AdviserState): Either[DenizenId, VisionId] =
    held match
      case d: DenizenState => Left(d.id)
      case v: VisionState => Right(v.id)

  /** The adviser discarded for room. */
  private val discarded = AskOne(discardDecisionId, adviser)

  /** The discard question: every adviser, one that does not count toward
    * the limit in `ready` shown unavailable, since discarding it frees no
    * room. */
  private def discarding(ready: ReadyGame, actor: PlayerId)
      : AskOne[Either[DenizenId, VisionId]] =
    val ignored = AdviserLimit.ignored(ready, actor).toSet
    val uncounted = advisers(ready, actor)
      .filter(held => ignored(AdviserFace.of(held))).map(cardOf).toSet
    AskOne(discardDecisionId, adviser.shownAs((card, shown) =>
      if uncounted(card) then DecisionOption.Unavailable(
        shown, OptionReason.Written(CardPlayRules.notCounted))
      else shown))
  def usable(catalog: ExecutableCatalog, ready: ReadyGame,
      player: PlayerId, source: DecisionOptionRef): Boolean =
    true

  def build(catalog: ExecutableCatalog, ready: ReadyGame, player: PlayerId,
      source: DecisionOptionRef)
      : Either[OathViolation, Operation] = Right(Sequence(Vector[Operation](
    Branch((live, _) => askDenizen(live, player)),
    Branch((live, pending) => askDiscard(live, player, pending)),
    BuildOps((live, pending) => take(catalog, live, player, pending),
      required = true),
    Note(this.id, takeNote(_, player, source)))))

  /** After a discard question the take lands in a later command than the
    * power's first effect, where "Used Horned Mask" has already posted, so
    * the line is then `taken`, a trigger. */
  private def takeNote(states: NoteStates, actor: PlayerId,
      source: DecisionOptionRef): Option[LogNote] = for
    card <- PowerSourceRef.of(source)
    denizen <- taking.chosen(states.answered)
    if advisers(states.now, actor).exists(_.id == denizen)
  yield
    val key =
      if discarded.chosen(states.answered).isDefined then taken
      else took
    key(card, NoteArg.Player(actor), NoteArg.Card(denizen))

  private def site(ready: ReadyGame, actor: PlayerId)
      : Option[(SiteId, SiteState)] = ready.game.current.pawnSite(actor)
    .flatMap(id => ready.game.current.map.sites.get(id).map(id -> _))

  private def advisers(ready: ReadyGame, actor: PlayerId): Vector[AdviserState] =
    PlayerFacts.player(ready, actor).map(_.advisers).getOrElse(Vector.empty)

  private def full(ready: ReadyGame, actor: PlayerId): Boolean =
    AdviserLimit.towardLimit(ready, actor) >=
      AdviserLimit.of(ready, actor)

  private def takeable(ready: ReadyGame, actor: PlayerId): Vector[DenizenState] =
    site(ready, actor).toVector.flatMap(_._2.denizens.collect {
      case d: DenizenState => d })

  private def askDenizen(ready: ReadyGame, actor: PlayerId): Vector[Operation] =
    val found = takeable(ready, actor)
    if found.isEmpty then Vector.empty
    else Vector(taking.ask(actor, found.map(_.id))(DecisionQuery.ChooseOne(_,
      heading = Some("Horned Mask: take a denizen as a facedown adviser"))))

  private def askDiscard(ready: ReadyGame, actor: PlayerId,
      pending: PendingTree): Vector[Operation] =
    if !full(ready, actor) || taking.chosen(pending.answered).isEmpty then
      Vector.empty
    else Vector(discarding(ready, actor).ask(actor,
      advisers(ready, actor).map(cardOf))(DecisionQuery.ChooseOne(_,
        heading = Some("Horned Mask: choose an adviser to discard"))))

  private def take(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId, pending: PendingTree)
      : Either[OathViolation, Vector[CoreOperation]] =
    val found = takeable(ready, actor)
    if found.isEmpty then Right(Vector.empty)
    else for
      answered <- taking.required(pending.answered)
      card <- found.find(_.id == answered).toRight(
        OathViolation.InvalidEventOrder(
          s"${DecisionOptionRef.Denizen(answered).wireId} is not a denizen " +
            "Horned Mask can take"))
      siteId <- site(ready, actor).map(_._1)
        .toRight(OathViolation.PawnSiteMissing(actor))
      discards <-
        if full(ready, actor) then
          discard(catalog, ready, actor, pending)
        else Right(Vector.empty[CoreOperation])
      returns <- returnsOf(catalog, card, siteId, actor)
    yield discards ++ returns :+ Move(Piece.Card(card.id),
      PositionedLocation(Location.Site(siteId)),
      PositionedLocation(Location.PlayArea(actor)),
      resultingOrientation = Some(Orientation.FaceDown), by = Some(actor))

  /** The favor and secrets of the taken card, returned as a discard returns
    * them: favor to the card's suit bank, secrets to the actor facedown. It is
    * the returns half of `Bury.standard`.
    */
  private def returnsOf(catalog: ExecutableCatalog,
      card: DenizenState, site: SiteId, actor: PlayerId)
      : Either[OathViolation, Vector[CoreOperation]] =
    val suit = catalog.suitOf(card.id)
    if card.tokens.favor > 0 && suit.isEmpty then Left(OathViolation
      .InvalidEventOrder(s"no suit is known for ${card.id.value}"))
    else Right(Bury.standard(BuryableCard.Denizen(card.id),
      PositionedLocation(Location.Site(site)), suit, card.tokens.favor,
      card.tokens.secrets, actor).filterNot(_.isInstanceOf[Bury]))

  private def discard(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId, pending: PendingTree)
      : Either[OathViolation, Vector[CoreOperation]] = for
    answered <- discarded.required(pending.answered)
    chosen <- advisers(ready, actor).find(cardOf(_) == answered).toRight(
      OathViolation.InvalidEventOrder(
        s"${adviser.option(answered).ref.wireId} is not an adviser Horned " +
          "Mask can discard"))
    region <- ready.game.current.pawnSite(actor)
      .flatMap(ready.game.current.map.regionOf).map(CardPlay.nextRegion)
      .toRight(OathViolation.PawnSiteMissing(actor))
    from = PositionedLocation(Location.PlayArea(actor))
    operation <- chosen match
      case d: DenizenState => EffectiveSuit.of(catalog, ready, d.id)
        .toRight(OathViolation.UnknownWorldCard(d.id)).map(suit =>
          // It discards only at the adviser limit, so the discard always
          // makes the room the Mask's card then takes.
          Discard.Denizen(d.id, from, region, suit, d.tokens.favor,
            d.tokens.secrets, actor, required = true,
            cause = Some(DiscardCause(id, makesRoom = true))))
      case v: VisionState =>
        Right(Discard.Vision(v.id, from, region, required = true))
  yield Vector[CoreOperation](operation)
