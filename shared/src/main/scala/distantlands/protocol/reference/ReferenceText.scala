package distantlands.protocol.reference

/** A row's leading mark in the Reference panel: a token's glyph, or a
  * card restriction's banner ("site", "adviser" or "locked"). */
enum ReferenceMark:
  case Glyph(token: String)
  case Restriction(kind: String)

/** One block of a reference section. Every text is in the catalog's
  * markup: `[token]` glyphs, `**bold**` and `_italic_`. */
enum ReferenceBlock:
  /** A named entry, such as an action or a site; `cost` is the card's
    * generic cost line, and `foundation` names the Foundation I face the
    * entry belongs to, when only one does. */
  case Entry(anchor: String, name: String, cost: Option[String],
      paragraphs: Vector[String], foundation: Option[String] = None)
  case Paragraph(text: String)
  case Subheading(anchor: String, text: String)
  case Table(head: Vector[String], rows: Vector[Vector[String]])
  case Marked(mark: ReferenceMark, text: String)

final case class ReferenceSection(anchor: String, heading: String,
    cost: Option[String], blocks: Vector[ReferenceBlock])

/** The printed reference (player aid design, "Sources"): the four faces of
  * the reference cards, Explore from the Wide Horizons setup card, and the
  * Citizen board's Laws and Restrictions of Citizenship. The wording is the
  * printed wording, with three exceptions: "(See next page.)" is left out,
  * since the section it points to follows in the same panel; Explore says
  * "on the Imperial Maps foundation" where the card says "on the back of
  * this card"; and Explore's rulebook pointer is set in italics, as the
  * reference cards set theirs. */
object ReferenceText:
  import ReferenceBlock.*

  /** The Foundation I face that adds Explore. */
  val WideHorizons = "Wide Horizons"

  private def action(name: String, cost: String, paragraphs: String*)
      : Entry =
    Entry(s"action-${name.toLowerCase}", name, Some(cost), paragraphs.toVector)

  private def site(name: String, text: String): Entry =
    Entry(s"site-${name.toLowerCase.replace(' ', '-')}", name, None,
      Vector(text))

  private def law(anchor: String, name: String, text: String): Entry =
    Entry(anchor, name, None, Vector(text))

  // Source: reference-cards.pdf, Action Reference; Explore from the
  // Foundation I: Wide Horizons card in setup-cards.pdf.
  private val majorActions = ReferenceSection("major-actions",
    "Major actions", None, Vector(
      action("Search", "2–4 Supply",
        "Draw 3 cards from deck or region's discard. Play 1 to advisers, " +
          "or play 1 to your site and gain [favor] from matching bank. " +
          "Discard the rest."),
      action("Travel", "? Supply",
        "Move your pawn to a different site. Supply cost is shown on your " +
          "pawn's region."),
      action("Campaign", "2 Supply",
        "Conquest against sites, or raid an enemy pawn at your site along " +
          "with their relics and banners."),
      action("Muster", "1 Supply",
        "Place [favor] on an empty denizen at your site. Gain 1 warband " +
          "+ 1 per matching adviser."),
      action("Trade", "1 Supply",
        "Place [secret] on an empty denizen at your site. Gain [favor] + " +
          "[favor] per matching adviser.",
        "**or**",
        "Burn [favor-burnt] and place [favor] on an empty denizen at your " +
          "site. Gain [secret] per matching adviser."),
      action("Forge", "1 Supply",
        "If you rule your site, place the [favor]/[secret] its Forge " +
          "shows on 3 empty denizens there to draw a relic."),
      action("Recover", "1+ Supply",
        "Try to take a relic from your site by rolling [defense-die]."),
      action("Challenge", "1 Supply",
        "Take a banner by placing more [favor]/[secret] on it than it had. " +
          "If an enemy holds it, your pawn must be at their pawn's site."),
      action("Explore", "1 Supply",
        "In this game, players can spend 1 Supply to **Explore** if their " +
          "pawn is at the Hintermost site card _(rulebook page 9)_.",
        "Explore works like a Recover action with a **difficulty of 4**.",
        "If you succeed, place a site on the next Hinterward slot, " +
          "populate it as described on the Imperial Maps foundation, and then " +
          "place your pawn on the site.")
        .copy(foundation = Some(WideHorizons))))

  // Source: reference-cards.pdf, Campaign Summary.
  private val campaign = ReferenceSection("campaign", "Campaign summary",
    None, Vector(
      Table(Vector("Type", "Defense force", "Targets / Defense dice"),
        Vector(
          Vector("Conquest", "Targeted sites", "? [defense-die] **Sites**"),
          Vector("Raid", "Defender's board",
            "2 [defense-die] + ? [defense-die] **Relics, Banners**"))),
      Paragraph("**Defeat Kills:** Kill half of the defeated warband " +
        "force, rounding down _(to kill less)_. Return the rest to the " +
        "defeated player's board."),
      Paragraph("**Raid Victory:** Discard all of the defender's facedown " +
        "advisers _(including Visions)_ and facedown relics. Burn half " +
        "their favor [favor-burnt], rounding down _(to burn less)_. The " +
        "attacker places the defender's pawn on a different site."),
      Paragraph("**Empire Rules:** Citizens rule Imperial sites on their " +
        "turn. Chancellor defends Imperial sites. Imperials may use other " +
        "Imperials' battle plans with consent, and the Chancellor gives " +
        "consent for those at Imperial sites. Imperials may campaign " +
        "against each other.")))

  // Source: reference-cards.pdf, Recover.
  private val recover = ReferenceSection("recover", "Recover", None, Vector(
    Paragraph("Roll 2 [defense-die]. If you roll [shield] equal to or " +
      "greater than your site's Recover difficulty, peek at its relics and " +
      "take one."),
    Paragraph("After seeing the roll, you may spend 1 Supply again to roll " +
      "+2 [defense-die] and add them to your total. You may repeat this as " +
      "much as you want, as long as you spend Supply.")))

  // Source: reference-cards.pdf, Challenge.
  private val challenge = ReferenceSection("challenge", "Challenge", None,
    Vector(
      Paragraph("Take a banner you don't hold. If a player holds it, your " +
        "pawn must be at the same site as their pawn."),
      Paragraph("Adjust the banner's [favor]/[secret] following the left " +
        "ribbon from top to bottom _(rulebook page 32)_. “Half” rounds " +
        "down _(to lose or burn less)_."),
      Paragraph("You **must** place more [favor]/[secret] on it than it " +
        "had before!")))

  // Source: reference-cards.pdf, Minor Actions.
  private val minorActions = ReferenceSection("minor-actions",
    "Minor actions", Some("0 Supply"), Vector(
      Paragraph("**Play** or discard facedown adviser. Use **Action** on " +
        "card. **Peek** at relics at your site. **Reveal** relics you " +
        "have. **Move** warbands between your board and your site if you " +
        "rule it. **Negotiate** with pawns at your site to exchange favor " +
        "and relics.")))

  // Source: reference-cards.pdf, Card Reference.
  private val cards = ReferenceSection("cards", "Cards", None, Vector(
    Subheading("card-restrictions", "Card restrictions"),
    Paragraph("These apply only when cards are faceup."),
    Marked(ReferenceMark.Restriction("site"),
      "This card can only be played to your **site**."),
    Marked(ReferenceMark.Restriction("adviser"),
      "This card can only be played to your **advisers**."),
    Marked(ReferenceMark.Restriction("locked"),
      "This card cannot be discarded. _But it can be buried!_"),
    Subheading("card-powers", "Card powers"),
    Paragraph("**To use a power, you must have access to the card.** You " +
      "can access faceup cards you rule and ones at your site _(except " +
      "for battle plans)_. You rule cards in your play area _(such as your " +
      "advisers)_ and at sites you rule."),
    Paragraph("Card powers often have **costs** on their braid:"),
    Marked(ReferenceMark.Glyph("favor"), "Place 1 favor on this card."),
    Marked(ReferenceMark.Glyph("secret"),
      "Place 1 faceup secret on this card."),
    Marked(ReferenceMark.Glyph("favor-burnt"),
      "Place 1 favor in the shared bank. _Not a favor bank!_"),
    Marked(ReferenceMark.Glyph("secret-burnt"),
      "Place 1 faceup secret in the shared bank."),
    Paragraph("You can only place [favor]/[secret] onto cards with no " +
      "[favor]/[secret] on them _(except when using battle plans in " +
      "campaigns)_.")))

  // Source: reference-cards.pdf, Site Reference.
  private val sites = ReferenceSection("sites", "Sites", None, Vector(
    site("Plains", "This site has no power."),
    site("Coast", "Traveling from here to a Coast/Island costs only 1 " +
      "Supply and ignores other Travel modifiers."),
    site("Island", "This site is a Coast. Also, traveling to here costs " +
      "+2 Supply unless you're traveling from a Coast."),
    site("River", "**Wake:** You may place your pawn on another River. " +
      "_This is not a Travel action._"),
    site("Mountain", "Traveling to this site costs +1 Supply."),
    site("Pass", "If your pawn is outside this region, you **cannot** " +
      "travel to other sites in this region or target other sites in this " +
      "region during campaigns. **Ignore this power if you rule the " +
      "Pass.**"),
    site("Enduring", "Cards are not discarded from this site in the " +
      "Chronicle Phase during the Shape Empire step."),
    site("Homeland", "When playing a card to this site matching its " +
      "Homeland suit, you may discard a card here first."),
    site("Dual Powers", "Sites can have multiple powers.")))

  // Source: the Citizen side of the player boards, "Laws and Restrictions
  // of Citizenship".
  private val citizenship = ReferenceSection("citizenship",
    "Laws and Restrictions of Citizenship", None, Vector(
      law("seal-of-the-empire", "Seal of the Empire",
        "You rule Imperial sites on your turn."),
      law("chancellors-eye", "Chancellor's Eye",
        "You need the Chancellor's consent to take warbands from sites."),
      law("warband-transfers", "Warband Transfers",
        "As a minor action, you may give or receive Imperial warbands from " +
          "Imperials at your site who consent."),
      law("imperial-tactics", "Imperial Tactics",
        "You may use battle plans in Imperials' play areas with their " +
          "consent. You may use battle plans at Imperial sites with the " +
          "Chancellor's consent. Any Imperials may pay their costs and " +
          "meet their requirements."),
      law("imperial-infighting", "Imperial Infighting",
        "You may campaign against other Imperials."),
      law("self-exile", "Self-Exile",
        "As a minor action, you may give [favor] to the Chancellor equal " +
          "to your warbands on here (min 3): replace them with warbands of " +
          "your color, flip your board, refresh Supply to full, and end " +
          "your Act Phase.")))

  val sections: Vector[ReferenceSection] = Vector(majorActions, campaign,
    recover, challenge, minorActions, cards, sites, citizenship)

  /** Every anchor: each section's, then its entries' and subheadings'. */
  def anchors: Vector[String] = sections.flatMap(section =>
    section.anchor +: section.blocks.collect {
      case entry: Entry => entry.anchor
      case sub: Subheading => sub.anchor
    })

  /** Every piece of markup in the reference, for checks over all of it. */
  def texts: Vector[String] = sections.flatMap(section =>
    section.heading +: (section.cost.toVector ++ section.blocks.flatMap {
      case entry: Entry => entry.name +: (entry.cost.toVector ++
        entry.paragraphs)
      case Paragraph(text) => Vector(text)
      case Subheading(_, text) => Vector(text)
      case Table(head, rows) => head ++ rows.flatten
      case Marked(_, text) => Vector(text)
    }))

  /** The text at `anchor` as one line: an entry's paragraphs, or a
    * section's own paragraphs, joined by a space. A `?`'s note quotes it
    * (player aid design, "The `?` buttons"). */
  def body(anchor: String): Option[String] =
    sections.iterator.flatMap(section =>
      if section.anchor == anchor then
        Some(section.blocks.collect { case Paragraph(text) => text })
      else section.blocks.collectFirst {
        case entry: Entry if entry.anchor == anchor => entry.paragraphs
      }).nextOption().map(_.mkString(" "))
