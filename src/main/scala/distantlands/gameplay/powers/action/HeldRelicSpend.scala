package distantlands.gameplay.powers.action

import distantlands.gameplay.{AskOne, NoteSupport, OptionKind}
import distantlands.gameplay.powers.PlayerFacts
import distantlands.model._

/** A relic the player holds, faceup or facedown, chosen and then spent:
  * Arcane Brokers and Bog discard it, Relic Breaker buries it (catalog batch
  * 3 rulings, slice 3a).
  *
  * Two steps. A live `Branch` always asks, and with no relic held the
  * question is its Continue screen. A required batch then spends the chosen relic and gains the reward
  * together, so the reward comes only with the spending ("X to gain Y"). The
  * Grand Scepter's restriction refuses its discard and its bury, and the
  * batch is required, so the search hides the scepter. The decision shows
  * Continue when nothing can be chosen (`Decide.passWhenEmpty`), so a
  * player holding only the scepter spends and gains nothing.
  *
  * @param spend the spending and the reward for the chosen relic, as it
  *   stands in the player's play area, built against the live state. A reward
  *   that takes from a bank is capped at what the bank holds, because a
  *   required batch refuses a gain its bank cannot give in full.
  */
final class HeldRelicSpend(decisionId: String, heading: String,
    spend: (ReadyGame, PlayerId, RelicState) => Vector[CoreOperation]):
  /** The held relic to spend. */
  private val spending = AskOne(decisionId, OptionKind.relic)

  def steps(player: PlayerId): Vector[Operation] = Vector(
    Branch((live, _) => ask(live, player)),
    BuildOps((live, pending) => spent(live, player, pending), required = true))

  /** The spending's line. `spent` restates the relic the step before the
    * note took, with the tokens it carried then and that step. With none
    * spent, `bare` says so when the player holds no relic at all; a relic
    * still held, such as a refused Grand Scepter, writes nothing. */
  def spentNote(states: NoteStates, player: PlayerId, bare: => LogNote)(
      spent: (RelicId, Tokens, NoteSupport.Step) => LogNote)
      : Option[LogNote] = spentRelic(states, player) match
    case Some((relic, tokens)) => states.previous.map(spent(relic, tokens, _))
    case None => Option.when(held(states.now, player).isEmpty)(bare)

  private def spentRelic(states: NoteStates, player: PlayerId)
      : Option[(RelicId, Tokens)] = for
    step <- states.previous
    relic <- NoteSupport.relicsLost(step, player).headOption
    before <- held(step._1, player).find(_.id == relic)
  yield (relic, before.tokens)

  private def held(ready: ReadyGame, player: PlayerId): Vector[RelicState] =
    PlayerFacts.player(ready, player).toOption.toVector.flatMap(_.relics)

  private def ask(ready: ReadyGame, player: PlayerId): Vector[Operation] =
    Vector(spending.ask(player, held(ready, player).map(_.id))(
      DecisionQuery.ChooseOne(_, heading = Some(heading)))
      .copy(passWhenEmpty = true))

  /** No answer means the search left no relic to offer. */
  private def spent(ready: ReadyGame, player: PlayerId, pending: PendingTree)
      : Either[OathViolation, Vector[CoreOperation]] =
    spending.chosen(pending.answered) match
      case None => Right(Vector.empty)
      case Some(chosen) => held(ready, player).find(_.id == chosen)
        .toRight(OathViolation.InvalidEventOrder(
          s"${chosen.value} is not a relic the player holds"))
        .map(spend(ready, player, _))
