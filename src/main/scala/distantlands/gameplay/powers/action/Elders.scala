package distantlands.gameplay.powers.action

import distantlands.catalog.{Denizen, PrintedPower}
import distantlands.model._

object EldersCard extends Denizen(DenizenId("26"), "Elders", Suit.Nomad):
  val power = PrintedPower(PowerId("denizen.elders"),
    persistent = false, cost = Cost(favor = 2),
    text = "**ACTION:** Gain [secret].")
  val powers: Vector[PrintedPower] = Vector(power)

/** Elders (card 26), ACTION: place 2 favor on this card, then gain 1
  * secret.
  */
case object Elders extends GainsSecret(EldersCard.power)
