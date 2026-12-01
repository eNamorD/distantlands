package distantlands.gameplay.powers.rest

import distantlands.catalog.{Denizen, ExecutableCatalog, PrintedPower,
  SiteOnly}
import distantlands.gameplay.{LookupOne, CardRule}
import distantlands.gameplay.powers.CatalogResolution
import distantlands.gameplay.powerresolver._
import distantlands.model._

object LeagueTreatyCard extends Denizen(DenizenId("237"), "League Treaty", Suit.Hearth) with SiteOnly:
  val power = PrintedPower(PowerId("denizen.league-treaty"),
    persistent = true, cost = Cost.free,
    text = "During the Rest Phase of any player, League Treaty's ruler " +
      "may move any [favor] from cards in its region to any one " +
      "favor bank.")
  val powers: Vector[PrintedPower] = Vector(power)

/** League Treaty (card 237): before Rest cleanup, the treaty's ruler
  * (`CardRule`) may send the region's card favor to one bank instead of each card's
  * printed bank.
  *
  * The transform inserts two decisions and zero or more moves ahead of cleanup.
  * Both decisions come before anything it changes, so the transform sees the
  * same state, and folds to the same vector, while either is parked.
  *
  * After the moves it writes "{Blue} sent 3 favor to the Nomad bank.", read
  * from their step. Nothing is written when the ruler declines or nothing
  * moves. The line follows the moves, so it never comes before either
  * decision.
  */
case object LeagueTreatyContribution extends ContributingPower:
  val id: PowerId = LeagueTreatyCard.power.id
  private val Decline = "decline"

  private val notes = NoteSet(id)
  override def noteKeys: Vector[NoteKey] = notes.declared
  /** "{Blue} sent {3 favor} to {the Nomad bank}." */
  val sent: NoteKey = notes.key("sent", Vector(NotePart.Arg(0),
    NotePart.Text(" sent "), NotePart.Arg(1), NotePart.Text(" to "),
    NotePart.Arg(2), NotePart.Text(".")))

  private def stem(ready: ReadyGame, rester: PlayerId, site: SiteId,
      card: DenizenId) = s"rest-${ready.game.current.tracks.round}-" +
    s"${rester.value}-${id.value}-${site.value}-${card.value}"
  def destinationDecisionId(ready: ReadyGame, rester: PlayerId, site: SiteId,
      card: DenizenId): String = stem(ready, rester, site, card) + "-destination"
  def distributionDecisionId(ready: ReadyGame, rester: PlayerId, site: SiteId,
      card: DenizenId): String = stem(ready, rester, site, card) + "-distribution"

  /** The bank to send the region's favor to, or `None` to decline. */
  private def sending(decision: String) = LookupOne[Option[Suit]](decision, {
    case Some(suit) =>
      DecisionOption.FavorBank(DecisionOptionRef.FavorBank(suit))
    case None =>
      DecisionOption.Button(DecisionOptionRef.Button(Decline), "Decline")
  })
  private val banks: Vector[Option[Suit]] = Suit.all.map(Some(_)) :+ None

  private def chosenBank(answered: Vector[Answered], decision: String)
      : Option[Suit] = sending(decision).chosen(answered, banks).flatten

  private def amounts(pending: PendingTree, decision: String)
      : Either[OathViolation, Map[Suit, Int]] = pending.answered.collectFirst {
    case Answered(`decision`, DecisionAnswer.DistributeAnswer(rows), _) =>
      rows.collect { case DistributeAmount(DecisionOptionRef.FavorBank(suit), n) =>
        suit -> n }.toMap
  }.toRight(OathViolation.InvalidEventOrder(
    s"no League Treaty distribution answer is recorded for $decision"))

  val cardId: DenizenId = LeagueTreatyCard.id

  override lazy val resolution: PowerResolution =
    CatalogResolution.of(LeagueTreatyCard.power)
  def contributions: Map[PowerWindow, Vector[Contribution]] =
    Map(PowerWindow.RestReturnFavor -> Vector(Transform((ctx, ops) =>
      treaty(ctx.catalog, ctx.state).fold(ops)(
        inserted(ctx.state, ctx.actor, _) ++ ops))))

  /** One region card holding favor, in map site order then site card order. */
  private final case class Holding(card: CardId, suit: Suit, favor: Int)
  private final case class Treaty(site: SiteId, ruler: PlayerId,
      holdings: Vector[Holding]):
    def favorOf(suit: Suit): Int = holdings.filter(_.suit == suit).map(_.favor).sum
    def suits: Vector[Suit] = Suit.all.filter(favorOf(_) > 0)
    def total: Int = holdings.map(_.favor).sum

  private def treaty(catalog: ExecutableCatalog,
      ready: ReadyGame): Option[Treaty] =
    val current = ready.game.current
    for
      site <- current.map.inPlay.find(id => current.map.sites.get(id).exists(
        _.denizens.exists {
          case DenizenState(`cardId`, Orientation.FaceUp, _) => true
          case _ => false
        }))
      ruler <- CardRule.rulerAt(ready, site, cardId)
        .collect { case SiteRuler.Player(player) => player }
      region <- current.map.regionOf(site)
      holdings = current.map.inPlay.filter(current.map.regionOf(_)
          .contains(region)).flatMap { id =>
        current.map.sites(id).denizens.collect {
          case DenizenState(card, Orientation.FaceUp, tokens) if tokens.favor > 0 =>
            card -> tokens.favor
          case EdificeState(card, _, tokens) if tokens.favor > 0 =>
            card -> tokens.favor
        }.flatMap { case (card, favor) =>
          catalog.suitOf(card).map(Holding(card, _, favor))
        }
      }
      if holdings.nonEmpty
    yield Treaty(site, ruler, holdings)

  private def inserted(ready: ReadyGame, rester: PlayerId,
      treaty: Treaty): Vector[Operation] =
    val destination = destinationDecisionId(ready, rester, treaty.site, cardId)
    val distribution = distributionDecisionId(ready, rester, treaty.site, cardId)
    Vector(
      sending(destination).ask(treaty.ruler, banks)(DecisionQuery.ChooseOne(_,
        heading = Some("League Treaty: send this region's favor to one bank"))),
      Branch((_, pending) => chosenBank(pending.answered, destination)
        .filter(bank => treaty.suits.exists(_ != bank))
        .map(bank => Decide(distribution, treaty.ruler, query(treaty, bank)))
        .toVector),
      BuildOps((_, pending) => chosenBank(pending.answered, destination) match {
        case Some(bank) if treaty.suits.exists(_ != bank) =>
          amounts(pending, distribution).map(moves(treaty, bank, _))
        case _ => Right(Vector.empty)
      }),
      Note(id, sentNote(treaty.ruler, destination)))

  /** What the moves' step sent to the chosen bank. */
  private def sentNote(ruler: PlayerId, destination: String)(
      states: NoteStates): Option[LogNote] = for
    bank <- chosenBank(states.answered, destination)
    step <- states.previous
    moved = step._2.banks.favor.getOrElse(bank, 0) -
      step._1.banks.favor.getOrElse(bank, 0)
    if moved > 0
  yield sent(PowerSourceRef.Card(cardId), NoteArg.Player(ruler),
    NoteArg.Amount(moved, NoteUnit.Favor), NoteArg.Bank(bank))

  private def query(treaty: Treaty, bank: Suit): DecisionQuery.Distribute =
    DecisionQuery.Distribute.exactly(
      treaty.suits.filter(_ != bank).map { suit =>
        val maximum = treaty.favorOf(suit)
        DistributeSlot(DecisionOptionRef.FavorBank(suit), 0, maximum,
          Some(maximum))
      } :+ DistributeSlot(DecisionOptionRef.FavorBank(bank),
        treaty.favorOf(bank), treaty.total, Some(treaty.favorOf(bank))),
      total = treaty.total,
      heading = Some("League Treaty: how much favor stays with its own bank?"),
      confirmLabel = "Send favor")

  /** For each source suit, what the ruler did not leave behind moves to the
    * destination, taken card by card in holding order.
    */
  private def moves(treaty: Treaty, bank: Suit,
      kept: Map[Suit, Int]): Vector[CoreOperation] =
    treaty.suits.filter(_ != bank).flatMap { suit =>
      val cards = treaty.holdings.filter(_.suit == suit)
      cards.foldLeft((treaty.favorOf(suit) - kept.getOrElse(suit, 0),
          Vector.empty[CoreOperation])) { case ((left, ops), holding) =>
        val taken = math.min(left, holding.favor)
        (left - taken, if taken == 0 then ops else ops :+ Move(Piece.Favor(taken),
          PositionedLocation(Location.OnCard(holding.card)),
          PositionedLocation(Location.FavorBank(bank))))
      }._2
    }
