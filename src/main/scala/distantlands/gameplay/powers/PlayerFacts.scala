package distantlands.gameplay.powers

import distantlands.model._

/** Reads about the acting player that several powers need. */
object PlayerFacts:
  def player(ready: ReadyGame, actor: PlayerId)
      : Either[OathViolation, PlayerState] =
    ready.game.current.player(actor).toRight(
      OathViolation.WrongPlayer(ready.game.current.turn.activePlayer, actor))

  /** The kind of warband the player's own warbands are. */
  def forceKind(ready: ReadyGame, actor: PlayerId)
      : Either[OathViolation, ForceKind] =
    player(ready, actor).flatMap(state => PlayerForceKind.of(ready, state)
      .toRight(OathViolation.UnsupportedEconomyState(
        s"no warband kind for lineage ${state.lineage.value}")))

  /** The first seated player whose warbands are of `kind`: an Exile kind's
    * one owner, and none for bandits. */
  def ownerOf(ready: ReadyGame, kind: ForceKind): Option[PlayerId] =
    ready.game.current.players.find(state =>
      PlayerForceKind.of(ready, state).contains(kind)).map(_.player)

  /** The warbands of `kind` on player boards. */
  def onBoards(ready: ReadyGame, kind: ForceKind): Int =
    ready.game.current.players
      .filter(state => PlayerForceKind.of(ready, state).contains(kind))
      .map(_.board.warbands).sum

  /** The warbands of `kind` standing at sites. */
  def atSites(ready: ReadyGame, kind: ForceKind): Int =
    ready.game.current.map.sites.values.map(_.forces.count(kind)).sum

  /** The warbands of `kind` left in their bank: the printed supply less
    * those on boards, at sites and on cards (Obsidian Cage). The one count Rest's Supply band and the
    * table's Supply overlay are both read from. */
  def banked(ready: ReadyGame, kind: ForceKind): Int =
    math.max(0, ready.banks.warbandSupply.getOrElse(kind, 0) -
      onBoards(ready, kind) - atSites(ready, kind) -
      ready.game.current.warbandsOnCardsOf(kind))
