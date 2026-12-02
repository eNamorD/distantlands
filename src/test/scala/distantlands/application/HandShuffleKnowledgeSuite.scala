package distantlands.application

import distantlands.gameplay.operations.OperationExecutor
import distantlands.gameplay.powers.action.FaeMerchantCard
import distantlands.gameplay.powers.campaign.WrestlersCard
import distantlands.gameplay.setup.FirstGameSetupFixture.catalog
import distantlands.model._
import distantlands.testkit.Table

/** A temporary hand can be shuffled. Once it holds two or more cards with the
  * same back, a player watching from outside cannot tell those cards apart,
  * so everyone but the holder forgets them. A card alone with its back (a
  * single draw, or the one Vision beside Denizens) still reads as itself. */
class HandShuffleKnowledgeSuite extends munit.FunSuite:
  private val executor = new OperationExecutor
  private val presentation = new GamePresentationProjector(catalog)
  private val (watcher, searcher) = (Table.p2, Table.p3)
  private val wrestlers = WrestlersCard.id
  private val merchant = FaeMerchantCard.id
  private val vision = VisionId("vision:vision-of-faith")
  private val cradle = Location.RegionalDiscard(Region.Cradle)
  private val hand = Location.Hand(searcher)

  private def executed(ready: ReadyGame, op: CoreOperation)(
      using munit.Location): ReadyGame =
    executor.execute(ready, op).fold(error => fail(s"$op: $error"), identity)

  /** The Cradle discard pile holding `cards`, the last named on top, with the
    * watcher having peeked each of `peeked` there. */
  private def cradleWith(cards: Vector[WorldCardId],
      peeked: Vector[WorldCardId])(using munit.Location): ReadyGame =
    peeked.map(card => Peek(watcher, card, cradle))
      .foldLeft(Table.start.discarded(Region.Cradle, cards*).ready)(executed)

  /** The searcher draws `cards`, top first, from the Cradle discard pile. */
  private def drawn(ready: ReadyGame, cards: WorldCardId*)(
      using munit.Location): ReadyGame =
    executed(ready, Draw(searcher, cards.toVector, cradle, hand))

  private def knows(ready: ReadyGame, player: PlayerId, id: CardId) =
    presentation.identifiesAt(ready, Some(player), id)

  /** Whether `player` keeps a record of `id`. A hand is named to its holder
    * alone, so a record of a hand card shows once the card leaves it. */
  private def remembers(ready: ReadyGame, player: PlayerId, id: WorldCardId) =
    ready.knowledge.advisers.getOrElse(player, Vector.empty).contains(id)

  test("two Denizens drawn together are forgotten by the watcher"):
    val ready = drawn(cradleWith(Vector(merchant, wrestlers),
      Vector(wrestlers)), wrestlers, merchant)
    assert(!remembers(ready, watcher, wrestlers))
    Vector[CardId](wrestlers, merchant).foreach(card =>
      assert(knows(ready, searcher, card), card))

  test("the shuffled cards discarded again show their backs to the watcher"):
    val ready = drawn(cradleWith(Vector(merchant, wrestlers),
      Vector(wrestlers)), wrestlers, merchant)
    val discarded = Vector(wrestlers, merchant).foldLeft(ready)((state, card) =>
      executed(state, Move(Piece.Card(card), PositionedLocation(hand),
        PositionedLocation(cradle, StackPosition.Top))))
    assert(!knows(discarded, watcher, wrestlers))
    assert(knows(discarded, searcher, wrestlers))
    val names = presentation.readyWorld(discarded, Some(watcher))
      .find(_.regionId == "cradle").getOrElse(fail("no cradle"))
      .discardCards.map(_.name)
    assert(!names.contains("Wrestlers"), names)

  test("a single card drawn stays known, and is named again once discarded"):
    val ready = drawn(cradleWith(Vector(merchant, wrestlers),
      Vector(wrestlers)), wrestlers)
    assert(remembers(ready, watcher, wrestlers))
    val discarded = executed(ready, Move(Piece.Card(wrestlers),
      PositionedLocation(hand), PositionedLocation(cradle, StackPosition.Top)))
    assert(knows(discarded, watcher, wrestlers))

  test("a Denizen drawn with a Vision stays known: their backs differ"):
    val ready = drawn(cradleWith(Vector(vision, wrestlers),
      Vector(wrestlers, vision)), wrestlers, vision)
    assert(remembers(ready, watcher, wrestlers))
    assert(remembers(ready, watcher, vision))

  test("two Denizens and a Vision: the Denizens are forgotten, the Vision is not"):
    val ready = drawn(cradleWith(Vector(vision, merchant, wrestlers),
      Vector(wrestlers, vision)), wrestlers, merchant, vision)
    assert(!remembers(ready, watcher, wrestlers))
    assert(remembers(ready, watcher, vision))

  /** Painted Trumpet draws each card in a Draw of its own; the hand counts,
    * not the draw. */
  test("a second Denizen drawn on its own makes the first one forgotten"):
    val first = drawn(cradleWith(Vector(merchant, wrestlers),
      Vector(wrestlers)), wrestlers)
    assert(remembers(first, watcher, wrestlers))
    val second = drawn(first, merchant)
    assert(!remembers(second, watcher, wrestlers))
