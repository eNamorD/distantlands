package distantlands.gameplay

import distantlands.model._

/** TRANSITIONAL: the first handle shape, read by looking the answer up in
  * the choices the reader passes. The walker re-selects every `Branch`
  * against later states (`WalkerPowerGather`), where recomputed choices can
  * lose the answered value, so these move to [[AskOne]] / [[AskMany]],
  * which decode the answer alone, and this file is deleted.
  *
  * One choose-one decision whose options stand for values of `A`: its id,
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
final class LookupOne[A](val id: String, option: A => DecisionOption):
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

/** One choose-many decision whose options stand for values of `A`, asked
  * and read as [[LookupOne]] is. The chosen values come back in answer order.
  */
final class LookupMany[A](val id: String, option: A => DecisionOption):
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
