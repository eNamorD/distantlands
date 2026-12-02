package distantlands.frontend

import distantlands.protocol.{GameIntent => GameCommand, _}
import org.scalajs.dom

/** The client half of the generic walker decision contract. Both panels
  * are sourced from the projected query.
  *
  * Everything here reads `WalkerDecisionState.query` -- the projected,
  * power-transformed `Decide` -- rather than deriving what to offer. So the
  * option set a panel renders and the option set the engine accepts are the
  * same set, and a power that changes one changes the other. What the
  * renderers still supply is interpretation of a KNOWN option: Recover's
  * Continue button keeps its supply-aware label and disabled state, which is
  * a richer interaction over an option the engine declared, not an
  * independent judgement about who is eligible.
  */
private[frontend] object WalkerPanelSupport:
  import ServerUiSupport.{button, element, text}

  /** The two button keys Recover's continue/stop query declares. Read to
    * decide which projected option gets the supply-aware treatment below --
    * never to decide whether that option exists.
    */
  private[frontend] val continueOptionKey = "continue"
  private[frontend] val stopOptionKey = "stop"
  /** Why the buy is withheld when the acting player has no Supply. */
  private[frontend] val NoSupplyReason = "No Supply left."

  /** The answer for any projected choose-one option, built from the option's
    * own `kind`/`id` pair. One builder serves Recover's buttons and its
    * relics because a generic `ChooseOneWire` is all either needs -- the
    * projection carries the identity, so the client never has to know which
    * variant it is holding.
    */
  private[frontend] def resolveChooseOneCommand(decision: WalkerDecisionState,
      option: DecisionOptionState): GameCommand.ResolveWalker =
    GameCommand.ResolveWalker(decision.decisionId,
      DecisionAnswerWire.ChooseOneWire(option.kind, option.id))

  /** The sentence the glyph row is read as, for a reader who cannot see the
    * symbols. It is the accessible name of the row, never printed, and only
    * asked for once there are faces: before the first roll the totals line
    * already says the target.
    *
    * Each face is said as the word it carries -- "two swords and a skull",
    * never its wire key.
    */
  private[frontend] def rollOutcomeSummary(outcome: WalkerRollOutcomeState): String =
    val total =
      if poolLabel(outcome.pool) == ShieldsLabel then
        s"${outcome.score} shields so far"
      else s"${poolLabel(outcome.pool)} ${outcome.score}"
    s"Rolled ${outcome.faces.map(_.word).mkString(", ")} -- $total" +
      outcome.target.fold("")(target => s" (need $target)") +
      outcome.detail.map(", " + _).mkString + "."

  private val ShieldsLabel = "Shields"

  /** What a roll is called in a total line. A pool key is a wire string, so an
    * unknown one is printed as it arrives rather than guessed at.
    */
  private[frontend] def poolLabel(pool: String): String = pool match
    // Explore rolls as a Recover does, against its own difficulty.
    case "recover" | "explore" => ShieldsLabel
    case "campaign.attack" => "Attack"
    case "campaign.defense" => "Defense"
    case other => other

  /** Renders the Recover panel for whichever of the parks
    * (`ParkedDecision.route`) the walker is at. Shows the roll so far
    * (`rollFeedback`: the dice, then the totals line) above each park's
    * controls, and gates buying more dice on the player actually having
    * supply -- as the legacy (deleted) Recover panel did. Recover rolls as
    * the walker walks, so the continue answer both buys the dice and throws
    * them, and its label says so.
    */
  private[frontend] def renderRecoverPanel(
      surface: ParkedDecision.Surface.Recover, value: GameProjection,
      canControl: Boolean, panel: dom.Element, controls: TableControls): Unit =
    val decision = surface.decision
    val ask = ConsentAsking.asker(decision.decisionId, value, canControl,
      controls)
    surface.step match
      case ParkedDecision.RecoverStep.Choice(query) =>
        panel.appendChild(text("h2", "", decisionHeading(query)))
        rollFeedback(decision, panel)
        statusFacts(decision.status, panel)
        val hasSupply = value.playerBoards.exists(board =>
          value.activeParticipantId.contains(board.playerId) &&
            board.supply >= 1)
        // One control per PROJECTED option, so a power that drops Continue
        // or adds a third choice changes this panel with no edit here. The
        // two known keys keep their richer copy and the supply gate; any
        // other option falls back to the query's own declared label.
        query.options.foreach { option =>
          val spendsSupply = option.id == continueOptionKey
          val (label, className) =
            if spendsSupply then ("Roll two more dice (1 Supply)", "recover-add")
            else if option.id == stopOptionKey then ("Stop Recover", "recover-stop")
            else (option.label, "")
          val control = button(label, className)
          control.disabled = !canControl
          answers(control, option, decision, ask, controls,
            "walker-choice-askable")
          // Without the Supply the buy is withheld, not merely disabled, so
          // the control says why it cannot be used.
          if spendsSupply && !hasSupply then
            HoverTip.withhold(control, NoSupplyReason)
          panel.appendChild(control)
          withholds(control, option)
        }
      case ParkedDecision.RecoverStep.Relic(query) =>
        panel.appendChild(text("h2", "", decisionHeading(query)))
        rollFeedback(decision, panel)
        statusFacts(decision.status, panel)
        // A relic at the site the actor stands on is one they can read, so
        // the option is the card itself. The button takes it; a click on the
        // card still opens the inspector, as everywhere else.
        val relics = EvenRows.watch(element("div", "card-choices"))
        query.options.foreach { option =>
          val choice = element("div", "card-choice")
          option.card.foreach(card => choice.appendChild(
            CardFace.render(card.copy(orientation = Some("face-up")))))
          val choose = button("Take facedown", "recover-relic-choice")
          choose.setAttribute("aria-label", s"Take ${option.label} facedown")
          choose.disabled = !canControl
          answers(choose, option, decision, ask, controls,
            "walker-choice-askable")
          choice.appendChild(choose)
          relics.appendChild(choice)
          withholds(choose, option)
        }
        panel.appendChild(relics)

  /** An option shown with why it may not be chosen: its control is
    * withheld (`HoverTip.withhold`), so hover, focus or a tap names the
    * reason. Without a reason it is simply disabled. An option with a warning
    * keeps its control as it is and names its reason the same way. Any other
    * option is left as it is.
    */
  /** Wires `control` to answer `decision` with `option`. An askable option
    * asks its granters first (consent design, "Frontend") and is marked with
    * `askableClass`; any other submits the answer at once.
    */
  private[frontend] def answers(control: dom.html.Button,
      option: DecisionOptionState, decision: WalkerDecisionState,
      ask: (DecisionOptionState, dom.html.Element) => Unit,
      controls: TableControls, askableClass: String): Unit =
    if option.state == "askable" then
      control.classList.add(askableClass)
      control.onclick = _ => ask(option, control)
    else control.onclick = _ =>
      controls.submitCommand(resolveChooseOneCommand(decision, option))

  /** What opens most parked panels, in this order: the roll the question is
    * asked after, the question as the heading, then the facts the server
    * shows beside it. Returns the heading.
    */
  private[frontend] def header(decision: WalkerDecisionState,
      query: DecisionQueryState, panel: dom.Element): String =
    rollFeedback(decision, panel)
    val heading = decisionHeading(query)
    panel.appendChild(text("h2", "", heading))
    statusFacts(decision.status, panel)
    heading

  private[frontend] def withholds(control: dom.html.Button,
      option: DecisionOptionState): Unit =
    if option.state == "unavailable" then option.reason.fold(
      control.disabled = true)(HoverTip.withhold(control, _))
    else if option.state == "warning" || option.state == "askable" then
      option.reason.foreach(HoverTip.set(control, _))

  private[frontend] def renderChooseOnePanel(
      surface: ParkedDecision.Surface.ChooseOne, value: GameProjection,
      canControl: Boolean, panel: dom.Element, controls: TableControls): Unit =
    val decision = surface.decision
    val query = surface.query
    val ask = ConsentAsking.asker(decision.decisionId, value, canControl,
      controls)
    // The roll the question is asked after (a Campaign's relocation),
    // first, as on every panel a roll belongs beside.
    header(decision, query, panel)
    // The card a placement is about is not among its options; it is drawn
    // with the cards in hand (`temporaryHandPreview`), not here.
    // What this loop has already applied. A `Repeat` re-asks with the
    // chosen answers removed, so the panel otherwise reads as resetting.
    if decision.answeredOptions.nonEmpty then
      val played = element("div", "plans-played")
      played.appendChild(text("h3", "", "Plans played"))
      val list = element("ul", "")
      decision.answeredOptions.foreach(option =>
        list.appendChild(text("li", "", option.label)))
      played.appendChild(list)
      panel.appendChild(played)
    query.options.foreach { option =>
      val label = if option.kind == "player" then
        value.players.find(_.playerId == option.id).map(_.displayName)
          .getOrElse(option.label)
      else option.label
      // A label may name a cost or a die face as its token ("[secret]
      // Reroll all with Jinx"), drawn as the glyph and named in words.
      val choose = button("", "walker-choice")
      val words = element("span", "walker-choice-label")
      RulesTextRenderer.inline(label, words)
      choose.appendChild(words)
      val spoken = RulesTextRenderer.spoken(label)
      if spoken != label then choose.setAttribute("aria-label", spoken)
      // A favor bank is named by its suit, and a suit is read as its
      // symbol everywhere else on the table.
      if option.kind == "favor-bank" then
        choose.insertBefore(RulesTextRenderer.glyph(s"suit-${option.id}"),
          choose.firstChild)
      // A battle plan and a modifier lead with the tab their card prints, so
      // the two never read alike: a crown in the plan's side colour, or an
      // arch holding the action's emblem.
      powerMark(decision, option).foreach(mark =>
        choose.insertBefore(mark, choose.firstChild))
      option.badge.foreach { badge =>
        val chip = element("span", s"option-badge ${badgeClass(badge)}")
        if badgeClass(badge) == "option-cost" then
          RulesTextRenderer.cost(badge, chip)
        else RulesTextRenderer.inline(badge, chip)
        choose.appendChild(chip)
        // Named in words: the content alone reads the label and the chip
        // run together.
        choose.setAttribute("aria-label",
          s"$spoken, ${RulesTextRenderer.spoken(badge)}")
      }
      choose.disabled = !canControl
      // A card option reads its rules text on hover, as the menu panel's
      // power buttons do, and a legacy its goal, as the legacy strip does;
      // `withholds` below puts a reason in its place.
      option.card.filter(_ => option.badge.isEmpty)
        .flatMap(card => card.legacyGoal.map(_.text).orElse(card.rulesText))
        .foreach(HoverTip.set(choose, _))
      answers(choose, option, decision, ask, controls, "walker-choice-askable")
      // A battle plan is chosen by reading what it does, so its card is
      // drawn above its button -- beside it, never inside: the face is
      // itself a button that opens the inspector, and a click meant to
      // read the card must not also commit a plan that applies at once.
      // Gated on the badge, not merely on the card: Muster, Search, Forge
      // and other choose-one queries also offer cards, and those keep
      // their labelled text button.
      option.card.filter(_ => option.badge.nonEmpty) match
        case Some(card) =>
          val choice = element("div", "card-choice")
          choice.appendChild(CardFace.render(
            card.copy(orientation = Some("face-up"))))
          choice.appendChild(choose)
          panel.appendChild(choice)
        case None => panel.appendChild(choose)
      withholds(choose, option)
      // A price among the details names its tokens, drawn as their glyphs.
      if option.details.nonEmpty then
        val details = element("p", "walker-choice-details")
        RulesTextRenderer.cost(option.details.mkString(" · "), details)
        panel.appendChild(details)
    }

  /** The tab a power option's card prints for the power offered: the crown
    * its plan-side chip names, or, at a major action's modifier decision
    * (`{action}.modifiers`), the arch of the card's modifier of that action.
    * None for an option that offers no such power. */
  private[frontend] def powerMark(decision: WalkerDecisionState,
      option: DecisionOptionState): Option[dom.Element] =
    option.badge.flatMap(PowerMarks.planForBadge).orElse {
      val action = Option.when(decision.decisionId.endsWith(".modifiers"))(
        decision.decisionId.stripSuffix(".modifiers"))
      for
        key <- action
        card <- option.card
        power <- card.powers.find(_.modifier.exists {
          case projection.ModifierMarkProjection.Action(actions) =>
            actions.contains(key)
          case _ => false })
      yield PowerMarks.action(key, power.persistent)
    }

  /** The three battle-plan chips, so a side reads as a colour as well as a
    * word. Any other badge is a cost and gets the plain cost chip.
    */
  private def badgeClass(badge: String): String = badge match
    case "Attack Plan" => "plan-side-attack"
    case "Defense Plan" => "plan-side-defense"
    case "Battle Plan" => "plan-side-both"
    case _ => "option-cost"

  /** The facts the server shows beside a decision, a label and its value a
    * line: a Campaign's forces and dice, what the picks paid. Drawn for
    * whoever decides and, from `walkerWaiting`, for everyone who waits. */
  private[frontend] def statusFacts(
      status: Vector[projection.WalkerStatusProjection],
      panel: dom.Element): Unit =
    if status.nonEmpty then
      val facts = element("div", "walker-status")
      status.foreach { fact =>
        val line = element("p", "walker-status-line")
        line.appendChild(text("span", "", fact.label))
        line.appendChild(text("b", "", fact.value))
        facts.appendChild(line)
      }
      panel.appendChild(facts)

  /** The faces as the symbols printed on them, then one line of totals: what
    * the roll came to, the number it is measured against where there is one,
    * and any consequence the engine already worded.
    */
  private[frontend] def rollFeedback(decision: WalkerDecisionState,
      panel: dom.Element): Unit =
    decision.rollOutcome.foreach { outcome =>
      if outcome.faces.nonEmpty then
        val row = element("p", "walker-roll-faces")
        // A paragraph may not carry a name of its own; as an image the row
        // is read as the one sentence the glyphs add up to.
        row.setAttribute("role", "img")
        row.setAttribute("aria-label", rollOutcomeSummary(outcome))
        row.appendChild(DieFaceChip.roll(outcome.faces))
        panel.appendChild(row)
      val parts = Vector(s"${poolLabel(outcome.pool)} ${outcome.score}") ++
        outcome.target.map(target => s"need $target") ++ outcome.detail
      panel.appendChild(text("p", "walker-roll-totals", parts.mkString(" · ")))
    }

  /** What a parked decision's panel calls itself.
    *
    * It comes off the query. They used to branch on
    * `decision.action` to produce Forge's copy, which was the last
    * action-shaped string in a panel whose interaction had already stopped
    * being Forge-specific -- so the panel recognised the decisions it had
    * been written for and had nothing to say about any other. Now the
    * action that declares the question declares what to call it, and this
    * reads it the same way every other projected field is read.
    *
    * The fallback is the whole of what this layer still authors: generic
    * copy for a query that declares none, so a panel is untitled rather
    * than unusable. Never action-specific copy, and never a lookup table
    * that would grow one entry per action.
    */
  private[frontend] def decisionHeading(query: DecisionQueryState): String =
    query.heading.getOrElse("Resolve decision")

  /** What a choose-many's confirm button says with `picked` options chosen:
    * the query's counted label, "Reveal 2 cards", with the locked options
    * added to the count where the query says they count. A query that
    * declares none gets the generic "Confirm".
    */
  private[frontend] def chooseManyConfirmLabel(
      query: DecisionQueryState.ChooseMany, picked: Int): String =
    query.confirm.fold("Confirm")(confirm => confirm.of(picked +
      (if confirm.countsLocked then query.options.count(_.state == "locked")
       else 0)))

  /** A query that keeps exactly one thing says which one on its button.
    *
    * Read off the section's cap rather than its name: a section bounded at
    * one, holding one, is the answer in miniature, so the button can name
    * it -- "Keep Old Oak" -- instead of a generic confirmation. Its label
    * supplies the verb, so nothing here knows what a Keep is. Any other
    * shape falls back to what the query calls its own confirmation.
    */
  private[frontend] def partitionConfirmLabel(
      query: DecisionQueryState.Partition,
      draft: WalkerPartitionDraft): String =
    query.sections.filter(_.maxAllowed.contains(1))
      .flatMap(section => draft.optionsIn(section.key) match {
        case Vector(only) => Some(s"${section.label} ${only.label}")
        case _ => None
      }).headOption.getOrElse(query.confirmLabel.getOrElse("Confirm"))

  /** Whether a zone's order is part of the answer the player should be told
    * about: the zone that takes whatever is left over, with no minimum to
    * meet and no cap to hit, holding enough cards for an order to exist.
    *
    * Keyed on that shape rather than on the word "Discard". A name match
    * would stop matching the day the section is renamed -- silently, and
    * exactly when a discard still exists -- where this at worst explains an
    * order in some future leftover zone that has none, which is visible.
    */
  private[frontend] def ordered(section: DecisionSectionState,
      held: Int): Boolean =
    section.minRequired == 0 && section.maxAllowed.isEmpty && held > 1

  /** The keep-one shape: exactly two sections, one that holds exactly one
    * and one that takes whatever is left. Search and the starting adviser
    * both ask it. The pair is (the capped section, the leftover section).
    *
    * Read off the bounds, like [[ordered]], never off the word "Keep". On
    * this shape the capped section swaps on arrival, and the minimums say
    * nothing a player has to be told.
    */
  private[frontend] def keepOne(query: DecisionQueryState.Partition)
      : Option[(DecisionSectionState, DecisionSectionState)] =
    cappedAndLeftover(query)(_.maxAllowed.contains(1))

  /** The keep-some shape: as [[keepOne]], but the capped section holds
    * one to more than one (Land Warden's Search keeps one or two). The
    * order of the cards it holds is the order they are played in. */
  private[frontend] def keepSome(query: DecisionQueryState.Partition)
      : Option[(DecisionSectionState, DecisionSectionState)] =
    cappedAndLeftover(query)(_.maxAllowed.exists(_ > 1))

  /** Exactly two sections, in either order: one with a minimum of one
    * whose cap `cap` accepts, and one that takes whatever is left. The
    * pair is (the capped section, the leftover section). */
  private def cappedAndLeftover(query: DecisionQueryState.Partition)(
      cap: DecisionSectionState => Boolean)
      : Option[(DecisionSectionState, DecisionSectionState)] =
    query.sections match
      case Vector(first, second) =>
        def capped(section: DecisionSectionState) =
          section.minRequired == 1 && cap(section)
        def leftover(section: DecisionSectionState) =
          section.minRequired == 0 && section.maxAllowed.isEmpty
        if capped(first) && leftover(second) then Some(first -> second)
        else if capped(second) && leftover(first) then Some(second -> first)
        else None
      case _ => None

  /** "one", "one or two", or "one to {most}" for a capped section. */
  private def upTo(section: DecisionSectionState): String =
    section.maxAllowed.filter(_ > 1).fold("one") {
      case 2 => "one or two"
      case most => s"one to $most"
    }

  /** The instruction line, assembled from the query's own sections. The
    * keep-one and keep-some shapes read like the rulebook's own sentence;
    * every other
    * shape lists each section with its minimum.
    */
  private[frontend] def partitionInstruction(
      query: DecisionQueryState.Partition): String =
    "Drag and drop the cards. " + (keepOne(query).orElse(keepSome(query)) match
      case Some((capped, leftover)) =>
        s"${capped.label} ${upTo(capped)}; " +
          s"${leftover.label.toLowerCase} the rest."
      case None =>
        s"Assign every option: ${query.sections.map(section =>
          s"${section.label} (${section.minRequired})").mkString(", ")}.")

  /** Renders a parked partition decision as the shared two-zone
    * interaction: one zone per projected section, holding the options the
    * player has put there, each movable by drag.
    *
    * Every label and every minimum comes from the query, and confirmation
    * is `PartitionDecisionState.canConfirm` -- so nothing here knows Forge's
    * printed cost, and a power that adds or removes an option changes this
    * panel with no edit. This is the same interaction Keep/Discard runs,
    * borrowed rather than reimplemented.
    */
  private[frontend] def renderPartitionPanel(
      surface: ParkedDecision.Surface.Partition,
      partition: Option[WalkerPartitionDraft], canControl: Boolean,
      panel: dom.Element, controls: TableControls): Unit =
    val decision = surface.decision
    val query = surface.query
    panel.appendChild(text("h2", "", decisionHeading(query)))
    panel.appendChild(text("p", "partition-instruction",
      partitionInstruction(query)))
    partition.filter(_.decisionId == decision.decisionId)
        .foreach { draft =>
      val zones = element("div", "decision-zones partition-zones")
      query.sections.foreach(section =>
        zones.appendChild(partitionZone(section, query, draft)))
      PartitionDrag.attach(zones, draft, controls)
      panel.appendChild(zones)
      val confirm = button(partitionConfirmLabel(query, draft),
        "partition-confirm")
      confirm.disabled = !canControl || !draft.canConfirm
      confirm.onclick = _ =>
        draft.command.foreach(controls.submitCommand)
      // Its own strip, which the stylesheet pins to the pane's bottom edge:
      // the answer is the last step, and it stays in view while the zones
      // scroll above it.
      val footer = element("div", "partition-footer")
      footer.appendChild(confirm)
      panel.appendChild(footer)
    }

  private def partitionZone(section: DecisionSectionState,
      query: DecisionQueryState.Partition, draft: WalkerPartitionDraft)
      : dom.Element =
    val zone = element("section", "decision-zone partition-zone")
    zone.setAttribute("data-section-key", section.key)
    zone.appendChild(text("h3", "", section.label))
    // A minimum is worth a line where the player has to meet one. On the
    // keep-one shape the slot always holds its one and the rest has none.
    if keepOne(query).isEmpty && keepSome(query).isEmpty then
      zone.appendChild(text("p", "decision-zone-helper",
        s"At least ${section.minRequired}."))
    val held = draft.optionsIn(section.key)
    // Own row: a zone that holds heading and options together measures as
    // wide as all of them laid end to end, whatever it can wrap to.
    val options = element("div", "partition-options")
    held.foreach(option => options.appendChild(partitionOption(option)))
    // An empty zone that must take a card says where it goes. The
    // stylesheet hides it once a dragged card's preview joins the row.
    if held.isEmpty && section.minRequired > 0 then
      // Shaped like the cards it waits for: a legacy lies on its side.
      val landscape = query.options.flatMap(_.card)
        .exists(_.cardKind == "legacy")
      options.appendChild(text("div", if landscape then
        "partition-slot partition-slot-landscape" else "partition-slot",
        "Drag a card here"))
    zone.appendChild(options)
    // The order, told on the row's first and last cards rather than by a
    // control on each card, so it stays true however the row wraps. The
    // engine stacks the leftovers in this order, so the last one is the
    // pile's top and the next Search's first draw; on the keep-some shape
    // the kept cards are played in this order. The captions follow the
    // zone's shape, not its count: the stylesheet draws them on the live
    // end cards, so a drag that brings a second card in shows them at once.
    val playedInOrder = keepSome(query).exists(_._1.key == section.key)
    val ends =
      if ordered(section, 2) then
        Some(("Bottom", "Top", "The last one lands on top of the pile."))
      else if playedInOrder then
        Some(("First", "Last", "They are played in this order."))
      else None
    ends.foreach { (first, last, meaning) =>
      options.setAttribute("data-first", first)
      options.setAttribute("data-last", last)
      // A card's caption reads these: attr() would read the card's own.
      val style = options.asInstanceOf[dom.html.Element].style
      style.setProperty("--first-caption", s"\"$first\"")
      style.setProperty("--last-caption", s"\"$last\"")
      if held.size > 1 then
        zone.appendChild(text("p", "decision-zone-order", meaning))
    }
    zone

  private def partitionOption(option: DecisionOptionState): dom.Element =
    val item = WalkerPartitionDraft.itemId(option)
    val node = element("article", "decision-option")
    node.setAttribute("data-option-id", item)
    node.setAttribute("aria-label", option.label)
    // The article has no keydown handler and never did, so it takes no tab
    // stop: in front of a modal trigger it would be a dead stop the user has
    // to pass through to reach the card.
    // Drag is the only way to move an option, as the instruction line says,
    // and `PartitionDrag` handles it for every zone at once, the click that
    // ends a drag included. The option holds nothing but its card.
    node.appendChild(option.card.fold[dom.Element](
      text("span", "option-summary", option.label))(CardFace.render))
    node
