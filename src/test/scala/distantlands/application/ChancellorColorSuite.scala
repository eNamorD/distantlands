package distantlands.application

import distantlands.gameplay.cards.BrokenPeaksSite
import distantlands.gameplay.powers.wake.TrackerCard
import distantlands.gameplay.roles.RoleChanges
import distantlands.gameplay.setup.FirstGameSetupFixture.catalog
import distantlands.model._
import distantlands.protocol.projection.TrackedPawnProjection
import distantlands.testkit.{RawOperationBatch, Table}
import distantlands.testkit.Table.{p1, p2, p3}
import distantlands.testkit.Unwrap.{accepted, present}

/** The Chancellor is shown in the Chancellor's purple, with the purple
  * pawn, for as long as they hold the role; every other player keeps their
  * lineage colour (product owner's request, 2026-11-27). */
class ChancellorColorSuite extends munit.FunSuite:
  private val presentation = new GamePresentationProjector(catalog)

  private def shownColor(ready: ReadyGame, player: PlayerId): PlayerColor =
    presentation.readyPlayers(ready).find(_.playerId == player.value).get.color

  test("the Chancellor is shown purple; a Citizen and an Exile keep their " +
      "lineage colours"):
    val ready = Table.start.imperial(p1, p2).ready
    assertNotEquals(ready.playerColors(p1), PlayerColor.Purple)
    assertEquals(shownColor(ready, p1), PlayerColor.Purple)
    assertEquals(shownColor(ready, p2), ready.playerColors(p2))
    assertEquals(shownColor(ready, p3), ready.playerColors(p3))

  test("a Tracker on the Chancellor's pawn reads Tracking Purple"):
    val ready = Table.start.imperial(p2).adviser(p1, TrackerCard.id)
      .trackedPawn(p1, p2).ready
    val tracker = presentation.playerBoards(ready, Some(p1))
      .find(_.playerId == p1.value).get.advisers
      .find(_.cardId == TrackerCard.id.value).get
    assertEquals(tracker.tracking, Some(TrackedPawnProjection(p2.value,
      PlayerColor.Purple, "Tracking Purple")))

  test("an Exile who becomes the Chancellor mid-game turns purple"):
    val ready = Table.start.turn(p3, Phase.Act)
      .pawn(p3, at = BrokenPeaksSite).ready
    assertEquals(shownColor(ready, p3), ready.playerColors(p3))
    val kept = present(RoleChanges.keepAll(ready, p3).toOption, "the kept counts")
    val crowned = accepted(RawOperationBatch.executeAll(ready, present(
      RoleChanges.becomeImperial(ready, p3, kept).toOption, "the ops")))
    assertEquals(Imperials.chancellor(crowned), Some(p3))
    assertEquals(shownColor(crowned, p3), PlayerColor.Purple)
