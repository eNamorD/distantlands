package distantlands.gameplay.powers.whenplayed

import distantlands.catalog.{AdviserOnly, Denizen, Locked, PrintedPower}
import distantlands.gameplay.LookupOne
import distantlands.gameplay.powerresolver.PowerCtx
import distantlands.gameplay.powers.PlayerFacts
import distantlands.model._

object FamilyHeirloomCard extends Denizen(DenizenId("133"), "Family Heirloom", Suit.Hearth) with Locked with AdviserOnly:
  val power = PrintedPower(PowerId("denizen.family-heirloom"),
    persistent = false, cost = Cost.free,
    text = "**WHEN PLAYED:** draw a relic. Take it or put it on the " +
      "bottom of the relic deck.")
  val powers: Vector[PrintedPower] = Vector(power)

/** Family Heirloom (card 133), WHEN PLAYED: draw a relic. Take it or put it
  * on the bottom of the relic deck.
  *
  * A relic cannot wait in a temporary hand (`temporaryHands` holds world
  * cards), so the draw puts it facedown in the player's play area, where
  * only they can identify it, and "bottom" buries it again. The three steps
  * sit in a once-guarded `Repeat`: the guard runs only at pass boundaries,
  * so the draw emptying the relic deck cannot make the walker lose the
  * parked decision on resume.
  *
  * One line tells the draw and the choice, "{player} drew {relic} and kept
  * it." or "... and put it on the bottom of the relic deck.", in place of the
  * choice's "Chose" line and the burial's line.
  */
case object FamilyHeirloom extends WhenPlayedPower:
  val cardId: DenizenId = FamilyHeirloomCard.id
  val id: PowerId = FamilyHeirloomCard.power.id
  val decisionId: String = "cardplay.family-heirloom.keep"
  val keep: DecisionOptionRef.Button = DecisionOptionRef.Button("keep")
  val bottom: DecisionOptionRef.Button = DecisionOptionRef.Button("bottom")
  private val notes = NoteSet(id)
  /** A note key is named for the choice it tells. */
  val kept: NoteKey = notes.key(keep.key, Vector(NotePart.Arg(0),
    NotePart.Text(" drew "), NotePart.Arg(1), NotePart.Text(" and kept it.")))
  val returned: NoteKey = notes.key(bottom.key, Vector(NotePart.Arg(0),
    NotePart.Text(" drew "), NotePart.Arg(1),
    NotePart.Text(" and put it on the bottom of the relic deck.")))

  /** Whether the drawn relic is kept: `true` takes it. Take is offered
    * first. */
  private val keeping = LookupOne[Boolean](decisionId, keeps =>
    if keeps then DecisionOption.Button(keep, "Take the relic")
    else
      DecisionOption.Button(bottom, "Put it on the bottom of the relic deck"))
  private val answers: Vector[Boolean] = Vector(true, false)

  private def asked(pending: PendingTree): Boolean =
    pending.answered.exists(_.decisionId == decisionId)

  private def draw(ready: ReadyGame, actor: PlayerId)
      : Either[OathViolation, Vector[CoreOperation]] =
    ready.game.current.commonCards.relicDeck.headOption.toRight(
      OathViolation.RecoverUnavailable("relic deck is empty")).map(relic =>
      Vector(Play(relic, PositionedLocation(Location.Deck(CardDeck.Relic),
        StackPosition.Top), Location.PlayArea(actor), Orientation.FaceDown)))

  private def settle(ready: ReadyGame, actor: PlayerId, pending: PendingTree)
      : Either[OathViolation, Vector[CoreOperation]] =
    keeping.chosen(pending.answered, answers) match
      case Some(false) =>
        for
          held <- PlayerFacts.player(ready, actor)
          drawn <- held.relics.lastOption.toRight(OathViolation.InvalidEventOrder(
            "no drawn relic to put back"))
        yield Vector(Bury(BuryableCard.Relic(drawn.id),
          PositionedLocation(Location.PlayArea(actor))))
      case Some(true) => Right(Vector.empty)
      case None => Left(OathViolation.InvalidEventOrder(
        "no Family Heirloom choice is recorded"))

  override def noteKeys: Vector[NoteKey] = notes.declared
  override def narratedDecisions: Set[String] = Set(decisionId)

  def effect(ctx: PowerCtx): Vector[Operation] =
    val actor = ctx.actor
    Vector(Repeat(
      (ready, pending) => !asked(pending) &&
        ready.game.current.commonCards.relicDeck.nonEmpty,
      Sequence(Vector[Operation](
        BuildOps((ready, _) => draw(ready, actor)),
        keeping.ask(actor, answers)(DecisionQuery.ChooseOne(_,
          heading = Some("Family Heirloom: take the relic you drew, or put it " +
            "on the bottom of the relic deck"))),
        BuildOps((ready, pending) => settle(ready, actor, pending)),
        Note(id, note(_, actor), covers = true)))))

  /** The relic the choice was about: the last one the player held before
    * the step that settled it, as `settle` reads it. */
  private def note(states: NoteStates, actor: PlayerId): Option[LogNote] =
    for
      (before, _) <- states.previous
      held <- PlayerFacts.player(before, actor).toOption
      relic <- held.relics.lastOption
      keeps <- keeping.chosen(states.answered, answers)
      key = if keeps then kept else returned
    yield key(PowerSourceRef.Card(cardId), NoteArg.Player(actor),
      NoteArg.Card(relic.id))
