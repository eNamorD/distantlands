package distantlands.frontend

import distantlands.model.PlayerColor

/** Builders for the projected game a render suite draws. */
private[frontend] object TestProjections:
  /** The red and blue Exiles most suites seat, each id its colour. */
  val redExile: GamePlayer = GamePlayer("red", "Red", "Exile", PlayerColor.Red)
  val blueExile: GamePlayer =
    GamePlayer("blue", "Blue", "Exile", PlayerColor.Blue)

  /** A game at `phase` in which `activePlayer` is to act, with no pawns and
    * not completed. Every list is empty unless the call names it; a test
    * that needs anything more sets it with `copy`.
    */
  def actingProjection(gameId: String = "game", nextSequence: Long = 1L,
      phase: String = "act", activePlayer: Option[String] = Some("red"),
      players: Vector[GamePlayer] = Vector.empty,
      world: Vector[GameRegion] = Vector.empty,
      ready: Boolean = true): GameProjection =
    GameProjection(gameId, nextSequence, phase, activePlayer,
      players = players, world = world, pawnLocations = Vector.empty,
      ready = ready, completed = false)
