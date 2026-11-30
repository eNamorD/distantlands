package distantlands.gameplay.powers.whenplayed

import distantlands.catalog.{AdviserOnly, Denizen, ExecutableCatalog,
  PrintedPower}
import distantlands.gameplay.EffectiveSuit
import distantlands.gameplay.powerresolver.PowerCtx
import distantlands.gameplay.powers.AskOne
import distantlands.model._

object TwinBrotherCard extends Denizen(DenizenId("170"), "Twin Brother", Suit.Nomad) with AdviserOnly:
  val power = PrintedPower(PowerId("denizen.twin-brother"),
    persistent = false, cost = Cost.free,
    text = "**WHEN PLAYED:** you may swap this card with a faceup " +
      "[suit-nomad] adviser of another player.")
  val powers: Vector[PrintedPower] = Vector(power)

/** Twin Brother (card 170, adviser-only), WHEN PLAYED: you may swap this
  * card with a faceup nomad adviser of another player.
  *
  * It fires only when played faceup, and card play places the card before
  * the hook, so it is the actor's faceup adviser when this runs. The
  * candidates are every other player's faceup nomad denizen advisers, read
  * live. With none, nothing is asked. Otherwise the actor picks one or keeps
  * Twin Brother. The swap is a required batch, so the walker's search hides a
  * candidate whose swap a restriction refuses (a locked adviser). The `Swap` exchanges the two cards
  * between the play areas. Each keeps its orientation and the tokens on it,
  * so both stay faceup and carry their favor and secrets.
  *
  * The effect is one `Branch`, so the node count this power adds to the
  * card-played window never depends on live state. Nothing between the
  * question and the swap changes the candidates, so the `Branch` selects the
  * same children on resume.
  *
  */
case object TwinBrother extends WhenPlayedPower:
  val id: PowerId = TwinBrotherCard.power.id
  val decisionId: String = "cardplay.twin-brother.swap"
  val keep: DecisionOptionRef.Button = DecisionOptionRef.Button("keep")
  private val notes = NoteSet(id)
  override def noteKeys: Vector[NoteKey] = notes.declared
  /** "{Red} swapped it for {Blue}'s {card}." */
  val swapped: NoteKey = notes.key("swapped", Vector(NotePart.Arg(0),
    NotePart.Text(" swapped it for "), NotePart.Arg(1), NotePart.Text("'s "),
    NotePart.Arg(2), NotePart.Text(".")))

  private final case class Candidate(owner: PlayerId, card: DenizenId)

  /** The adviser to swap with, or `None` to keep Twin Brother. */
  private val swapping = AskOne[Option[Candidate]](decisionId, {
    case Some(candidate) =>
      DecisionOption.Denizen(DecisionOptionRef.Denizen(candidate.card))
    case None => DecisionOption.Button(keep, "Keep Twin Brother")
  })

  val cardId: DenizenId = TwinBrotherCard.id

  override def narratedDecisions: Set[String] = Set(decisionId)

  def effect(ctx: PowerCtx): Vector[Operation] =
    val actor = ctx.actor
    Vector(Branch((live, _) =>
      val found = candidates(ctx.catalog, live, actor)
      if found.isEmpty then Vector.empty
      else
        val choices = found.map(Some(_)) :+ None
        def chosen(answered: Vector[Answered]): Option[Option[Candidate]] =
          swapping.chosen(answered, choices)
        Vector(
          swapping.ask(actor, choices)(DecisionQuery.ChooseOne(_,
            heading = Some("Twin Brother: swap it for another player's " +
              "faceup nomad adviser?"))),
          BuildOps((_, pending) => swap(actor, chosen(pending.answered)),
            required = true),
          Note(id, states =>
            swappedNote(actor, chosen(states.answered).flatten)(states)))))

  private def candidates(catalog: ExecutableCatalog,
      ready: ReadyGame, actor: PlayerId): Vector[Candidate] =
    for
      held <- ready.game.current.players if held.player != actor
      card <- held.advisers.collect {
        case DenizenState(id, Orientation.FaceUp, _) => id }
      if EffectiveSuit.of(catalog, ready, card).contains(Suit.Nomad)
    yield Candidate(held.player, card)

  /** The swap with the chosen adviser, nothing when Twin Brother is kept.
    * Nothing has changed since the question, so the adviser is where it
    * was offered. */
  private def swap(actor: PlayerId, chosen: Option[Option[Candidate]])
      : Either[OathViolation, Vector[CoreOperation]] = chosen match
    case Some(None) => Right(Vector.empty)
    case Some(Some(target)) => Right(Vector(Swap(cardId,
      PositionedLocation(Location.PlayArea(actor)), target.card,
      PositionedLocation(Location.PlayArea(target.owner)))))
    case None => Left(OathViolation.InvalidEventOrder(
      "no Twin Brother choice is recorded"))

  /** Written only when the actor now holds the chosen card. */
  private def swappedNote(actor: PlayerId, chosen: Option[Candidate])(
      states: NoteStates): Option[LogNote] = for
    target <- chosen.map(_.card)
    (before, after) <- states.previous
    owner <- before.game.current.players
      .find(_.advisers.exists(_.id == target)).map(_.player)
    if after.game.current.player(actor)
      .exists(_.advisers.exists(_.id == target))
  yield swapped(PowerSourceRef.Card(cardId), NoteArg.Player(actor),
    NoteArg.Player(owner), NoteArg.Card(target))
