package distantlands.gameplay.powers.whenplayed

import distantlands.catalog.{Denizen, ExecutableCatalog, PrintedPower}
import distantlands.gameplay.LookupOne
import distantlands.gameplay.actions.BannerRules
import distantlands.gameplay.powerresolver.{Deferred, PowerCtx}
import distantlands.gameplay.powers.RuledCards
import distantlands.model._

object WizardsConclaveCard extends Denizen(DenizenId("208"), "Wizard's Conclave", Suit.Arcane):
  val power = PrintedPower(PowerId("denizen.wizard-s-conclave"),
    persistent = false, cost = Cost.free,
    text = "**WHEN PLAYED,** the player who rules the most " +
      "[suit-arcane] cards takes the Darkest Secret. You " +
      "decide ties. _Don't remove [secret] from it._")
  val powers: Vector[PrintedPower] = Vector(power)

/** Wizard's Conclave (card 208), WHEN PLAYED: the player who rules the most
  * Arcane cards takes the Darkest Secret. You decide ties. Don't remove
  * secrets from it.
  *
  * Each player's Arcane cards are counted as [[RuledCards]] counts them;
  * when nobody rules one, every player ties. A tie is the actor's question,
  * among the tied players, themselves included. The winner takes the banner
  * by a `Take`, from its holder or, unheld, from the bank, and its secrets
  * stay on it. When the winner already holds it, nothing moves. The take is
  * not required: when Lost Tongue refuses it, it is skipped and the banner
  * stays where it was.
  *
  * The line names the winner, so the tie question is narrated. No generic
  * line exists for a banner's take.
  */
case object WizardsConclave extends WhenPlayedPower:
  val id: PowerId = WizardsConclaveCard.power.id
  val decisionId: String = "cardplay.wizards-conclave.winner"
  private val notes = NoteSet(id)
  override def noteKeys: Vector[NoteKey] = notes.declared
  /** "{Blue} took the {Darkest Secret}." */
  val took: NoteKey = notes.key("took", Vector(NotePart.Arg(0),
    NotePart.Text(" took the "), NotePart.Arg(1), NotePart.Text(".")))
  /** "{Blue} kept the {Darkest Secret}." */
  val kept: NoteKey = notes.key("kept", Vector(NotePart.Arg(0),
    NotePart.Text(" kept the "), NotePart.Arg(1), NotePart.Text(".")))
  /** "The {Darkest Secret} did not move." */
  val none: NoteKey = notes.key("none", Vector(NotePart.Text("The "),
    NotePart.Arg(0), NotePart.Text(" did not move.")))

  val cardId: DenizenId = WizardsConclaveCard.id

  override def narratedDecisions: Set[String] = Set(decisionId)

  private def cardSource: PowerSourceRef = PowerSourceRef.Card(cardId)
  /** The tied leader who takes the Darkest Secret. */
  private val taker = LookupOne[PlayerId](decisionId, player =>
    DecisionOption.Player(DecisionOptionRef.Player(player)))
  private val banner = NoteArg.Banner(Banner.DarkestSecret)

  def effect(ctx: PowerCtx): Vector[Operation] =
    Vector(
      Branch((live, _) => ask(ctx.catalog, live, ctx.actor)),
      Branch((live, pending) => award(ctx.catalog, live, pending)))

  /** The players ruling the most Arcane cards, in seat order: every player
    * when nobody rules one. */
  private def leaders(catalog: ExecutableCatalog,
      ready: ReadyGame): Vector[PlayerId] =
    val counts = ready.game.current.players.map(seat => seat.player ->
      RuledCards.count(catalog, ready, SiteRuler.Player(seat.player),
        Suit.Arcane))
    val most = counts.map(_._2).maxOption.getOrElse(0)
    counts.collect { case (player, count) if count == most => player }

  private def ask(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId): Vector[Operation] =
    leaders(catalog, ready) match
      case found if found.size > 1 => Vector(taker.ask(actor, found)(
        DecisionQuery.ChooseOne(_,
          heading = Some("Wizard's Conclave: choose which tied player " +
            "takes the Darkest Secret"))))
      case _ => Vector.empty

  /** The one leader, or the leader the actor chose. */
  private def winner(catalog: ExecutableCatalog,
      ready: ReadyGame, pending: PendingTree)
      : Option[PlayerId] = leaders(catalog, ready) match
    case Vector(only) => Some(only)
    case found => taker.chosen(pending.answered, found)

  /** Where the take records itself for its line, per winner. */
  private def takeKey(taker: PlayerId): DeferralKey =
    DeferralKey(s"wizards-conclave.take.${taker.value}")

  /** The take, its line and the record's clearing. The tree has one shape
    * whoever holds the banner: the take reads the holder when it runs, takes
    * nothing from the winner, and records itself (`Defer`) for the line, so
    * a walk that parks after the take (The Needle) and is rebuilt on the
    * state the take left keeps its line (Legacy in-play powers R20). */
  private def award(catalog: ExecutableCatalog,
      ready: ReadyGame, pending: PendingTree)
      : Vector[Operation] =
    winner(catalog, ready, pending).toVector.flatMap { taker => Vector(
      BuildOps((live, _) => Right(
        BannerRules.holder(live.game.current, Banner.DarkestSecret) match
          case Some(holder) if holder == taker => Vector.empty
          case holder =>
            val take = Take(Piece.Banner(Banner.DarkestSecret), taker,
              holder.fold[Location](Location.SharedBank)(
                Location.PlayArea(_)), Location.PlayArea(taker))
            Vector(Defer(takeKey(taker), Vector(take)), take))),
      Note(id, states =>
        if Deferred.held(states.now, takeKey(taker)).isEmpty then
          Some(kept(cardSource, NoteArg.Player(taker), banner))
        else takenNote(states, taker)),
      BuildOps((live, _) => Right(
        Option.when(Deferred.held(live, takeKey(taker)).nonEmpty)(
          TakeDeferred(takeKey(taker)): CoreOperation).toVector)))
    }

  /** Whether the winner holds the banner now, or Lost Tongue kept it. */
  private def takenNote(states: NoteStates, taker: PlayerId)
      : Option[LogNote] = Some(
    if BannerRules.holder(states.now.game.current, Banner.DarkestSecret)
        .contains(taker)
    then took(cardSource, NoteArg.Player(taker), banner)
    else none(cardSource, banner))
