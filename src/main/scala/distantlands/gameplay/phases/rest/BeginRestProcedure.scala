package distantlands.gameplay.phases.rest

import distantlands.gameplay.walker.ProcedureStart
import distantlands.catalog.ExecutableCatalog
import distantlands.model.OathViolation._
import distantlands.model._

/** Begin Rest: the supported-state gate, then the way into Rest every
  * procedure takes (`RestEntry`): the phase change and the `RestStart`
  * window, nothing else.
  *
  * Cleanup waits for Finish Rest so REST powers can be used in between.
  */
object BeginRestProcedure:
  def validateSupportedState(ready: ReadyGame): Either[OathViolation, Unit] =
    val missing = ready.game.current.players
      .flatMap(PlayerForceKind.of(ready, _)).distinct
      .filterNot(ready.banks.warbandSupply.contains)
    if missing.nonEmpty then Left(UnsupportedRestState(
      s"no bounded warband supply for ${missing.mkString(", ")}"))
    else Right(())

  /** Nothing here asks a question, so it finishes in the command that
    * starts it; resume never reaches this.
    */
  def build(catalog: ExecutableCatalog, ready: ReadyGame, player: PlayerId,
      args: Vector[DecisionOptionRef]): Either[OathViolation, Operation] = for
    _ <- ProcedureStart.noSelection("Begin Rest", args)
    _ <- validateSupportedState(ready)
  yield Sequence(RestEntry.steps())
