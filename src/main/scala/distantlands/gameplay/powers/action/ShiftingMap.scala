package distantlands.gameplay.powers.action

import distantlands.catalog.{PrintedPower, Relic}
import distantlands.model._

object ShiftingMapCard extends Relic(RelicId("R17"), "Shifting Map", value = 15, defense = 1):
  val power = PrintedPower(PowerId("relic.shifting-map"),
    persistent = false, cost = Cost(secret = 1),
    text = "**ACTION:** Gain 1 Supply.")
  val powers: Vector[PrintedPower] = Vector(power)

/** Shifting Map (relic R17), ACTION: place 1 secret on this relic, then gain
  * 1 Supply.
  */
case object ShiftingMap extends GainsSupply(ShiftingMapCard.power, supply = 1)
