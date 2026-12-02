package distantlands.gameplay.powers.banner

import distantlands.gameplay.actions.BannerRules
import distantlands.model._

/** The banners as a card power sees them for the player using it (catalog
  * batch 8, slice 9). Only card powers read it. Challenge, scoring, the
  * Oathkeeper goal and every other rule read `BannerRules`.
  */
object CardPowerBanners:
  /** Whether `player` holds the Darkest Secret, as a card power they use
    * asks it: they hold the banner, or the Yew Staff, the one power that
    * overrides it, says they act as if they do. */
  def holdsDarkestSecret(ready: ReadyGame, player: PlayerId): Boolean =
    BannerRules.holder(ready.game.current, Banner.DarkestSecret)
      .contains(player) ||
      YewStaff.actsAsDarkestSecretHolder(ready, player)
