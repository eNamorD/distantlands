package distantlands.gameplay.powers.action

import distantlands.catalog.{Denizen, PrintedPower, SiteOnly}
import distantlands.model._

object WaysideInnCard extends Denizen(DenizenId("47"), "Wayside Inn", Suit.Hearth) with SiteOnly:
  val power = PrintedPower(PowerId("denizen.wayside-inn"),
    persistent = false, cost = Cost(favor = 1),
    text = "**ACTION:** Gain 2 Supply.")
  val powers: Vector[PrintedPower] = Vector(power)

/** Wayside Inn (card 47), ACTION: place 1 favor on this card, then gain
  * 2 Supply.
  */
case object WaysideInn extends GainsSupply(WaysideInnCard.power, supply = 2)
