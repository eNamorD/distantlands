package distantlands.gameplay.chronicle

import distantlands.gameplay.LookupOne
import distantlands.gameplay.actions.{ProcedureNotes, VisionRules}
import distantlands.gameplay.powers.OathkeeperGoalChoice
import distantlands.model._

/** Swear an Oath, the Throne's last step (CR p. 37). After a win by a
  * Vision, the Oathkeeper goal becomes that Vision's goal; a winner who met
  * several Visions at once chooses which one won (catalog batch 11, ruling
  * 30). Otherwise the Throne holder chooses a goal different from the
  * current one. */
object SwearOath:
  val goalDecisionId: String = "chronicle.swear-oath.goal"
  /** Which Vision won, when the winner met several at once. */
  val visionDecisionId: String = "chronicle.swear-oath.vision"
  private val vision = LookupOne[VisionId](visionDecisionId, id =>
    DecisionOption.Vision(DecisionOptionRef.Vision(id)))

  private val noteId = ProcedureNotes.id(TriggeredProcedureRef.ChronicleThrone)
  private val notes = NoteSet(noteId)
  val swore: NoteKey = notes.key("swore", Vector(
    NotePart.Arg(0), NotePart.Text(" declared an Oath of "), NotePart.Arg(1)))
  def noteKeys: Vector[NoteKey] = notes.declared

  val steps: Vector[Operation] = Vector(
    Branch((state, _) => state.game.current.result match
      case Some(GameResult(winner, VictoryKind.Visionary, visions)) =>
        visionGoal(state, winner, visions)
      case _ => ChronicleTasks.forHolder(state, ChronicleTask.Throne)(holder =>
        val goal = OathkeeperGoalChoice.choice(goalDecisionId, state,
          Map.empty)
        Vector(
          goal.ask(holder, OathkeeperGoal.all)(DecisionQuery.ChooseOne(_,
            heading = Some("Swear an Oath"))),
          BuildOps((live, pending) => goal.required(pending.answered,
            OathkeeperGoal.all).flatMap(OathkeeperGoalChoice.setTo(live, _,
              Set.empty)), required = true)))),
    Note(noteId, states => for
      (before, after) <- states.previous
      if before.game.campaign.oathkeeperGoal !=
        after.game.campaign.oathkeeperGoal
      swearer <- states.now.game.current.chronicleTasks.get(ChronicleTask.Throne)
    yield swore.sourceless(NoteArg.Player(swearer),
      NoteArg.Goal(after.game.campaign.oathkeeperGoal))))

  /** The winning Vision's goal, set only when it is not already the goal.
    * With several winning Visions the winner chooses which one won. */
  private def visionGoal(state: ReadyGame, winner: PlayerId,
      visions: Vector[VisionId]): Vector[Operation] =
    visions.filter(VisionRules.trueGoal(_).isDefined) match
      case Vector() => Vector(ChronicleTasks.failing(OathViolation
        .InvalidEventOrder(s"${winner.value} won by no Vision with a goal")))
      case Vector(only) => swear(state, only)
      case several => Vector(
        vision.ask(winner, several)(DecisionQuery.ChooseOne(_,
          heading = Some("Swear an Oath: which Vision won?"))),
        BuildOps((live, pending) => vision.required(pending.answered, several)
          .map(swearing(live, _)), required = true))

  private def swear(state: ReadyGame, vision: VisionId): Vector[Operation] =
    swearing(state, vision) match
      case Vector() => Vector.empty
      case ops => Vector(BuildOps((_, _) => Right(ops), required = true))

  /** `vision`'s goal as the new Oathkeeper goal, unless it already is. */
  private def swearing(state: ReadyGame, vision: VisionId)
      : Vector[CoreOperation] =
    VisionRules.trueGoal(vision)
      .filter(_ != state.game.campaign.oathkeeperGoal)
      .map(SetOathkeeperGoal(_)).toVector
