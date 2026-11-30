package distantlands.testkit

import distantlands.application.JournalFold
import distantlands.engine.RecordedEvent
import distantlands.gameplay.OathRules
import distantlands.model._
import distantlands.model.OathState.Ready

/** A game's journal replayed: from no game, the way the server replays it,
  * or from a ready game, the way the power harnesses check a walk's events
  * rebuild its end. */
object Journal:
  /** The state `events`, numbered from 0, replay to; fails naming the first
    * event that does not replay, and why. */
  def replayed(rules: OathRules, events: Vector[OathEvent])(
      using munit.Location): OathState =
    val records = events.zipWithIndex.map((event, index) =>
      RecordedEvent(index.toLong, event))
    new JournalFold(rules.evolve).fold(rules.initialState, records).fold(
      failure => munit.Assertions.fail(
        s"event ${failure.index} does not replay: ${failure.violation}"),
      _.state)

  /** The state `events` evolve `from` to, one `rules.evolve` per event, or
    * the violation that stopped the first event that does not evolve. */
  def evolved(rules: OathRules, from: ReadyGame, events: Vector[OathEvent])
      : Either[OathViolation, OathState] =
    events.foldLeft[Either[OathViolation, OathState]](Right(Ready(from)))(
      (state, event) => state.flatMap(rules.evolve(_, event)))
