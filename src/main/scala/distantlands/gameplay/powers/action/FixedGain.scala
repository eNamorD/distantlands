package distantlands.gameplay.powers.action

import distantlands.catalog.{ExecutableCatalog, PrintedPower}
import distantlands.gameplay.NoteSupport
import distantlands.model._

/** An ACTION whose whole effect is one fixed gain, restated in its own line
  * ("{player} gained {amount}."). [[GainsSecret]] and [[GainsSupply]] are
  * the two gains the cards print.
  */
abstract class FixedGain(power: PrintedPower, gain: PlayerId => Operation,
    unit: NoteUnit, read: (NoteSupport.Step, PlayerId) => Int,
    covers: Boolean) extends PaidAction(power):
  private val notes = NoteSet(id)
  val gained: NoteKey = NoteSupport.gainedKey(notes, NoteKey.Used)
  override def noteKeys: Vector[NoteKey] = notes.declared

  def build(catalog: ExecutableCatalog, ready: ReadyGame, player: PlayerId,
      source: DecisionOptionRef)
      : Either[OathViolation, Operation] = Right(Sequence(Vector(
    gain(player),
    Note(id, NoteSupport.gainNote(gained, source, player, unit, read),
      covers = covers))))

/** Gains 1 secret from the shared bank, which holds an unlimited supply.
  * Its line restates the gain in place of the generic Gain line. */
abstract class GainsSecret(power: PrintedPower) extends FixedGain(power,
  Gain.Secrets(_, 1), NoteUnit.Secret, NoteSupport.secrets, covers = true)

/** Gains `supply` Supply, up to the track's maximum. Its line reads the
  * Supply the track allowed. */
abstract class GainsSupply(power: PrintedPower, supply: Int)
    extends FixedGain(power, GainSupply(_, supply), NoteUnit.Supply,
      NoteSupport.supply, covers = false)
