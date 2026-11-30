package distantlands.gameplay.oathkeeper

import distantlands.catalog.ExecutableCatalog
import distantlands.gameplay.actions.ProcedureNotes
import distantlands.gameplay.powers.AskOne
import distantlands.model._

/** Declared tree for every Oathkeeper title change (triggered, started by the
  * action boundary).
  *
  * {{{
  * Transfer(holder)  -> Sequence(SetOathkeeper(holder))              // window = OathkeeperTitleChange
  * Choose(holder, c) -> Sequence(Decide(recipient, owner = holder),
  *                        BuildOps(SetOathkeeper))                  // window = OathkeeperTitleChange
  * }}}
  *
  * A single leader is a forced choice, so it omits the `Decide` and applies the
  * transfer itself. `build` is also `rebuild`: only resume commands are
  * accepted while this parks, so the outcome cannot change under it. The
  * window (catalog batch 2, N7) lets a power append what follows a change
  * of holder, after the change: every `SetOathkeeper` this procedure
  * applies changes the holder, since its outcome never names the current
  * one. (Only a role change turns an unchanged holder's title back.)
  */
object OathkeeperProcedure:
  val recipientDecisionId: String = "oathkeeper.recipient"
  /** The leader who takes the title. */
  private val recipient = AskOne[PlayerId](recipientDecisionId, player =>
    DecisionOption.Player(DecisionOptionRef.Player(player)))

  private val notes =
    NoteSet(ProcedureNotes.id(TriggeredProcedureRef.Oathkeeper))
  /** "Oathkeeper passed to p1". */
  val passedToPlayer: NoteKey = notes.key("passed-to-player", Vector(
    NotePart.Text("Oathkeeper passed to "), NotePart.Arg(0)))
  /** No leader qualifies, so the title returns to the bank. */
  val passedToBank: NoteKey = notes.key("passed-to-bank", Vector(
    NotePart.Text("Oathkeeper passed to the bank")))
  def noteKeys: Vector[NoteKey] = notes.declared

  def build(catalog: ExecutableCatalog, state: ReadyGame, actor: PlayerId,
      args: Vector[DecisionOptionRef]): Either[OathViolation, Operation] = for
    _ <- Either.cond(args.isEmpty, (), OathViolation.InvalidEventOrder(
      "the Oathkeeper procedure selects nothing, got " +
        args.map(ref => s"${ref.kind}/${ref.wireId}").mkString(", ")))
    tree <- OathkeeperRules.outcome(state) match
      case OathkeeperOutcome.NoChange => Left(OathViolation.InvalidEventOrder(
        "no Oathkeeper change to perform"))
      case OathkeeperOutcome.Transfer(holder) =>
        Right(Sequence(Vector(SetOathkeeper(holder),
          Note(ProcedureNotes.id(TriggeredProcedureRef.Oathkeeper),
            passedNote)),
          Some(PowerWindow.OathkeeperTitleChange)))
      case OathkeeperOutcome.Choose(holder, candidates) => Right(Sequence(Vector(
        recipient.ask(holder, candidates)(DecisionQuery.ChooseOne(_,
          heading = Some("Choose the Oathkeeper"))),
        // Nothing is asked between the question and this read, so the
        // latest recipient answer is the last answer.
        BuildOps((_, pending) => recipient.latest(pending.answered, candidates)
          .map(chosen => Vector[CoreOperation](SetOathkeeper(Some(chosen))))
          .toRight(OathViolation.InvalidEventOrder(
            "no Oathkeeper recipient answer is recorded"))),
        Note(ProcedureNotes.id(TriggeredProcedureRef.Oathkeeper),
          passedNote)), Some(PowerWindow.OathkeeperTitleChange)))
  yield tree

  /** Who holds the title after the step before the note, when that step
    * changed it. `SetOathkeeper` rejects an unchanged holder, so the rule
    * this replaced posted nothing without a recorded change; the note reads
    * the same fact off the state rather than off the operation. The note is
    * the window's own last child, so a power appending to the window runs
    * after it and cannot leave it reading another step. */
  private def passedNote(states: NoteStates): Option[LogNote] =
    states.previous.filter((before, after) => holder(before) != holder(after))
      .map((_, after) => holder(after).fold(passedToBank.sourceless())(
        taker => passedToPlayer.sourceless(NoteArg.Player(taker))))

  private def holder(ready: ReadyGame): Option[PlayerId] =
    ready.game.current.title.holder
