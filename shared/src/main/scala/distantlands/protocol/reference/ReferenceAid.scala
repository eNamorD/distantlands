package distantlands.protocol.reference

/** What a `?` beside an action or a role gives (player aid design, "The
  * `?` buttons"): `text`, the card markup its hover note shows; `anchor`,
  * where the Reference panel opens when it is clicked; and `source`, the
  * entry or section whose text the note quotes. */
final case class ReferenceAid(text: String, anchor: String, source: String)

object ReferenceAid:
  /** What the card's "(See next page.)" becomes in a hover note. */
  val FullRules = "Click ? for the full rules."

  private def quoted(anchor: String): String =
    ReferenceText.body(anchor).getOrElse(
      throw new IllegalStateException(s"no reference text at $anchor"))

  /** An entry's whole text, opening at the entry. */
  private def whole(anchor: String): ReferenceAid =
    ReferenceAid(quoted(anchor), anchor, anchor)

  /** An action whose full rules are a section of their own: its entry's
    * text and the pointer to the rest, opening at the section. */
  private def pointing(entry: String, section: String): ReferenceAid =
    ReferenceAid(s"${quoted(entry)} $FullRules", section, entry)

  /** One clause of the Minor actions paragraph, opening at the section,
    * whose paragraph holds them all. */
  private def minor(clause: String): ReferenceAid =
    ReferenceAid(clause, "minor-actions", "minor-actions")

  /** The aid for each Act menu option id (the `ActOffers` button key) that
    * has one: every major and minor action except Place on banner, a power
    * printed on the banner itself. Both Trade buttons give the one Trade
    * entry. */
  val actions: Map[String, ReferenceAid] = Map(
    "search" -> whole("action-search"),
    "travel" -> whole("action-travel"),
    "campaign" -> pointing("action-campaign", "campaign"),
    "muster" -> whole("action-muster"),
    "trade.favor" -> whole("action-trade"),
    "trade.secret" -> whole("action-trade"),
    "forge" -> whole("action-forge"),
    "recover" -> pointing("action-recover", "recover"),
    "challenge" -> pointing("action-challenge", "challenge"),
    "explore" -> whole("action-explore"),
    "play-facedown-adviser" ->
      minor("**Play** or discard facedown adviser."),
    "peek-site-relics" -> minor("**Peek** at relics at your site."),
    "reveal-owned-relic" -> minor("**Reveal** relics you have."),
    "move-warbands" -> minor("**Move** warbands between your board and " +
      "your site if you rule it."),
    "negotiation" -> minor("**Negotiate** with pawns at your site to " +
      "exchange favor and relics."),
    "transfer-warbands" -> whole("warband-transfers"),
    "self-exile" -> whole("self-exile"))

  /** The `?` beside a Citizen's or the Chancellor's role. */
  val citizenship: ReferenceAid = ReferenceAid(
    "Laws and Restrictions of Citizenship", "citizenship", "citizenship")
