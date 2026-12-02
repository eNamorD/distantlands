package distantlands.gameplay.powers.action

import distantlands.catalog.{ExecutableCatalog, PrintedPower, Relic}
import distantlands.gameplay.{AskOne, EffectiveSuit, OptionKind}
import distantlands.model._

object CrystalVialCard extends Relic(RelicId("R21"), "Crystal Vial", value = 71, defense = 1):
  val power = PrintedPower(PowerId("relic.crystal-vial"),
    persistent = false, cost = Cost(secret = 1, favorBurnt = 1),
    text = "**ACTION:** Bury an adviser of yours or a denizen at your " +
      "site. _(Bury ignores the locked restriction.)_")
  val powers: Vector[PrintedPower] = Vector(power)

/** Crystal Vial (relic R21), ACTION: place 1 secret on this relic and burn
  * 1 favor, then bury an adviser of yours (a denizen or a Vision, in either
  * orientation) or a card in the card list at your pawn's site (a denizen or
  * the edifice, in either state). The burial uses the standard returns:
  * favor to the card's suit bank, secrets to the acting player facedown.
  *
  * The choice is required when a candidate exists. It is a live `Branch`,
  * read after the cost is paid, and the effect recomputes the candidates
  * from live state. The power holds the catalog because `Bury.standard`
  * needs the card's suit to return favor.
  */
case object CrystalVial extends PaidAction(CrystalVialCard.power):
  val decisionId: String = "power.crystal-vial.card"
  private val notes = NoteSet(id)
  override def noteKeys: Vector[NoteKey] = notes.declared
  val buried: NoteKey = notes.key(NoteKey.Used, Vector(NotePart.Arg(0),
    NotePart.Text(" buried "), NotePart.Arg(1), NotePart.Text(".")))

  private[action] final case class Candidate(card: BuryableCard,
      from: Location, tokens: Tokens)

  /** The card to bury, offered by its own reference. */
  private val burial = AskOne(decisionId, OptionKind[BuryableCard](
    {
      case BuryableCard.Denizen(id) =>
        DecisionOption.Denizen(DecisionOptionRef.Denizen(id))
      case BuryableCard.Vision(id) =>
        DecisionOption.Vision(DecisionOptionRef.Vision(id))
      case BuryableCard.Edifice(id) =>
        DecisionOption.Edifice(DecisionOptionRef.Edifice(id))
      case BuryableCard.Relic(id) =>
        DecisionOption.Relic(DecisionOptionRef.Relic(id))
    },
    {
      case DecisionOptionRef.Denizen(id) => BuryableCard.Denizen(id)
      case DecisionOptionRef.Vision(id) => BuryableCard.Vision(id)
      case DecisionOptionRef.Edifice(id) => BuryableCard.Edifice(id)
      case DecisionOptionRef.Relic(id) => BuryableCard.Relic(id)
    }))

  override def narratedDecisions: Set[String] = Set(decisionId)

  def build(catalog: ExecutableCatalog, ready: ReadyGame, player: PlayerId,
      source: DecisionOptionRef)
      : Either[OathViolation, Operation] = Right(Sequence(Vector[Operation](
    Branch((live, _) => ask(live, player)),
    BuildOps((live, pending) => bury(catalog, live, player, pending)),
    Note(this.id, buriedNote(_, player, source), covers = true))))

  /** The chosen card, read where it stood before the bury step. */
  private def buriedNote(states: NoteStates, actor: PlayerId,
      source: DecisionOptionRef): Option[LogNote] = for
    card <- PowerSourceRef.of(source)
    step <- states.previous
    chosen <- burial.chosen(states.answered)
    if candidates(step._1, actor).exists(_.card == chosen)
  yield buried(card, NoteArg.Player(actor), NoteArg.Card(chosen.id))

  private def candidates(ready: ReadyGame, actor: PlayerId): Vector[Candidate] =
    val current = ready.game.current
    val advisers = current.player(actor).toVector
      .flatMap(_.advisers.map {
        case d: DenizenState => Candidate(BuryableCard.Denizen(d.id),
          Location.PlayArea(actor), d.tokens)
        case v: VisionState => Candidate(BuryableCard.Vision(v.id),
          Location.PlayArea(actor), Tokens.empty)
      })
    val here = ready.game.current.pawnSite(actor).toVector.flatMap(site =>
      current.map.sites.get(site).toVector.flatMap(_.denizens.map {
        case d: DenizenState => Candidate(BuryableCard.Denizen(d.id),
          Location.Site(site), d.tokens)
        case e: EdificeState => Candidate(BuryableCard.Edifice(e.id),
          Location.Site(site), e.tokens)
      }))
    advisers ++ here

  private def ask(ready: ReadyGame, actor: PlayerId): Vector[Operation] =
    val found = candidates(ready, actor)
    if found.isEmpty then Vector.empty
    else Vector(burial.ask(actor, found.map(_.card))(DecisionQuery.ChooseOne(_,
      heading = Some(
        "Crystal Vial: bury an adviser of yours or a card at your site"))))

  private def bury(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId, pending: PendingTree)
      : Either[OathViolation, Vector[CoreOperation]] =
    val found = candidates(ready, actor)
    if found.isEmpty then Right(Vector.empty)
    else for
      buried <- burial.required(pending.answered)
      chosen <- found.find(_.card == buried).toRight(OathViolation
        .InvalidEventOrder(
          s"${buried.id.value} is not a card the Vial can bury"))
      suit = EffectiveSuit.of(catalog, ready, chosen.card.id)
      _ <- Either.cond(chosen.tokens.favor == 0 || suit.isDefined, (),
        OathViolation.InvalidEventOrder(
          s"no suit is known for ${chosen.card.id.value}"))
    yield Bury.standard(chosen.card, PositionedLocation(chosen.from), suit,
      chosen.tokens.favor, chosen.tokens.secrets, actor)
