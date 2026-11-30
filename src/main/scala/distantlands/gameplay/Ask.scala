package distantlands.gameplay

import distantlands.model._

/** One choose-one decision whose options stand for values of `A`: its id,
  * how a value is offered, and how the answer is read back, in one place.
  * The decision is asked and read through the same value, so the two cannot
  * name different ids or different kinds of answer.
  *
  * The answer is read by finding the value whose option it names among
  * `choices`, which must include every value the decision offered. The
  * walker accepts only an offered option (`DecisionQueries.accepts`), so a
  * recorded answer always names one of them: a reader never narrows the
  * option's kind, and a value such as `Option[A]` reads a Decline button as
  * `None` without a separate check. Continue (`Decide.Pass`) names no
  * value, so it reads as no answer.
  */
final class AskOne[A](val id: String, option: A => DecisionOption):
  /** The decision offering `choices`, shaped by `query`. */
  def ask(owner: PlayerId, choices: Vector[A])(
      query: Vector[DecisionOption] => DecisionQuery.ChooseOne): Decide =
    Decide(id, owner, query(choices.map(option)))

  /** The value the first answer chose, if the decision was answered. */
  def chosen(answered: Vector[Answered], choices: Vector[A]): Option[A] =
    answered.collectFirst {
      case Answered(`id`, DecisionAnswer.ChooseOneAnswer(ref), _) => ref
    }.flatMap(valueOf(choices))

  /** The value the answer chose, for a reader the walker reaches only once
    * the decision is answered: no answer is a fault in the walk. */
  def required(answered: Vector[Answered], choices: Vector[A])
      : Either[OathViolation, A] =
    chosen(answered, choices).toRight(AskOne.missing(id))

  /** The value the latest answer chose: a `Repeat` asks once per pass. */
  def latest(answered: Vector[Answered], choices: Vector[A]): Option[A] =
    answered.reverseIterator.collectFirst {
      case Answered(`id`, DecisionAnswer.ChooseOneAnswer(ref), _) => ref
    }.flatMap(valueOf(choices))

  private def valueOf(choices: Vector[A])(ref: DecisionOptionRef): Option[A] =
    choices.find(option(_).ref == ref)

object AskOne:
  /** The refusal when a reader needs an answer the walk did not record. */
  def missing(decision: String): OathViolation = OathViolation
    .InvalidEventOrder(s"no answer is recorded for $decision")

/** One choose-many decision whose options stand for values of `A`, asked
  * and read as [[AskOne]] is. The chosen values come back in answer order.
  */
final class AskMany[A](val id: String, option: A => DecisionOption):
  /** The decision offering `choices`, shaped by `query`. */
  def ask(owner: PlayerId, choices: Vector[A])(
      query: Vector[DecisionOption] => DecisionQuery.ChooseMany): Decide =
    Decide(id, owner, query(choices.map(option)))

  /** The values the answer chose, if the decision was answered. */
  def chosen(answered: Vector[Answered], choices: Vector[A])
      : Option[Vector[A]] =
    answered.collectFirst {
      case Answered(`id`, DecisionAnswer.ChooseManyAnswer(refs), _) => refs
    }.flatMap(refs =>
      val values = refs.flatMap(ref => choices.find(option(_).ref == ref))
      Option.when(values.size == refs.size)(values))

  /** The values the answer chose, for a reader the walker reaches only once
    * the decision is answered: no answer is a fault in the walk. */
  def required(answered: Vector[Answered], choices: Vector[A])
      : Either[OathViolation, Vector[A]] =
    chosen(answered, choices).toRight(AskOne.missing(id))
