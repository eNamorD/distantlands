package distantlands.gameplay

import distantlands.model._

/** How a value of `A` is offered as a decision option, and read back from
  * the reference an answer records. `read` inverts `option(_).ref`: it
  * reads the reference alone, never the game state, because the walker
  * re-selects every `Branch` against later states (`WalkerPowerGather`),
  * where the offered values may no longer be there to look up.
  */
final case class OptionKind[A](option: A => DecisionOption,
    read: PartialFunction[DecisionOptionRef, A]):
  /** The same values with each option reshaped by `shown`: a label that
    * reads the state, or the option shown unavailable. The reference, and
    * so the reading, stays the same. */
  def shownAs(shown: (A, DecisionOption) => DecisionOption): OptionKind[A] =
    OptionKind(value => shown(value, option(value)), read)

  /** Values of `B` offered as the `A` each stands for: `to` and `from`
    * must invert each other. */
  def as[B](to: A => B, from: B => A): OptionKind[B] =
    OptionKind(value => option(from(value)), read.andThen(to))

  /** These values or `None`, offered as `button`: a Decline or a skip. */
  def orButton(button: DecisionOptionRef.Button, label: String)
      : OptionKind[Option[A]] = OptionKind(
    {
      case Some(value) => option(value)
      case None => DecisionOption.Button(button, label)
    },
    {
      case `button` => None
      case ref if read.isDefinedAt(ref) => Some(read(ref))
    })

  /** These values or the values of `other`, whose references must differ
    * from these: a site card is a denizen or an edifice. */
  def or[B](other: OptionKind[B]): OptionKind[Either[A, B]] = OptionKind(
    _.fold(option, other.option),
    {
      case ref if read.isDefinedAt(ref) => Left(read(ref))
      case ref if other.read.isDefinedAt(ref) => Right(other.read(ref))
    })

object OptionKind:
  val player: OptionKind[PlayerId] = OptionKind(
    id => DecisionOption.Player(DecisionOptionRef.Player(id)),
    { case DecisionOptionRef.Player(id) => id })
  val site: OptionKind[SiteId] = OptionKind(
    id => DecisionOption.Site(DecisionOptionRef.Site(id)),
    { case DecisionOptionRef.Site(id) => id })
  val denizen: OptionKind[DenizenId] = OptionKind(
    id => DecisionOption.Denizen(DecisionOptionRef.Denizen(id)),
    { case DecisionOptionRef.Denizen(id) => id })
  val relic: OptionKind[RelicId] = OptionKind(
    id => DecisionOption.Relic(DecisionOptionRef.Relic(id)),
    { case DecisionOptionRef.Relic(id) => id })
  val vision: OptionKind[VisionId] = OptionKind(
    id => DecisionOption.Vision(DecisionOptionRef.Vision(id)),
    { case DecisionOptionRef.Vision(id) => id })
  val edifice: OptionKind[EdificeId] = OptionKind(
    id => DecisionOption.Edifice(DecisionOptionRef.Edifice(id)),
    { case DecisionOptionRef.Edifice(id) => id })
  val legacy: OptionKind[LegacyId] = OptionKind(
    id => DecisionOption.Legacy(DecisionOptionRef.Legacy(id)),
    { case DecisionOptionRef.Legacy(id) => id })
  val banner: OptionKind[Banner] = OptionKind(
    banner => DecisionOption.Banner(DecisionOptionRef.Banner(banner)),
    { case DecisionOptionRef.Banner(banner) => banner })
  val deck: OptionKind[CardDeck] = OptionKind(
    deck => DecisionOption.Deck(DecisionOptionRef.Deck(deck)),
    { case DecisionOptionRef.Deck(deck) => deck })
  /** A suit, offered as its favor bank. */
  val favorBank: OptionKind[Suit] = OptionKind(
    suit => DecisionOption.FavorBank(DecisionOptionRef.FavorBank(suit)),
    { case DecisionOptionRef.FavorBank(suit) => suit })
  val discardPile: OptionKind[Region] = OptionKind(
    region => DecisionOption.DiscardPile(DecisionOptionRef.DiscardPile(region)),
    { case DecisionOptionRef.DiscardPile(region) => region })
  val relicSlot: OptionKind[DecisionOptionRef.RelicSlot] = OptionKind(
    DecisionOption.RelicSlot(_), { case slot: DecisionOptionRef.RelicSlot =>
      slot })
  val adviserSlot: OptionKind[DecisionOptionRef.AdviserSlot] = OptionKind(
    DecisionOption.AdviserSlot(_),
    { case slot: DecisionOptionRef.AdviserSlot => slot })
  val siteSlot: OptionKind[DecisionOptionRef.SiteSlot] = OptionKind(
    DecisionOption.SiteSlot(_), { case slot: DecisionOptionRef.SiteSlot =>
      slot })
  val siteRelicSlot: OptionKind[DecisionOptionRef.SiteRelicSlot] = OptionKind(
    DecisionOption.SiteRelicSlot(_),
    { case slot: DecisionOptionRef.SiteRelicSlot => slot })

  /** A closed set of values, each offered as its own button, in the order
    * a decision lists them. */
  def buttons[A](entries: (A, DecisionOptionRef.Button, String)*)
      : OptionKind[A] = OptionKind(
    value => entries.collectFirst {
      case (`value`, button, label) => DecisionOption.Button(button, label)
    }.getOrElse(throw IllegalArgumentException(
      s"$value has no button among ${entries.map(_._2.key).mkString(", ")}")),
    Function.unlift(ref => entries.collectFirst {
      case (value, `ref`, _) => value
    }))

  /** Yes or no, as two buttons. */
  def yesNo(yes: DecisionOptionRef.Button, yesLabel: String,
      no: DecisionOptionRef.Button, noLabel: String): OptionKind[Boolean] =
    buttons((true, yes, yesLabel), (false, no, noLabel))

/** One choose-one decision whose options stand for values of `A`: its id
  * and its [[OptionKind]], in one place. The decision is asked and read
  * through the same value, so the two cannot name different ids or
  * different kinds of answer. A read decodes the answer alone, so it gives
  * the same value whatever state the walker reads it in.
  *
  * Continue (`Decide.Pass`) reads as no answer. An answer the kind cannot
  * read means the decision was asked with options of another kind, a bug in
  * the code rather than a state of the game, so the read throws, naming the
  * decision, and the first test to reach it fails.
  */
final class AskOne[A](val id: String, kind: OptionKind[A]):
  /** The decision offering `choices`, shaped by `query`. */
  def ask(owner: PlayerId, choices: Vector[A])(
      query: Vector[DecisionOption] => DecisionQuery.ChooseOne): Decide =
    Decide(id, owner, query(choices.map(kind.option)))

  /** The value the first answer chose, if the decision was answered. */
  def chosen(answered: Vector[Answered]): Option[A] =
    answered.collectFirst {
      case Answered(`id`, DecisionAnswer.ChooseOneAnswer(ref), _) => ref
    }.flatMap(value)

  /** The value the answer chose, for a reader the walker reaches only once
    * the decision is answered: no answer is a fault in the walk. */
  def required(answered: Vector[Answered]): Either[OathViolation, A] =
    chosen(answered).toRight(AskOne.missing(id))

  /** The value the latest answer chose: a `Repeat` asks once per pass. */
  def latest(answered: Vector[Answered]): Option[A] =
    answered.reverseIterator.collectFirst {
      case Answered(`id`, DecisionAnswer.ChooseOneAnswer(ref), _) => ref
    }.flatMap(value)

  private def value(ref: DecisionOptionRef): Option[A] =
    if ref == Decide.Pass then None else Some(AskOne.read(id, kind, ref))

object AskOne:
  /** The refusal when a reader needs an answer the walk did not record. */
  def missing(decision: String): OathViolation = OathViolation
    .InvalidEventOrder(s"no answer is recorded for $decision")

  private[gameplay] def read[A](decision: String, kind: OptionKind[A],
      ref: DecisionOptionRef): A =
    kind.read.applyOrElse(ref, _ => throw IllegalStateException(
      s"the answer ${ref.kind}:${ref.wireId} to $decision is not of the " +
        "kind the decision offers"))

/** One choose-many decision whose options stand for values of `A`, asked
  * and read as [[AskOne]] is. The chosen values come back in answer order.
  */
final class AskMany[A](val id: String, kind: OptionKind[A]):
  /** The decision offering `choices`, shaped by `query`. */
  def ask(owner: PlayerId, choices: Vector[A])(
      query: Vector[DecisionOption] => DecisionQuery.ChooseMany): Decide =
    Decide(id, owner, query(choices.map(kind.option)))

  /** The values the answer chose, if the decision was answered. */
  def chosen(answered: Vector[Answered]): Option[Vector[A]] =
    answered.collectFirst {
      case Answered(`id`, DecisionAnswer.ChooseManyAnswer(refs), _) => refs
    }.map(_.map(AskOne.read(id, kind, _)))

  /** The values the answer chose, for a reader the walker reaches only once
    * the decision is answered: no answer is a fault in the walk. */
  def required(answered: Vector[Answered]): Either[OathViolation, Vector[A]] =
    chosen(answered).toRight(AskOne.missing(id))
