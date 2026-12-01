package distantlands.gameplay.powers.action

import distantlands.catalog.{PrintedPower, Relic}
import distantlands.model._

object DemonTailCard extends Relic(RelicId("R46"), "Demon Tail", value = 69, defense = 1):
  val power = PrintedPower(PowerId("relic.demon-tail"),
    persistent = false, cost = Cost(favorBurnt = 3),
    text = "**ACTION:** Gain 2 Supply.")
  val powers: Vector[PrintedPower] = Vector(power)

/** Demon Tail (relic R46), ACTION: burn 3 favor, then gain 2 Supply. */
case object DemonTail extends GainsSupply(DemonTailCard.power, supply = 2)
