package distantlands.gameplay.powers.action

import distantlands.catalog.{AdviserOnly, Denizen, PrintedPower}
import distantlands.model._

object TutorCard extends Denizen(DenizenId("69"), "Tutor", Suit.Arcane) with AdviserOnly:
  val power = PrintedPower(PowerId("denizen.tutor"),
    persistent = false, cost = Cost(favor = 1, secret = 1),
    text = "**ACTION:** Gain [secret]")
  val powers: Vector[PrintedPower] = Vector(power)

/** Tutor (card 69, adviser-only), ACTION: place 1 favor and 1 secret on this
  * card, then gain 1 secret, as Elders does.
  */
case object Tutor extends GainsSecret(TutorCard.power)
