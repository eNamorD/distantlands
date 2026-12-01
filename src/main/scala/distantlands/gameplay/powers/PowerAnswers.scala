package distantlands.gameplay.powers

import distantlands.model._

/** Reads of the answers a power's own decisions recorded, for a decision
  * whose options have no `OptionKind` (an [[distantlands.gameplay.AskOne]]
  * reads its own). A power's effect is a `BuildOps`, which runs after the
  * answer is recorded, so it reads `PendingTree.answered`; a note reads
  * `NoteStates.answered`. Continue, which passes an empty choice
  * (`Decide.Pass`), reads as no answer.
  */
object PowerAnswers:
  /** The option the first answer to `decision` chose. */
  def one(answered: Vector[Answered], decision: String)
      : Option[DecisionOptionRef] = answered.collectFirst:
    case Answered(`decision`, DecisionAnswer.ChooseOneAnswer(ref), _)
        if ref != Decide.Pass => ref

  /** The option the latest answer to any of `decisions` chose. A `Repeat`
    * asks its decisions once per pass and `one` reads only the first
    * answer, so a loop reads its latest pass with this, and a loop over
    * several decisions reads whichever was answered last. */
  def last(answered: Vector[Answered], decisions: String*)
      : Option[DecisionOptionRef] = answered.reverseIterator.collectFirst {
    case Answered(id, DecisionAnswer.ChooseOneAnswer(ref), _)
        if decisions.contains(id) && ref != Decide.Pass => ref
  }

  /** The amount a power's `ChooseAmount` was answered with. */
  def amount(answered: Vector[Answered], decision: String): Option[Int] =
    answered.collectFirst:
      case Answered(`decision`, DecisionAnswer.ChooseAmountAnswer(count), _) =>
        count

  /** Every amount `decision` was answered with, in answer order. A `Repeat`
    * asks its decision once per pass and `amount` reads only the first, so
    * a loop reads its passes with this: the latest is the last, and the sum
    * is what every pass chose in all. */
  def amounts(answered: Vector[Answered], decision: String): Vector[Int] =
    answered.collect {
      case Answered(`decision`, DecisionAnswer.ChooseAmountAnswer(count), _) =>
        count }

  /** The options a power's `ChooseMany` was answered with. */
  def many(answered: Vector[Answered], decision: String)
      : Option[Vector[DecisionOptionRef]] = answered.collectFirst:
    case Answered(`decision`, DecisionAnswer.ChooseManyAnswer(refs), _) => refs

  /** The options the latest `Partition` answer to `decision` placed in
    * `section`, in answer order. */
  def placed(answered: Vector[Answered], decision: String, section: String)
      : Option[Vector[DecisionOptionRef]] =
    answered.reverseIterator.collectFirst {
      case Answered(`decision`, DecisionAnswer.PartitionAnswer(placements),
          _) =>
        placements.collect { case DecisionPlacement(ref, `section`) => ref }
    }

  /** The amounts a power's `Distribute` was answered with. */
  def distribution(answered: Vector[Answered], decision: String)
      : Option[Vector[DistributeAmount]] = answered.collectFirst:
    case Answered(`decision`, DecisionAnswer.DistributeAnswer(rows), _) => rows
