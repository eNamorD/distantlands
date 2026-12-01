package distantlands.gameplay.powers.whenplayed

import distantlands.catalog.{AdviserOnly, Denizen, ExecutableCatalog,
  Locked, PrintedPower}
import distantlands.gameplay.{AskOne, LookupOne}
import distantlands.gameplay.powerresolver.PowerCtx
import distantlands.gameplay.powers.{OathkeeperGoalChoice, RuledCards}
import distantlands.model._

object TrueOathCard extends Denizen(DenizenId("209"), "True Oath",
    Suit.Beast) with Locked with AdviserOnly:
  val power = PrintedPower(PowerId("denizen.true-oath"),
    persistent = false, cost = Cost.free,
    text = "**WHEN PLAYED,** if you rule at least three other " +
      "[suit-beast] cards, you may change the Oathkeeper goal.")
  val powers: Vector[PrintedPower] = Vector(power)

/** True Oath (card 209), WHEN PLAYED: "if you rule at least three other
  * Beast cards, you may change the Oathkeeper goal."
  *
  * The other Beast cards its player rules are read live, as
  * [[RuledCards]] reads ruled cards, without True Oath itself. With three
  * or more, the player chooses a new goal or keeps the current one, which
  * is shown unavailable among the four. With fewer, nothing is asked. The
  * title follows at the end of the action, where the Oathkeeper check reads
  * the new goal.
  *
  * Lines: "Changed the Oathkeeper goal to Protection.", "Kept the
  * Oathkeeper goal." and "Ruled fewer than three other Beast cards." It
  * narrates its question.
  */
case object TrueOath extends WhenPlayedPower:
  val id: PowerId = TrueOathCard.power.id
  val decisionId: String = "cardplay.true-oath.goal"
  val keep: DecisionOptionRef.Button = DecisionOptionRef.Button("keep")
  /** The other Beast cards it needs. */
  val Others: Int = 3
  private val notes = NoteSet(id)
  override def noteKeys: Vector[NoteKey] = notes.declared
  /** "Changed the Oathkeeper goal to Protection." */
  val changed: NoteKey = OathkeeperGoalChoice.changed(notes, "changed")
  /** "Kept the Oathkeeper goal." */
  val kept: NoteKey = notes.key("kept", Vector(
    NotePart.Text("Kept the Oathkeeper goal.")))
  /** "Ruled fewer than three other Beast cards." */
  val unmet: NoteKey = notes.key("unmet", Vector(
    NotePart.Text("Ruled fewer than three other Beast cards.")))

  val cardId: DenizenId = TrueOathCard.id

  override def narratedDecisions: Set[String] = Set(decisionId)

  private def cardSource: PowerSourceRef = PowerSourceRef.Card(cardId)

  /** The other Beast cards `actor` rules. */
  private def others(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId): Int =
    RuledCards.of(catalog, ready, SiteRuler.Player(actor), Suit.Beast)
      .count(_ != cardId)

  def effect(ctx: PowerCtx): Vector[Operation] =
    Vector(Branch((live, _) =>
      if others(ctx.catalog, live, ctx.actor) < Others then
        Vector(Note(id, _ => Some(unmet(cardSource))))
      else
        val goal = changing(live)
        Vector(
          goal.ask(ctx.actor, goals)(DecisionQuery.ChooseOne(_,
            heading = Some("True Oath: you may change the Oathkeeper goal"))),
          BuildOps((ready, pending) =>
            settle(ready, goal.chosen(pending.answered, goals))),
          Note(id, states => note(states,
            goal.chosen(states.answered, goals))))))

  /** A goal to change to, as `ready` offers it, or `None` to keep the
    * current goal. */
  private def changing(ready: ReadyGame) = LookupOne[Option[OathkeeperGoal]](
    decisionId, {
      case Some(goal) => OathkeeperGoalChoice.option(ready, Map.empty)(goal)
      case None => DecisionOption.Button(keep, "Keep the current goal")
    })
  private val goals: Vector[Option[OathkeeperGoal]] =
    OathkeeperGoal.all.map(Some(_)) :+ None

  private def settle(ready: ReadyGame, chosen: Option[Option[OathkeeperGoal]])
      : Either[OathViolation, Vector[CoreOperation]] = chosen match
    case Some(None) => Right(Vector.empty)
    case Some(Some(goal)) =>
      OathkeeperGoalChoice.setTo(ready, goal, Set.empty)
    case None => Left(AskOne.missing(decisionId))

  private def note(states: NoteStates,
      chosen: Option[Option[OathkeeperGoal]]): Option[LogNote] =
    OathkeeperGoalChoice.changedNote(states, changed, cardSource).orElse(
      Option.when(chosen.contains(None))(kept(cardSource)))
