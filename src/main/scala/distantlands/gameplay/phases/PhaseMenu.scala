package distantlands.gameplay.phases

import distantlands.catalog.ExecutableCatalog
import distantlands.gameplay.{AskOne, OptionKind}
import distantlands.gameplay.phases.rest.FinishRestProcedure
import distantlands.gameplay.operations.PowerUseRules
import distantlands.gameplay.phases.wake.TakeWealthProcedure
import distantlands.gameplay.powerresolver.{PhasePowers, QueuedStarts}
import distantlands.gameplay.walker.{ProcedureStart, QueuedStart,
  WalkerPowers}
import distantlands.model._

/** A phase's menu (walker-driven game loop design, "The menus"): one
  * decision over everything the active player may do now in its phase.
  * Each option is the procedure its pick queues.
  *
  * {{{
  * Sequence(
  *   Decide(phase.menu, actor, ChooseOne(options), Panel),
  *   Branch(QueueProcedure(the picked option's entry)))
  * }}}
  *
  * The driver starts it when the queue is empty and more than the phase's
  * ending is available (ruling 3), and starts the picked procedure when this
  * walk ends. An option is available when its start would be accepted
  * (`QueuedStart`), and the walker refuses a pick of any other. The pick's
  * entry has no source, so its walk spends Supply as any start does.
  *
  * The tree runs nothing before its decision, so a resume rebuilds the same
  * question from the same state. The menu is not an action: its walk leaves
  * no boundary due, and the Game Log gives it no section and no line.
  *
  * Phase powers come from the phase power catalog, as Use Power and Forced
  * Wake read them (plan-time ruling 1 of slice 2): one option for each
  * accessible source of each power the player may choose in this phase.
  *
  * Each available option carries what its start costs, and each unavailable
  * one why it cannot start (slice 4, plan-time rulings 2 and 3). An Act
  * action only waivable restrictions refuse is askable of their granters,
  * and a grant is keyed on its pick (`menuPick`; catalog batch 10, slice
  * 13).
  */
object PhaseMenu:
  val decisionId: String = "phase.menu"
  /** The option the actor picks among `listed`, by its reference: the
    * Branch finds the entry it queues in the same `listed`, the menu as
    * built, never one recomputed from a later state. */
  private def pick(listed: Vector[Offered]) = AskOne(decisionId,
    OptionKind[DecisionOptionRef](
      listed.map(offered => offered.option.ref -> offered.option).toMap,
      { case ref => ref }))

  /** One phase's menu: the procedure that asks it, the procedure that ends
    * the phase, which is always its last option, and its words. */
  enum Menu(val phase: Phase, val procedure: TriggeredProcedureRef,
      val ending: PhaseTransitionRef,
      val endingOption: DecisionOptionRef.Button, val endingLabel: String,
      val heading: String):
    case Wake extends Menu(Phase.Wake, TriggeredProcedureRef.WakeMenu,
      PhaseTransitionRef.EndWake, DecisionOptionRef.Button("end-wake"),
      "End Wake", "Use a Wake power or end the phase")
    case Rest extends Menu(Phase.Rest, TriggeredProcedureRef.RestMenu,
      PhaseTransitionRef.FinishRest, DecisionOptionRef.Button("finish-rest"),
      "Finish Rest", "Use a Rest power or finish your turn")
    case Act extends Menu(Phase.Act, TriggeredProcedureRef.ActMenu,
      PhaseTransitionRef.BeginRest, DecisionOptionRef.Button("end-act"),
      "End Act and Rest", "Act: take an action, use a power or rest")

  /** The menu `phase` asks, when it has one. */
  def of(phase: Phase): Option[Menu] = Menu.values.find(_.phase == phase)

  /** The menu `procedure` asks, when it is a menu. */
  def asking(procedure: ProcedureRef): Option[Menu] =
    Menu.values.find(_.procedure == procedure)

  /** The option that takes `resource` with Take Wealth. */
  def takeWealth(resource: WakeResource): DecisionOptionRef.Button =
    DecisionOptionRef.Button(s"take-wealth.${resource.key}")

  /** The button of one of the two powers a source offers in one phase. */
  def powerButton(power: PowerId): DecisionOptionRef.Button =
    DecisionOptionRef.Button(s"use-power:${power.value}")

  /** The option that starts `procedure` with `args` in its phase's menu,
    * when a menu lists one: a phase power's option is its source, or, for a
    * source with two powers of the phase, `powerButton(id)`. */
  def optionFor(procedure: StartableRef, args: Vector[DecisionOptionRef])
      : Option[DecisionOptionRef] = procedure match
    case _: ActionRef.UsePower => args.headOption
    case ActionRef.TakeWealth => WakeResource.all.find(resource =>
      TakeWealthProcedure.selection(resource) == args).map(takeWealth)
    case _ => Menu.values.find(_.ending == procedure).map(_.endingOption)
      .orElse(ActOffers.all.find(offer => offer.procedure == procedure &&
        offer.args == args).map(_.ref))

  /** The menu pick that queued the open walk's entry, as its actor's answer
    * to the menu (catalog batch 10, slice 13): a grant for an Act action
    * the menu showed askable is keyed on it, and the started action finds
    * the grant under it. Only the menu queues an entry with no source and
    * no sender, and only an Act action's pick counts. */
  def menuPick(state: ReadyGame): Option[Answered] = for
    entry <- state.game.current.walkerEntry
    if entry.source.isEmpty && entry.sender.isEmpty &&
      entry.kind == QueueKind.Run
    offer <- ActOffers.all.find(offer => offer.procedure == entry.procedure &&
      offer.args == entry.startArgs)
  yield Answered(decisionId, DecisionAnswer.ChooseOneAnswer(offer.ref),
    entry.actor)

  /** One option of a menu: the entry its pick queues, as the player sees
    * it. */
  final case class Offered(entry: QueuedProcedure, option: DecisionOption)

  /** The menu's options, in order: Take Wealth's two resources in Wake, the
    * Act actions in Act, each phase power's source, then the ending. A
    * source that offers two powers of one phase lists a button for each,
    * named for its power. A resource Take Wealth cannot take now is left
    * out rather than shown with its reason. `powers` keeps each state's
    * options once priced (`OffersMemo`). */
  def offers(menu: Menu, catalog: ExecutableCatalog, ready: ReadyGame,
      actor: PlayerId, phasePowers: PhasePowers, powers: WalkerPowers)
      : Vector[Offered] =
    val settled = OffersMemo.settled(ready)
    powers.offersMemo.offers(
      new OffersMemo.Key(menu, actor, catalog, phasePowers, settled))(
      priced(menu, catalog, settled, actor, phasePowers, powers))

  private def priced(menu: Menu, catalog: ExecutableCatalog, ready: ReadyGame,
      actor: PlayerId, phasePowers: PhasePowers, powers: WalkerPowers)
      : Vector[Offered] =
    def offered(procedure: StartableRef, args: Vector[DecisionOptionRef],
        shown: DecisionOption, group: OptionGroup,
        judging: PhasePowers = phasePowers,
        walking: WalkerPowers = powers): Offered =
      val entry = QueuedProcedure(actor, procedure, args, None, QueueKind.Run)
      Offered(entry, DecisionOption.Grouped(
        QueuedStart.priced(catalog, ready, entry, walking, judging) match
          case Right(cost) =>
            cost.words.fold(shown)(DecisionOption.Badged(shown, _))
          case Left(violation) => DecisionOption.Unavailable(shown,
            QueuedStart.waiting(catalog, ready, entry, walking, judging)
              .flatMap(askFor(ready, actor, _)).getOrElse(
                QueuedStart.needs(catalog, ready, entry, walking, judging)
                  .map(OptionReason.Written(_))
                  .orElse(unwaived(violation))
                  .getOrElse(OptionReason.Written(
                    reason(procedure, violation))))),
        group))
    val wealth: Vector[Offered] =
      if menu != Menu.Wake then Vector.empty
      else WakeResource.all.map(resource => offered(ActionRef.TakeWealth,
        TakeWealthProcedure.selection(resource),
        DecisionOption.Button(takeWealth(resource),
          s"Take Wealth: 1 ${resource.key}"),
        // Take Wealth is neither a major nor a minor action: it is what Wake
        // offers, so it belongs to no band of its own.
        OptionGroup.Other)).filter(offered =>
          offered.option.available || offered.option.askable)
    val acting: Vector[Offered] =
      if menu != Menu.Act then Vector.empty
      else ActOffers.offeredTo(ready, actor).map(offer => offered(offer.procedure, offer.args,
        ActOffers.button(ready, actor, offer),
        offer.actionClass match
          case ActionClass.Major => OptionGroup.Major
          case ActionClass.Minor => OptionGroup.Minor))
    val sourced = for
      power <- phasePowers.powers
      if !power.forced && power.listed(ready, actor) &&
        PhasePowerProcedure.timingOf(menu.phase).contains(power.timing)
      (found, ref) <- PhasePowerProcedure.sources(catalog, ready, actor,
        power)
    yield (power, found, ref)
    val used: Vector[Offered] = sourced.flatMap((power, found, ref) =>
      val shown =
        if sourced.count(_._3 == ref) > 1 then
          Some(DecisionOption.Button(powerButton(power.id),
            power.buttonName.getOrElse(power.id.value)))
        else DecisionOption.forRef(ref).map(option => ref match
          // A site's own name says nothing of what its power does, so the
          // option reads as the power (River, not Headwaters). The
          // reference stays the site's, which the journal records.
          case _: DecisionOptionRef.Site =>
            power.buttonName.fold(option)(DecisionOption.Named(option, _))
          case _ => option)
      val refused = PhasePowerProcedure.refusals(catalog, ready, actor,
        power, found, phasePowers.useRestrictions)
      shown.toVector.map(option =>
        if refused.isEmpty then
          offered(ActionRef.UsePower(power.id), Vector(ref), option,
            OptionGroup.Power)
        else
          // A refusal is shown over a use that could otherwise start: over
          // one that cannot, an ask would gain nothing. The refusing powers
          // are left out of the walk too, since their placement bans
          // refuse the use's own cost under the same grant (catalog batch
          // 8, slice 10).
          val unrefused = offered(ActionRef.UsePower(power.id), Vector(ref),
            option, OptionGroup.Power,
            phasePowers.copy(useRestrictions = Vector.empty),
            powers.without(refused.map(_.power).toSet))
          if !unrefused.option.available then unrefused
          else unrefused.copy(option = DecisionOption.Grouped(
            DecisionOption.Unavailable(option, PowerUseRules.shown(ready,
              actor, refused, consent = true)), OptionGroup.Power))))
    (wealth ++ acting ++ used).distinctBy(_.option.ref) :+ offered(
      menu.ending, Vector.empty, DecisionOption.Button(menu.endingOption,
        endingLabel(menu, ready, actor)), OptionGroup.Ending)

  /** The ask for a start only waivable restrictions refuse (catalog batch
    * 10, slice 13): each granter still to answer, about their powers,
    * covering the grants the started walk looks up. `None` once a granter
    * refused this turn, or when `actor` would have to ask themself, so the
    * option shows its plain reason. */
  private def askFor(ready: ReadyGame, actor: PlayerId,
      needed: Vector[QueuedStarts.Needed]): Option[OptionReason.Askable] =
    val turn = ConsentTurn.of(ready)
    def answer(one: QueuedStarts.Needed) =
      ready.consent.answer(one.key, Some(one.granter), turn)
    val pending = needed.filterNot(answer(_).contains(ConsentAnswer.Granted))
    if needed.exists(answer(_).contains(ConsentAnswer.Refused)) ||
        needed.exists(_.granter == actor) then None
    else pending.headOption.map(first => OptionReason.Askable(first.power,
      first.asked, pending.map(_.granter).distinct.map(granter =>
        ConsentAsk(granter, pending.filter(_.granter == granter)
          .map(_.power).distinct)), pending.map(_.key)))

  /** "End Act and Rest (+5 Supply)": what Rest would return, as the old
    * button said. Any other ending, or a Rest that cannot price it, is
    * its plain label. */
  private def endingLabel(menu: Menu, ready: ReadyGame, actor: PlayerId)
      : String =
    if menu != Menu.Act then menu.endingLabel
    else FinishRestProcedure.supplyGainAtRest(ready, actor).toOption
      .filter(_ > 0)
      .fold(menu.endingLabel)(gain => s"${menu.endingLabel} (+$gain Supply)")

  /** Whether the menu has nothing to ask: its ending is the only option
    * available. Act always asks (ruling 3). */
  def onlyEnding(menu: Menu, offers: Vector[Offered]): Boolean =
    menu != Menu.Act && offers.forall(offered =>
      (!offered.option.available && !offered.option.askable) ||
        offered.entry.procedure == menu.ending)

  def build(menu: Menu, phasePowers: PhasePowers, powers: WalkerPowers)(
      catalog: ExecutableCatalog, ready: ReadyGame, actor: PlayerId,
      args: Vector[DecisionOptionRef]): Either[OathViolation, Operation] =
    val phase = ready.game.current.turn.phase
    for
      _ <- ProcedureStart.noSelection(s"the ${menu.phase.key} menu", args)
      _ <- Either.cond(phase == menu.phase, (),
        OathViolation.WrongPhase(menu.phase, phase))
    yield
      val listed = offers(menu, catalog, ready, actor, phasePowers, powers)
      Sequence(Vector(
        pick(listed).ask(actor, listed.map(_.option.ref))(
          DecisionQuery.ChooseOne(_, heading = Some(menu.heading)))
          .copy(presentation = DecisionPresentation.Panel),
        Branch((_, pending) => pick(listed).chosen(pending.answered)
          .flatMap(ref => listed.find(_.option.ref == ref))
          .map(offered => QueueProcedure(offered.entry): Operation)
          .toVector)))

  /** The plain reason of a waivable refusal no ask is left for, such as
    * the festival's ban on placing on a Trade's source card once its holder
    * refused this turn. */
  private def unwaived(violation: OathViolation): Option[OptionReason] =
    violation match
      case OathViolation.WaivableOperationRejected(_, _, waiver) =>
        Some(OptionReason.Noted(waiver.power, waiver.plain))
      case _ => None

  /** Why an option cannot start, in the player's words. */
  private def reason(procedure: StartableRef, violation: OathViolation)
      : String = (procedure, violation) match
    case (_, OathViolation.StartUnavailable(text)) => text
    case (_, OathViolation.ResourceUnavailable(_, resource)) =>
      s"No ${resource.key} at your site"
    case (_, _: OathViolation.EnemyPawnBlocksTakeWealth) =>
      "Another player's pawn is at your site"
    case (ActionRef.TakeWealth, _: OathViolation.PowerAlreadyUsed) =>
      "Already taken from this site this turn"
    case (ActionRef.TakeWealth, _) => "Cannot take wealth now"
    case (_: ActionRef.UsePower, _: OathViolation.PowerAlreadyUsed) =>
      "Already used this turn"
    case (_: ActionRef.UsePower, _) => "Nothing to do now"
    case (action: ActionRef, _) => ActOffers.reason(action, violation)
    case (PhaseTransitionRef.BeginRest, _) => "Cannot rest now"
    case _ => "Cannot end the phase now"
