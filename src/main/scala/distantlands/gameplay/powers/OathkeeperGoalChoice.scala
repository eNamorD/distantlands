package distantlands.gameplay.powers

import distantlands.gameplay.{AskOne, OptionKind}
import distantlands.model._

/** The question a power asks to change the Oathkeeper goal, and the line
  * that tells the change (catalog batch 8, slice 2). The Red Seer and True
  * Oath ask it.
  *
  * Every goal is listed in printed order, as a button keyed by the goal's
  * own key. The current goal is shown unavailable, and so is each goal the
  * power bars, the current goal's reason first.
  */
object OathkeeperGoalChoice:
  val currentGoal: String = "The current goal"

  def label(goal: OathkeeperGoal): String = goal match
    case OathkeeperGoal.Supremacy => "Supremacy"
    case OathkeeperGoal.Protection => "Protection"
    case OathkeeperGoal.ThePeople => "The People"
    case OathkeeperGoal.Devotion => "Devotion"

  /** The goal's name inside a sentence, "the People". */
  def named(goal: OathkeeperGoal): String = goal match
    case OathkeeperGoal.ThePeople => "the People"
    case other => label(other)

  def ref(goal: OathkeeperGoal): DecisionOptionRef.Button =
    DecisionOptionRef.Button(goal.key)

  /** Each goal as its button, keyed by the goal's own key. */
  val goal: OptionKind[OathkeeperGoal] = OptionKind.buttons(
    OathkeeperGoal.all.map(goal => (goal, ref(goal), label(goal)))*)

  /** Each goal as `goal` offers it, unavailable when it is the current
    * goal in `ready` or barred, the current goal's reason first. */
  def shown(ready: ReadyGame, barred: Map[OathkeeperGoal, String])
      : OptionKind[OathkeeperGoal] = goal.shownAs((goal, shown) =>
    val reason =
      if goal == ready.game.campaign.oathkeeperGoal then Some(currentGoal)
      else barred.get(goal)
    reason.fold(shown)(written =>
      DecisionOption.Unavailable(shown, OptionReason.Written(written))))

  def options(ready: ReadyGame, barred: Map[OathkeeperGoal, String])
      : Vector[DecisionOption] =
    OathkeeperGoal.all.map(shown(ready, barred).option)

  /** A choice of goal under `decisionId`, offered as `options` offers it:
    * ask it with `OathkeeperGoal.all`. */
  def choice(decisionId: String, ready: ReadyGame,
      barred: Map[OathkeeperGoal, String]): AskOne[OathkeeperGoal] =
    AskOne(decisionId, shown(ready, barred))

  /** The answered goal set, while it is neither the current goal nor
    * barred. */
  def set(ready: ReadyGame, pending: PendingTree, decisionId: String,
      barred: Set[OathkeeperGoal])
      : Either[OathViolation, Vector[CoreOperation]] =
    AskOne(decisionId, goal).required(pending.answered)
      .flatMap(setTo(ready, _, barred))

  /** `goal` set, while it is neither the current goal nor barred. */
  def setTo(ready: ReadyGame, goal: OathkeeperGoal,
      barred: Set[OathkeeperGoal])
      : Either[OathViolation, Vector[CoreOperation]] =
    Either.cond(goal != ready.game.campaign.oathkeeperGoal && !barred(goal),
      Vector[CoreOperation](SetOathkeeperGoal(goal)),
      OathViolation.InvalidEventOrder(
        s"the Oathkeeper goal cannot change to ${goal.key}"))

  /** "Changed the Oathkeeper goal to Protection.", named `name`. */
  def changed(notes: NoteSet, name: String): NoteKey =
    notes.key(name, Vector(
    NotePart.Text("Changed the Oathkeeper goal to "), NotePart.Arg(0),
    NotePart.Text(".")))

  /** The line for the goal the step before set, if it changed one. */
  def changedNote(states: NoteStates, key: NoteKey,
      source: PowerSourceRef): Option[LogNote] = for
    (before, after) <- states.previous
    goal = after.game.campaign.oathkeeperGoal
    if goal != before.game.campaign.oathkeeperGoal
  yield key(source, NoteArg.Goal(goal))
