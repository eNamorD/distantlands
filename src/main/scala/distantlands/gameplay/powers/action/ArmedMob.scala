package distantlands.gameplay.powers.action

import distantlands.catalog.{Denizen, ExecutableCatalog, PrintedPower, SiteOnly}
import distantlands.gameplay.{LookupOne, EffectiveSuit}
import distantlands.gameplay.actions.{BannerRules, CardPlay}
import distantlands.gameplay.powers.PlayerFacts
import distantlands.gameplay.powers.banner.CardPowerBanners
import distantlands.model._

object ArmedMobCard extends Denizen(DenizenId("53"), "Armed Mob", Suit.Hearth) with SiteOnly:
  val power = PrintedPower(PowerId("denizen.armed-mob"),
    persistent = false, cost = Cost(favor = 1),
    text = "**ACTION:** Discard a faceup adviser from a player who " +
      "holds the Darkest Secret but not the People's Favor.")
  val powers: Vector[PrintedPower] = Vector(power)

/** Armed Mob (card 53, site-only), ACTION: place 1 favor on this card, then
  * discard a faceup adviser from a player who holds the Darkest Secret but
  * not the People's Favor.
  *
  * The targets are the players who hold the Darkest Secret but not the
  * People's Favor, in seat order. The player holds it as their card powers
  * see it (Yew Staff, `CardPowerBanners`); every other player only by
  * holding the banner. So the player may be a target, and with Yew Staff
  * one beside the banner's holder.
  *
  * With two targets the player first chooses whose adviser to discard. A
  * target with no faceup adviser is shown unavailable, and with neither
  * having one only the adviser question is asked, as its Continue screen.
  * The candidates are the target's faceup
  * denizen advisers, in adviser order. The chosen card gets the standard
  * discard: to the discard pile of the region after the player's, its
  * favor to its suit's bank and its secrets to the player facedown. The
  * discard is a required batch, so the Locked restriction hides a locked
  * adviser, and the question shows Continue when nothing can be chosen.
  * With no target, or nothing to discard, the cost stays paid and one line
  * says so.
  *
  * Its line covers the generic Discarded line.
  */
case object ArmedMob extends PaidAction(ArmedMobCard.power):
  val decisionId: String = "power.armed-mob.adviser"
  private val notes = NoteSet(id)
  override def noteKeys: Vector[NoteKey] = notes.declared
  val playerDecisionId: String = "power.armed-mob.player"
  val playerHeading: String =
    "Armed Mob: discard a faceup adviser of which player?"
  val noAdviser: String = "No faceup adviser to discard"

  /** The adviser question's heading, for the player's own advisers or the
    * banner holder's. */
  /** The adviser to discard. */
  private val adviser = LookupOne[DenizenId](decisionId, card =>
    DecisionOption.Denizen(DecisionOptionRef.Denizen(card)))

  /** The target whose adviser to discard, unavailable while they have no
    * faceup adviser in `ready`. The option's ref is the player's either
    * way, so any state reads the answer. */
  private def whose(ready: ReadyGame) = LookupOne[PlayerId](playerDecisionId,
    owner =>
      val option = DecisionOption.Player(DecisionOptionRef.Player(owner))
      if candidates(ready, owner).nonEmpty then option
      else DecisionOption.Unavailable(option,
        OptionReason.Written(noAdviser)))

  /** Every seated player: a superset of the targets, for reading the
    * player answer. */
  private def seated(ready: ReadyGame): Vector[PlayerId] =
    ready.game.current.players.map(_.player)

  def adviserHeading(own: Boolean): String =
    if own then "Armed Mob: discard one of your faceup advisers"
    else "Armed Mob: discard a faceup adviser of the Darkest Secret's holder"

  /** "{Red} discarded {card} from {Blue}'s advisers." */
  val discarded: NoteKey = notes.key(NoteKey.Used, Vector(NotePart.Arg(0),
    NotePart.Text(" discarded "), NotePart.Arg(1), NotePart.Text(" from "),
    NotePart.Arg(2), NotePart.Text("'s advisers.")))
  /** "No player held the Darkest Secret without the People's Favor." */
  val nobody: NoteKey = notes.key("used.none", Vector(NotePart.Text(
    "No player held the Darkest Secret without the People's Favor.")))
  /** "{Blue} had no faceup adviser to discard." */
  val bare: NoteKey = notes.key("used.empty", Vector(NotePart.Arg(0),
    NotePart.Text(" had no faceup adviser to discard.")))
  /** "Neither target had a faceup adviser to discard." */
  val neither: NoteKey = notes.key("used.empty-both", Vector(NotePart.Text(
    "Neither target had a faceup adviser to discard.")))

  /** The players who hold the Darkest Secret but not the People's Favor,
    * in seat order. The actor holds it as their card powers see it; every
    * other player only by holding the banner. */
  def targets(ready: ReadyGame, actor: PlayerId): Vector[PlayerId] =
    val current = ready.game.current
    current.players.map(_.player).filter(player =>
      holds(ready, actor, player) &&
        !BannerRules.holder(current, Banner.PeoplesFavor).contains(player))

  private def holds(ready: ReadyGame, actor: PlayerId, player: PlayerId)
      : Boolean =
    if player == actor then CardPowerBanners.holdsDarkestSecret(ready, actor)
    else BannerRules.holder(ready.game.current, Banner.DarkestSecret)
      .contains(player)

  /** `owner`'s faceup denizen advisers, in adviser order. */
  private def candidates(ready: ReadyGame, owner: PlayerId)
      : Vector[DenizenState] =
    PlayerFacts.player(ready, owner).toOption.toVector.flatMap(
      _.advisers.collect {
        case card @ DenizenState(_, Orientation.FaceUp, _) => card })

  override def narratedDecisions: Set[String] =
    Set(playerDecisionId, decisionId)

  def build(catalog: ExecutableCatalog, ready: ReadyGame, player: PlayerId,
      source: DecisionOptionRef)
      : Either[OathViolation, Operation] = Right(Sequence(Vector[Operation](
    Branch((live, _) => askPlayer(live, player)),
    Branch((live, pending) => askAdviser(live, player, pending)),
    BuildOps((live, pending) => discard(catalog, live, player, pending),
      required = true),
    Note(this.id, discardedNote(_, player, source), covers = true))))

  /** Whose adviser to discard, while two players are targets and one of
    * them has a faceup adviser. A target with none is shown unavailable. */
  private def askPlayer(ready: ReadyGame, actor: PlayerId)
      : Vector[Operation] =
    val found = targets(ready, actor)
    if found.size < 2 || found.forall(candidates(ready, _).isEmpty) then
      Vector.empty
    else Vector(whose(ready).ask(actor, found)(DecisionQuery.ChooseOne(_,
      heading = Some(playerHeading))))

  private def askAdviser(ready: ReadyGame, actor: PlayerId,
      pending: PendingTree): Vector[Operation] =
    val target = owner(ready, actor, pending)
    Vector(adviser.ask(actor,
      target.toVector.flatMap(candidates(ready, _)).map(_.id))(
      DecisionQuery.ChooseOne(_,
        heading = Some(adviserHeading(target.contains(actor)))))
      .copy(passWhenEmpty = true))

  /** The target the discard comes from: the player chosen, else the only
    * target. */
  private def owner(ready: ReadyGame, actor: PlayerId, pending: PendingTree)
      : Option[PlayerId] =
    whose(ready).chosen(pending.answered, seated(ready)) match
      case Some(chosen) => Some(chosen)
      case None => targets(ready, actor) match
        case Vector(only) => Some(only)
        case _ => None

  /** No answer means there was no target or nothing it could lose. */
  private def discard(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId, pending: PendingTree)
      : Either[OathViolation, Vector[CoreOperation]] =
    (for
      target <- owner(ready, actor, pending)
      offered = candidates(ready, target)
      id <- adviser.chosen(pending.answered, offered.map(_.id))
      chosen <- offered.find(_.id == id)
    yield discardOf(catalog, ready, actor, target, chosen))
      .getOrElse(Right(Vector.empty))

  private def discardOf(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId, target: PlayerId,
      chosen: DenizenState)
      : Either[OathViolation, Vector[CoreOperation]] =
    for
      suit <- EffectiveSuit.of(catalog, ready, chosen.id)
        .toRight(OathViolation.UnknownWorldCard(chosen.id))
      region <- ready.game.current.pawnSite(actor)
        .flatMap(ready.game.current.map.regionOf).map(CardPlay.nextRegion)
        .toRight(OathViolation.PawnSiteMissing(actor))
    yield Vector[CoreOperation](Discard.Denizen(chosen.id,
      PositionedLocation(Location.PlayArea(target)), region, suit,
      chosen.tokens.favor, chosen.tokens.secrets, actor, required = true,
      cause = Some(DiscardCause(id))))

  /** The card discarded and its owner; with no card chosen, why. */
  private def discardedNote(states: NoteStates, actor: PlayerId,
      source: DecisionOptionRef): Option[LogNote] =
    PowerSourceRef.of(source).flatMap(card =>
      adviser.chosen(states.answered, advisersBefore(states)) match
        case Some(chosen) => discardedLine(states, actor, card, chosen)
        case None => Some(unansweredLine(states, actor, card)))

  /** Every player's advisers before the discard: a superset of the
    * advisers offered, for reading the adviser answer. */
  private def advisersBefore(states: NoteStates): Vector[DenizenId] =
    states.previous.toVector.flatMap((before, _) =>
      before.game.current.players.flatMap(_.advisers.collect {
        case card: DenizenState => card.id }))

  /** Why nothing was discarded: no target, a target with nothing to lose,
    * or two such targets. */
  private def unansweredLine(states: NoteStates, actor: PlayerId,
      card: PowerSourceRef): LogNote =
    whose(states.now).chosen(states.answered, seated(states.now)) match
      case Some(chosen) => bare(card, NoteArg.Player(chosen))
      case None => targets(states.now, actor) match
        case Vector() => nobody(card)
        case Vector(only) => bare(card, NoteArg.Player(only))
        case _ => neither(card)

  /** The owner is whoever held the card before the discard. */
  private def discardedLine(states: NoteStates, actor: PlayerId,
      card: PowerSourceRef, chosen: DenizenId): Option[LogNote] = for
    step <- states.previous
    owner <- step._1.game.current.players
      .find(_.advisers.exists(_.id == chosen)).map(_.player)
  yield discarded(card, NoteArg.Player(actor), NoteArg.Card(chosen),
    NoteArg.Player(owner))
