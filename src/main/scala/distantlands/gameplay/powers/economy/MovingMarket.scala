package distantlands.gameplay.powers.economy

import distantlands.catalog.{Denizen, ExecutableCatalog, ModifierMark,
  PrintedPower, SiteOnly}
import distantlands.gameplay.{LookupOne, NoteSupport}
import distantlands.gameplay.actions.economy.TradeProcedure
import distantlands.gameplay.powerresolver.{Contribution, Transform}
import distantlands.gameplay.powers.{PowerAnswers, SelectedModifier, SiteRoom}
import distantlands.model._

object MovingMarketCard extends Denizen(DenizenId("241"), "Moving Market", Suit.Nomad) with SiteOnly:
  val power = PrintedPower(PowerId("denizen.moving-market"),
    persistent = false, cost = Cost.free,
    modifier = Some(ModifierMark.Action(MajorActionType.Trade)),
    text = "After trading with Moving Market, you may move this card to " +
      "any site with capacity. If you do, gain [favor] from the " +
      "[suit-nomad] bank.")
  val powers: Vector[PrintedPower] = Vector(power)

/** Moving Market (card 241, site-only), a selected Trade modifier with no
  * cost: after trading with Moving Market, the player may move it to any
  * site with capacity, and if they do, gains 1 favor from the Nomad bank.
  *
  * One `Branch` is appended to the Trade's root, after the source, cost and
  * gain, as Knights Errant appends to a Muster's. It went there because
  * `MusterSource.resolve` once refused a source holding the Trade's tokens
  * on resume. `resolve` is now a lookup, and the `Branch` stays at the root.
  *
  * The `Branch` asks only when Moving Market was the Trade's source and
  * another site in play has room. Its one question offers every empty slot
  * at the other sites in play, in map then slot order, then Skip. A chosen
  * slot moves the card to that site with its tokens, the Trade's included;
  * it takes the site's next slot, since a row has no gaps. The move is a
  * required batch. The gain is its own optional batch, so an empty bank
  * never rejects the move, and the line then names only the move. Skip
  * writes nothing.
  *
  * The gain is recorded under `TradeFavor.key`, at what the Nomad bank can
  * give, so a power that counts the Trade's favor sees it.
  */
case object MovingMarket extends SelectedModifier:
  val id: PowerId = MovingMarketCard.power.id
  /** Under the `trade.` prefix, as Knights Errant's is under `muster.`. */
  val decisionId: String = "trade.moving-market.move"
  val skip: DecisionOptionRef.Button = DecisionOptionRef.Button("skip")
  /** The favor a move gains, best-effort. */
  val Gained: Int = 1
  /** The empty slot, a site and its slot index, to move the card to, or
    * `None` to skip. */
  private val moving = LookupOne[Option[(SiteId, Int)]](decisionId, {
    case Some((site, index)) =>
      DecisionOption.SiteSlot(DecisionOptionRef.SiteSlot(site, index))
    case None => DecisionOption.Button(skip, "Skip")
  })
  private val notes = NoteSet(id)
  override def noteKeys: Vector[NoteKey] = notes.declared
  /** "Moved it to {site} and gained {n favor} from {the Nomad bank}." */
  val moved: NoteKey = notes.key("moved", Vector(NotePart.Text("Moved it to "),
    NotePart.Arg(0), NotePart.Text(" and gained "), NotePart.Arg(1),
    NotePart.Text(" from "), NotePart.Arg(2), NotePart.Text(".")))
  /** "Moved it to {site}." */
  val movedOnly: NoteKey = notes.key("moved.only", Vector(
    NotePart.Text("Moved it to "), NotePart.Arg(0), NotePart.Text(".")))

  val card: Denizen = MovingMarketCard
  def actions: Set[MajorActionType] = Set(MajorActionType.Trade)
  override def narratedDecisions: Set[String] = Set(decisionId)

  def effects: Map[PowerWindow, Vector[Contribution]] = Map(
    PowerWindow.TradeActionEligibility -> Vector(Transform((ctx, children) =>
      children :+ offer(ctx.catalog, ctx.actor))))

  private def offer(catalog: ExecutableCatalog,
      actor: PlayerId): Operation = Branch((ready, pending) =>
    val slots =
      if tradedWith(pending) then openSlots(catalog, ready) else Vector.empty
    if slots.isEmpty then Vector.empty
    else
      val choices = slots.map(Some(_)) :+ None
      def chosen(answered: Vector[Answered]): Option[(SiteId, Int)] =
        moving.chosen(answered, choices).flatten
      Vector(
        moving.ask(actor, choices)(DecisionQuery.ChooseOne(_,
          heading = Some("Moving Market: move it to another site?"))),
        BuildOps((live, pending) => moving.required(pending.answered, choices)
          .flatMap(move(catalog, live, actor, _)), required = true),
        BuildOps((live, pending) =>
          gain(live, actor, chosen(pending.answered))),
        Note(id, states => movedNote(states, actor, chosen(states.answered)))))

  private def tradedWith(pending: PendingTree): Boolean =
    PowerAnswers.one(pending, TradeProcedure.decisionId)
      .contains(DecisionOptionRef.Denizen(card.id))

  /** Every empty slot at the other sites in play, in map then slot order. */
  private def openSlots(catalog: ExecutableCatalog,
      ready: ReadyGame): Vector[(SiteId, Int)] =
    ready.game.current.faceUpDenizenSite(card.id).toVector.flatMap(here =>
      ready.game.current.map.inPlay.filter(_ != here).flatMap(site =>
        SiteRoom.emptySlots(catalog, ready, site).map((site, _))))

  /** The move to the chosen slot, nothing on Skip. */
  private def move(catalog: ExecutableCatalog, ready: ReadyGame,
      actor: PlayerId, chosen: Option[(SiteId, Int)])
      : Either[OathViolation, Vector[CoreOperation]] = chosen match
    case None => Right(Vector.empty)
    case Some(slot @ (site, index)) => (for
        here <- ready.game.current.faceUpDenizenSite(card.id)
        if openSlots(catalog, ready).contains(slot)
      yield Vector[CoreOperation](Move(Piece.Card(cardId),
        PositionedLocation(Location.Site(here)),
        PositionedLocation(Location.Site(site)),
        by = Some(actor)))).toRight(
      OathViolation.InvalidEventOrder(
        s"${DecisionOptionRef.SiteSlot(site, index).wireId} is not an " +
          "empty slot Moving Market can move to"))

  /** The favor, once the card stands at the chosen slot's site. */
  private def gain(ready: ReadyGame, actor: PlayerId,
      chosen: Option[(SiteId, Int)])
      : Either[OathViolation, Vector[CoreOperation]] =
    Right(chosen.toVector.collect {
      case (site, _)
          if ready.game.current.faceUpDenizenSite(card.id).contains(site) =>
        Gain.Favor(actor, Suit.Nomad, Gained)
    }.flatMap(gain => TradeFavor.record(ready, gain) :+ gain))

  /** Written when the card stands at the chosen slot's site. The favor is
    * read from the gain's step; with none, the line names only the move. */
  private def movedNote(states: NoteStates, actor: PlayerId,
      chosen: Option[(SiteId, Int)]): Option[LogNote] = for
    (site, _) <- chosen
    if states.now.game.current.faceUpDenizenSite(card.id).contains(site)
  yield
    val card = PowerSourceRef.Card(cardId)
    val gained = states.previous.fold(0)(NoteSupport.favor(_, actor))
    if gained > 0 then NoteSupport.toBank(states, actor)(moved(card,
      NoteArg.Site(site), NoteArg.Amount(gained, NoteUnit.Favor),
      NoteArg.Bank(Suit.Nomad)))
    else movedOnly(card, NoteArg.Site(site))
