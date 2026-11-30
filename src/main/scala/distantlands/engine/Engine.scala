package distantlands.engine

/** One durable domain event paired with its zero-based stream position. */
final case class RecordedEvent[E](index: Long, event: E)

/** Pure event evolution used both after commands and during replay. */
trait EventEvolution[S, E, V]:
  def initialState: S
  def evolve(state: S, event: E): Either[V, S]

final case class EventReplayFailure[V](index: Long, violation: V)

/** One journal event with the state it was applied to and the state it made. */
final case class ReplayStep[S, E](event: RecordedEvent[E], before: S, after: S)
