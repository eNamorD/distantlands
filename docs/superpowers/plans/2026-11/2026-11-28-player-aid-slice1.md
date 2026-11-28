# Player Aid, Slice 1: The Reference Panel Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Every player can press **Reference**, beside Settings in the
Players pane header, and read the whole of the printed reference cards, the
Wide Horizons Explore action and the Citizen board's Laws and Restrictions
of Citizenship in a non-modal panel, with a jump list to each section.

**Architecture:** The reference is a static table, `ReferenceText`, in the
`shared` module (`distantlands.protocol.reference`), so the engine's tests
can reach it in slice 2. Its text uses the catalog's existing markup
(`[favor]`, `**bold**`, `_italic_`), so the frontend draws it through
`RulesTextRenderer` as it draws card text. `ReferencePanel` renders the
table once into a fixed `aside` built as `SettingsDialog` is, and opens at
an optional anchor. `GameTableShell` puts its toggle in the header and keeps
Reference, Settings and Dev tools mutually exclusive.

**Tech Stack:** Scala 3, Scala.js, munit, jsdom, CSS, `./sbtw` (the sbt
wrapper), compiler flags including `-Werror`.

**Spec:** [Player Aid](../../specs/2026-11/2026-11-28-player-aid-design.md).
This plan builds its slice 1 ("Reference"). Read the spec in full before
starting. Questions this plan raises are settled in a new
`docs/superpowers/specs/2026-11/2026-11-28-player-aid-implementation-rulings.md`
(create it on the first ruling, numbered R1, R2, ..., as
`2026-11-18-chronicle-details-implementation-rulings.md` is).

## Readings of the spec folded in

- **Markup, not a new token type.** The spec says text is "a sequence of
  tokens: words, emphasis, and glyphs". The catalog's markup already is
  exactly that, and `RulesTextRenderer` already draws it with spoken names,
  so `ReferenceText` stores markup strings.
- **Anchors.** Every section, entry and subheading has an anchor, unique
  across the reference, and its element's id is `reference-<anchor>`. The
  major action entries are `action-<name>` (`action-search`, ...,
  `action-explore`), so they never clash with the Campaign, Recover and
  Challenge sections (`campaign`, `recover`, `challenge`). Slice 2 maps menu
  option ids to anchors.
- **Transfer warbands and Exile yourself** have no entries of their own:
  the Citizenship section's "Warband Transfers" and "Self-Exile" entries are
  their text, and slice 2 points their `?` there.
- **Header order:** Reference, Settings, then Dev tools where shown.

## Global Constraints

- Work only in `/Users/roman/projects/distantlands/.worktrees/player-aid`, on
  branch `player-aid`. Never commit on `0.2-alpha` or `main`.
- `.tooling` and `node_modules` are already symlinked into the worktree.
- Build and test only through `./sbtw` from the worktree root. Root (JVM)
  tests: `./sbtw "testOnly <suite>"`. Frontend tests:
  `./sbtw "frontend/testOnly <suite>"`. `shared/src/test` compiles into
  both; run its suites from the root.
- `-Werror` is on: no unused imports, no warnings.
- Stage files by name; `git add -A` is blocked by a hook.
- In zsh commands, never write a bare `===` or `=word`.
- Reference text is the printed wording. Change it only where the spec
  says: no cost line in a hover (slice 2), glyphs for icons, and no
  "(See next page.)". Do not reword anything else; the owner reviews the
  Explore and Citizenship text before this slice merges.
- Commit messages and code comments are normal prose. End each commit
  message with
  `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.

## File Structure

- Create `shared/src/main/scala/distantlands/protocol/reference/ReferenceText.scala`:
  the reference's model (`ReferenceSection`, `ReferenceBlock`,
  `ReferenceMark`) and its content.
- Create `shared/src/test/scala/distantlands/protocol/reference/ReferenceTextSuite.scala`.
- Modify `frontend/src/main/scala/distantlands/frontend/RulesTextRenderer.scala`:
  a public `rich` that draws emphasis and glyphs into an element.
- Modify `frontend/src/main/scala/distantlands/frontend/PowerMarks.scala`:
  `restrictionMark(kind)`, sharing the banner drawing with `restriction`.
- Modify `frontend/src/test/scala/distantlands/frontend/PowerMarksSuite.scala`
  and `RulesTextRendererSuite.scala`.
- Create `frontend/src/main/scala/distantlands/frontend/ReferencePanel.scala`.
- Create `frontend/src/test/scala/distantlands/frontend/ReferencePanelSuite.scala`.
- Modify `frontend/src/main/scala/distantlands/frontend/GameTableShell.scala`
  and `TableScreen.scala`: the toggle, mutual exclusion, Wide Horizons.
- Modify `frontend/src/test/scala/distantlands/frontend/SettingsDialogSuite.scala`:
  the header now holds Reference.
- Modify `frontend/styles.css`: the panel.

---

### Task 1: `ReferenceText`, the reference as data

**Files:**
- Create: `shared/src/main/scala/distantlands/protocol/reference/ReferenceText.scala`
- Test: `shared/src/test/scala/distantlands/protocol/reference/ReferenceTextSuite.scala`

**Interfaces:**
- Produces:
  - `enum ReferenceMark { case Glyph(token: String); case Restriction(kind: String) }`
  - `enum ReferenceBlock { case Entry(anchor: String, name: String, cost: Option[String], paragraphs: Vector[String], foundation: Option[String] = None); case Paragraph(text: String); case Subheading(anchor: String, text: String); case Table(head: Vector[String], rows: Vector[Vector[String]]); case Marked(mark: ReferenceMark, text: String) }`
  - `final case class ReferenceSection(anchor: String, heading: String, cost: Option[String], blocks: Vector[ReferenceBlock])`
  - `object ReferenceText { val WideHorizons: String; val sections: Vector[ReferenceSection]; def anchors: Vector[String]; def texts: Vector[String] }`

- [ ] **Step 1: Write the failing test**

```scala
package distantlands.protocol.reference

import ReferenceBlock.{Entry, Marked, Paragraph, Subheading, Table}

/** The reference's shape (player aid design, "ReferenceText"): its sections
  * in the cards' order, unique anchors, and the printed text without the
  * cards' page pointers. */
class ReferenceTextSuite extends munit.FunSuite:
  private def section(anchor: String): ReferenceSection =
    ReferenceText.sections.find(_.anchor == anchor)
      .getOrElse(fail(s"no section $anchor"))

  private def entryNames(anchor: String): Vector[String] =
    section(anchor).blocks.collect { case entry: Entry => entry.name }

  test("the sections follow the cards, then the Citizen board"):
    assertEquals(ReferenceText.sections.map(_.anchor), Vector(
      "major-actions", "campaign", "recover", "challenge", "minor-actions",
      "cards", "sites", "citizenship"))

  test("every anchor is unique"):
    val anchors = ReferenceText.anchors
    assertEquals(anchors.diff(anchors.distinct), Vector.empty[String])

  test("the major actions are the Action Reference's eight, then Explore, " +
      "which only Wide Horizons has"):
    assertEquals(entryNames("major-actions"), Vector("Search", "Travel",
      "Campaign", "Muster", "Trade", "Forge", "Recover", "Challenge",
      "Explore"))
    val entries = section("major-actions").blocks.collect {
      case entry: Entry => entry }
    assertEquals(entries.map(_.anchor), Vector("action-search",
      "action-travel", "action-campaign", "action-muster", "action-trade",
      "action-forge", "action-recover", "action-challenge",
      "action-explore"))
    assertEquals(entries.filter(_.foundation.nonEmpty).map(_.name),
      Vector("Explore"))
    assertEquals(entries.last.foundation, Some(ReferenceText.WideHorizons))
    assert(entries.forall(_.cost.nonEmpty))

  test("the Campaign summary is a table of Conquest and Raid"):
    val tables = section("campaign").blocks.collect { case table: Table =>
      table }
    assertEquals(tables.map(_.rows.map(_.head)),
      Vector(Vector("Conquest", "Raid")))
    assert(tables.head.rows.forall(_.size == tables.head.head.size))

  test("the minor actions are one paragraph that costs 0 Supply"):
    assertEquals(section("minor-actions").cost, Some("0 Supply"))
    assertEquals(section("minor-actions").blocks.size, 1)
    assert(section("minor-actions").blocks.head.isInstanceOf[Paragraph])

  test("the Card Reference lists the three restrictions and four costs"):
    val marks = section("cards").blocks.collect { case marked: Marked =>
      marked.mark }
    assertEquals(marks, Vector(ReferenceMark.Restriction("site"),
      ReferenceMark.Restriction("adviser"),
      ReferenceMark.Restriction("locked"), ReferenceMark.Glyph("favor"),
      ReferenceMark.Glyph("secret"), ReferenceMark.Glyph("favor-burnt"),
      ReferenceMark.Glyph("secret-burnt")))
    assertEquals(section("cards").blocks.collect { case sub: Subheading =>
      sub.text }, Vector("Card restrictions", "Card powers"))

  test("the Site Reference names its nine entries"):
    assertEquals(entryNames("sites"), Vector("Plains", "Coast", "Island",
      "River", "Mountain", "Pass", "Enduring", "Homeland", "Dual Powers"))

  test("Citizenship is the Citizen board's six laws"):
    assertEquals(section("citizenship").heading,
      "Laws and Restrictions of Citizenship")
    assertEquals(entryNames("citizenship"), Vector("Seal of the Empire",
      "Chancellor's Eye", "Warband Transfers", "Imperial Tactics",
      "Imperial Infighting", "Self-Exile"))

  test("no text points to the card's next page"):
    assertEquals(ReferenceText.texts.filter(_.contains("next page")),
      Vector.empty[String])
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `./sbtw "testOnly distantlands.protocol.reference.ReferenceTextSuite"`
Expected: compilation FAILS: `Not found: ReferenceText` (and the other
types).

- [ ] **Step 3: Write `ReferenceText`**

The text is transcribed from `reference/2026-03-17-new-foundations-rev1/reference-cards.pdf`,
the Wide Horizons card in `setup-cards.pdf`, and the Citizen side of the
boards (`reference/assets/boards/player-blue-citizen.jpg`). Open those and
check every line against them while typing; the strings below are the
transcription to start from. Small caps on the card are `**bold**`;
italics are `_italic_`; a favor is `[favor]`, a secret `[secret]`, the
favor or secret placed in the shared bank `[favor-burnt]` or
`[secret-burnt]`, a defense die `[defense-die]`, a die's shield `[shield]`.

```scala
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
  * printed wording; only "(See next page.)" is left out, since the section
  * it points to follows in the same panel. */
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
          "pawn is at the Hintermost site card (rulebook page 9).",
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
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `./sbtw "testOnly distantlands.protocol.reference.ReferenceTextSuite"`
Expected: PASS, 9 tests.

- [ ] **Step 5: Commit**

```bash
git add shared/src/main/scala/distantlands/protocol/reference/ReferenceText.scala shared/src/test/scala/distantlands/protocol/reference/ReferenceTextSuite.scala
git commit -m "feat(reference): transcribe the reference cards as data

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 2: Drawing helpers for the panel

The panel needs two things the table cannot draw yet: markup into a cell
that is not a paragraph, and a restriction banner without a card.

**Files:**
- Modify: `frontend/src/main/scala/distantlands/frontend/RulesTextRenderer.scala`
- Modify: `frontend/src/main/scala/distantlands/frontend/PowerMarks.scala:165-217`
- Test: `frontend/src/test/scala/distantlands/frontend/RulesTextRendererSuite.scala`
- Test: `frontend/src/test/scala/distantlands/frontend/PowerMarksSuite.scala`

**Interfaces:**
- Produces:
  - `RulesTextRenderer.rich(value: String, into: dom.Element): Unit`:
    `**bold**`, `_italic_` and `[token]` glyphs appended to `into`.
  - `PowerMarks.restrictionMark(kind: String): Option[dom.Element]`: the
    banner for `"site"`, `"adviser"` or `"locked"`, labelled "Site only",
    "Adviser only" or "Locked"; `None` for any other kind.

- [ ] **Step 1: Write the failing tests**

Add to `RulesTextRendererSuite`, inside the class (import
`distantlands.frontend.Dom.all` and `org.scalajs.dom` if the file does not
already):

```scala
  test("rich text draws emphasis and glyphs into any element"):
    val cell = dom.document.createElement("td")
    RulesTextRenderer.rich("2 [defense-die] **Relics**", cell)
    assertEquals(all(cell, "strong").map(_.textContent), Vector("Relics"))
    assertEquals(all(cell, "svg.token-defense-die").size, 1)
    assertEquals(all(cell, "p").size, 0)
```

Add to `PowerMarksSuite`:

```scala
  test("a restriction's banner can be drawn by its kind alone, for the " +
      "Reference panel"):
    assertEquals(label(PowerMarks.restrictionMark("site")),
      Some("Site only"))
    assertEquals(label(PowerMarks.restrictionMark("adviser")),
      Some("Adviser only"))
    assertEquals(label(PowerMarks.restrictionMark("locked")), Some("Locked"))
    assertEquals(PowerMarks.restrictionMark("tower"), None)
    assertEquals(PowerMarks.restrictionMark("site").map(emblems),
      PowerMarks.restriction(denizenRestricted("site-only")).map(emblems))
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `./sbtw "frontend/testOnly distantlands.frontend.RulesTextRendererSuite distantlands.frontend.PowerMarksSuite"`
Expected: compilation FAILS: `value rich is not a member` and
`value restrictionMark is not a member`.

- [ ] **Step 3: Add `rich`**

In `RulesTextRenderer`, after `power`:

```scala
  /** A line of card markup (`**bold**`, `_italic_`, `[token]`) appended to
    * `into`, for a place that is not a paragraph, such as a table cell. */
  def rich(value: String, into: dom.Element): Unit = emphasise(value, into)
```

- [ ] **Step 4: Split the banner out of `restriction`**

In `PowerMarks`, keep `restriction`'s first lines (`restriction`, `locked`,
`edifice`, `emblem`) and replace its `Option.when(...) { ... }` with a call
to a new private `banner`. Move the whole body of that block into `banner`
unchanged, except that `if edifice.nonEmpty then` becomes `if edifice then`:

```scala
  def restriction(card: CardDetails): Option[dom.Element] =
    val restriction = card.restrictions.getOrElse("unrestricted")
    val locked = restriction.startsWith("locked")
    val edifice = Option.when(card.cardKind == "edifice")(card.side).flatten
    val emblem: Option[(String, String)] = edifice match
      case Some("ruined") => Some("tower-ruined" -> "Ruined edifice")
      case Some(_) => Some("tower" -> "Intact edifice")
      case None if restriction.endsWith("adviser-only") =>
        Some("adviser" -> "Adviser only")
      case None if restriction == "site-only" => Some("site" -> "Site only")
      case None => None
    Option.when(emblem.nonEmpty || locked)(
      banner(emblem, locked, edifice.nonEmpty))

  /** The banner of one restriction as the Reference panel lists it, by its
    * kind: "site", "adviser" or "locked". */
  def restrictionMark(kind: String): Option[dom.Element] = kind match
    case "site" => Some(banner(Some("site" -> "Site only"), false, false))
    case "adviser" =>
      Some(banner(Some("adviser" -> "Adviser only"), false, false))
    case "locked" => Some(banner(None, true, false))
    case _ => None

  /** A restriction banner: its emblem, on a disc unless it is an edifice's
    * tower, and the chain when the card is locked. */
  private def banner(emblem: Option[(String, String)], locked: Boolean,
      edifice: Boolean): dom.Element =
    val kind = emblem.map(_._1).getOrElse("locked")
    // ... the rest of the former block, from `val label = ...` to `mark`,
    // unchanged but for `if edifice then`.
```

- [ ] **Step 5: Run the tests to verify they pass**

Run: `./sbtw "frontend/testOnly distantlands.frontend.RulesTextRendererSuite distantlands.frontend.PowerMarksSuite"`
Expected: PASS, the old restriction tests included.

- [ ] **Step 6: Commit**

```bash
git add frontend/src/main/scala/distantlands/frontend/RulesTextRenderer.scala frontend/src/main/scala/distantlands/frontend/PowerMarks.scala frontend/src/test/scala/distantlands/frontend/RulesTextRendererSuite.scala frontend/src/test/scala/distantlands/frontend/PowerMarksSuite.scala
git commit -m "refactor(frontend): draw rich text and restriction banners alone

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 3: `ReferencePanel`

**Files:**
- Create: `frontend/src/main/scala/distantlands/frontend/ReferencePanel.scala`
- Test: `frontend/src/test/scala/distantlands/frontend/ReferencePanelSuite.scala`

**Interfaces:**
- Consumes: `ReferenceText.sections`, `ReferenceText.texts` (Task 1);
  `RulesTextRenderer.rich`, `PowerMarks.restrictionMark` (Task 2);
  `RulesTextRenderer.power`, `RulesTextRenderer.inline`,
  `RulesTextRenderer.glyph`, `TokenSprite.isToken` (existing).
- Produces (Task 4 and slice 2 use these):
  - `final class ReferencePanel(mount: dom.Element, opening: () => Unit)`
  - `val toggle: dom.html.Button` (class `reference-toggle`, text
    "Reference")
  - `val node: dom.html.Element` (the `aside.reference-panel`)
  - `def isOpen: Boolean`
  - `def open(anchor: Option[String], origin: dom.html.Element): Unit`
  - `def close(returnFocus: Boolean = true): Unit`
  - `def showWideHorizons(on: Boolean): Unit`
  - `def dispose(): Unit`
  - `object ReferencePanel { def wideHorizons(foundations: Vector[FoundationProjection]): Boolean }`

- [ ] **Step 1: Write the failing test**

```scala
package distantlands.frontend

import Dom.{all, click, one, press}
import distantlands.protocol.projection.FoundationProjection
import distantlands.protocol.reference.ReferenceText
import org.scalajs.dom

/** The Reference panel (player aid design, "ReferencePanel"): the whole
  * reference on one page, opened at an anchor, closed by Close or Escape.
  * Runs under jsdom, which cannot scroll, so these check focus. */
class ReferencePanelSuite extends munit.FunSuite:
  private def withPanel(check: (TestBrowser, ReferencePanel, () => Int)
      => Unit): Unit =
    val browser = new TestBrowser()
    var openings = 0
    val panel = new ReferencePanel(browser.mount, () => openings += 1)
    browser.mount.appendChild(panel.toggle)
    try check(browser, panel, () => openings)
    finally
      panel.dispose()
      browser.close()

  private def focused: dom.Element = dom.document.activeElement

  test("the jump list links every section by its heading, in order"):
    withPanel { (_, panel, _) =>
      assertEquals(all(panel.node, ".reference-jump a").map(_.textContent),
        ReferenceText.sections.map(_.heading))
      assertEquals(all(panel.node, ".reference-section").map(_.id),
        ReferenceText.sections.map(section => s"reference-${section.anchor}"))
    }

  test("every bracketed word in the reference is a glyph the table draws"):
    val tokens = ReferenceText.texts.flatMap(text =>
      """\[([a-z0-9-]+)\]""".r.findAllMatchIn(text).map(_.group(1)))
    assert(tokens.nonEmpty)
    assertEquals(tokens.filterNot(TokenSprite.isToken).distinct,
      Vector.empty[String])

  test("the toggle opens the panel at its heading, and Close returns " +
      "focus to the toggle"):
    withPanel { (_, panel, openings) =>
      assert(!panel.isOpen)
      assertEquals(panel.node.getAttribute("role"), "dialog")
      panel.toggle.click()
      assert(panel.isOpen)
      assertEquals(openings(), 1)
      assertEquals(panel.toggle.getAttribute("aria-expanded"), "true")
      assertEquals(focused, one(panel.node, ".pane-heading"))
      one(panel.node, ".reference-close").asInstanceOf[dom.html.Button]
        .click()
      assert(!panel.isOpen)
      assertEquals(panel.toggle.getAttribute("aria-expanded"), "false")
      assertEquals(focused, panel.toggle)
    }

  test("opening at an anchor focuses that section's or entry's heading; " +
      "opening again while open does not call `opening` twice"):
    withPanel { (browser, panel, openings) =>
      val origin = ServerUiSupport.button("?", "")
      browser.mount.appendChild(origin)
      panel.open(Some("recover"), origin)
      assertEquals(focused, one(panel.node, "#reference-recover h3"))
      panel.open(Some("action-muster"), origin)
      assertEquals(focused, one(panel.node, "#reference-action-muster h4"))
      panel.open(Some("card-powers"), origin)
      assertEquals(focused, one(panel.node, "#reference-card-powers"))
      assertEquals(openings(), 1)
      press(panel.node, "Escape")
      assert(!panel.isOpen)
      assertEquals(focused, origin)
    }

  test("a jump link moves focus to its section heading"):
    withPanel { (_, panel, _) =>
      panel.toggle.click()
      click(one(panel.node, ".reference-jump a[href='#reference-sites']"))
      assertEquals(focused, one(panel.node, "#reference-sites h3"))
    }

  test("Explore shows only when Foundation I is Wide Horizons"):
    withPanel { (_, panel, _) =>
      val explore = one(panel.node, "#reference-action-explore")
      assert(explore.hasAttribute("hidden"))
      panel.showWideHorizons(true)
      assert(!explore.hasAttribute("hidden"))
      panel.showWideHorizons(false)
      assert(explore.hasAttribute("hidden"))
    }
    assert(ReferencePanel.wideHorizons(Vector(
      FoundationProjection(1, "normal", "Wide Horizons", ""))))
    assert(!ReferencePanel.wideHorizons(Vector(
      FoundationProjection(1, "normal", "Imperial Maps", ""))))
    assert(!ReferencePanel.wideHorizons(Vector.empty))

  test("an entry shows its name, its cost line and its text"):
    withPanel { (_, panel, _) =>
      val search = one(panel.node, "#reference-action-search")
      assertEquals(one(search, ".reference-entry-name").firstChild
        .textContent, "Search")
      assertEquals(one(search, ".reference-cost").textContent, "2–4 Supply")
      assert(one(search, ".rules-power").textContent
        .startsWith("Draw 3 cards"))
    }

  test("the Campaign summary is a table whose cells carry their column " +
      "for a narrow panel"):
    withPanel { (_, panel, _) =>
      val table = one(panel.node, "#reference-campaign table")
      assertEquals(all(table, "th").map(_.textContent), Vector("Type",
        "Defense force", "Targets / Defense dice"))
      assertEquals(all(table, "tbody tr").size, 2)
      assertEquals(all(table, "tbody td").map(_.getAttribute("data-label"))
        .take(3), Vector("Type", "Defense force", "Targets / Defense dice"))
    }

  test("the card restrictions are drawn as the cards' own banners"):
    withPanel { (_, panel, _) =>
      assertEquals(all(panel.node, ".reference-marked .restriction-mark")
        .map(_.getAttribute("aria-label")),
        Vector("Site only", "Adviser only", "Locked"))
    }
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `./sbtw "frontend/testOnly distantlands.frontend.ReferencePanelSuite"`
Expected: compilation FAILS: `Not found: type ReferencePanel`.

- [ ] **Step 3: Write `ReferencePanel`**

```scala
package distantlands.frontend

import distantlands.protocol.projection.FoundationProjection
import distantlands.protocol.reference.{ReferenceBlock, ReferenceMark,
  ReferenceText}
import org.scalajs.dom
import scala.scalajs.js
import ServerUiSupport._

/** The Reference panel (player aid design): the printed reference cards,
  * Explore and the Laws and Restrictions of Citizenship on one scrolling
  * page, with a jump list to each section. It opens where Settings does,
  * built as that dialog is, and is not modal: the table stays live beside
  * it, so a player can read while choosing.
  *
  * `opening` runs before a closed panel opens, so the shell can close what
  * shares its place. `open` takes the anchor to show, or none for the top,
  * and the control to give focus back to on close. The content is drawn
  * once; only Explore's visibility changes, with Foundation I.
  */
private[frontend] final class ReferencePanel(mount: dom.Element,
    opening: () => Unit):
  val toggle: dom.html.Button = button("Reference", "reference-toggle")
  toggle.setAttribute("aria-controls", "reference-panel")
  toggle.setAttribute("aria-expanded", "false")

  val node: dom.html.Element =
    element("aside", "reference-panel").asInstanceOf[dom.html.Element]
  node.id = "reference-panel"
  node.setAttribute("hidden", "")
  node.setAttribute("role", "dialog")
  node.setAttribute("aria-labelledby", "reference-heading")
  private val header = element("div", "pane-header")
  private val heading =
    text("h2", "pane-heading", "Reference").asInstanceOf[dom.html.Element]
  heading.id = "reference-heading"
  heading.tabIndex = -1
  private val closeButton = button("Close", "reference-close")
  header.appendChild(heading)
  header.appendChild(closeButton)
  private val content = element("div", "pane-content reference-content")
  node.appendChild(header)
  node.appendChild(content)
  mount.appendChild(node)

  private var opener = Option.empty[dom.html.Element]

  private def idOf(anchor: String): String = s"reference-$anchor"

  private def focusable(tag: String, classes: String, words: String)
      : dom.html.Element =
    val made = text(tag, classes, words).asInstanceOf[dom.html.Element]
    made.tabIndex = -1
    made

  /** A heading's name, then its cost line, if any, in its own span. */
  private def named(tag: String, classes: String, name: String,
      cost: Option[String]): dom.html.Element =
    val made = focusable(tag, classes, name)
    cost.foreach { line =>
      val span = element("span", "reference-cost")
      RulesTextRenderer.inline(line, span)
      made.appendChild(span)
    }
    made

  private def block(value: ReferenceBlock): dom.Element = value match
    case ReferenceBlock.Entry(anchor, name, cost, paragraphs, foundation) =>
      val entry = element("div", "reference-entry")
      entry.id = idOf(anchor)
      entry.appendChild(named("h4", "reference-entry-name", name, cost))
      paragraphs.foreach(text => entry.appendChild(
        RulesTextRenderer.power(text)))
      foundation.foreach { face =>
        entry.setAttribute("data-foundation", face)
        entry.setAttribute("hidden", "")
      }
      entry
    case ReferenceBlock.Paragraph(text) => RulesTextRenderer.power(text)
    case ReferenceBlock.Subheading(anchor, words) =>
      val sub = focusable("h4", "reference-subheading", words)
      sub.id = idOf(anchor)
      sub
    case ReferenceBlock.Table(head, rows) =>
      val table = element("table", "reference-table")
      val thead = element("thead", "")
      val headRow = element("tr", "")
      head.foreach(words => headRow.appendChild(text("th", "", words)))
      thead.appendChild(headRow)
      table.appendChild(thead)
      val tbody = element("tbody", "")
      rows.foreach { row =>
        val tr = element("tr", "")
        row.zip(head).foreach { (cell, column) =>
          val td = element("td", "")
          // A narrow panel stacks each row and names each cell's column.
          td.setAttribute("data-label", column)
          RulesTextRenderer.rich(cell, td)
          tr.appendChild(td)
        }
        tbody.appendChild(tr)
      }
      table.appendChild(tbody)
      table
    case ReferenceBlock.Marked(mark, text) =>
      val row = element("div", "reference-marked")
      val holder = element("span", "reference-mark")
      mark match
        case ReferenceMark.Glyph(token) =>
          holder.appendChild(RulesTextRenderer.glyph(token))
        case ReferenceMark.Restriction(kind) =>
          PowerMarks.restrictionMark(kind).foreach(holder.appendChild)
      row.appendChild(holder)
      row.appendChild(RulesTextRenderer.power(text))
      row

  private val jump = element("nav", "reference-jump")
  jump.setAttribute("aria-label", "Reference sections")
  private val jumpList = element("ul", "")
  jump.appendChild(jumpList)
  content.appendChild(jump)
  ReferenceText.sections.foreach { section =>
    val item = element("li", "")
    val link = dom.document.createElement("a").asInstanceOf[dom.html.Anchor]
    link.href = s"#${idOf(section.anchor)}"
    link.textContent = section.heading
    // The table's address is its query; a fragment would only scroll the
    // page, so the link moves within the panel instead.
    link.onclick = event =>
      event.preventDefault()
      show(section.anchor)
    item.appendChild(link)
    jumpList.appendChild(item)
    val drawn = element("section", "reference-section")
    drawn.id = idOf(section.anchor)
    drawn.appendChild(named("h3", "reference-section-heading",
      section.heading, section.cost))
    section.blocks.foreach(value => drawn.appendChild(block(value)))
    content.appendChild(drawn)
  }

  def isOpen: Boolean = !node.hasAttribute("hidden")

  /** The element an anchor names, unless it is hidden. */
  private def target(anchor: String): Option[dom.html.Element] =
    Option(node.querySelector(s"#${idOf(anchor)}"))
      .map(_.asInstanceOf[dom.html.Element])
      .filterNot(_.hasAttribute("hidden"))

  /** Scrolls an anchor's element to the top of the panel and focuses its
    * heading: the element itself when it is one, else its first. */
  private def show(anchor: String): Unit =
    target(anchor).foreach { found =>
      val focus =
        if found.tabIndex == -1 then found
        else found.querySelector("[tabindex='-1']")
          .asInstanceOf[dom.html.Element]
      val scrolling = found.asInstanceOf[js.Dynamic]
      if !js.isUndefined(scrolling.scrollIntoView) then
        scrolling.scrollIntoView(js.Dynamic.literal(block = "start"))
      focus.asInstanceOf[js.Dynamic]
        .focus(js.Dynamic.literal(preventScroll = true))
    }

  def open(anchor: Option[String], origin: dom.html.Element): Unit =
    if !isOpen then
      opening()
      node.removeAttribute("hidden")
      toggle.setAttribute("aria-expanded", "true")
    opener = Some(origin)
    anchor.filter(target(_).nonEmpty) match
      case Some(found) => show(found)
      case None =>
        content.scrollTop = 0
        heading.focus()

  /** Hides the panel. Focus returns to the control that opened it unless
    * another dialog is taking it. */
  def close(returnFocus: Boolean = true): Unit =
    val wasOpen = isOpen
    node.setAttribute("hidden", "")
    toggle.setAttribute("aria-expanded", "false")
    if wasOpen && returnFocus then opener.getOrElse(toggle).focus()

  /** Shows Explore when Foundation I is Wide Horizons. */
  def showWideHorizons(on: Boolean): Unit =
    node.querySelectorAll("[data-foundation]").foreach { found =>
      if on then found.removeAttribute("hidden")
      else found.setAttribute("hidden", "")
    }

  toggle.onclick = _ => if isOpen then close() else open(None, toggle)
  closeButton.onclick = _ => close()
  private val escape: dom.KeyboardEvent => Unit = event =>
    if event.key == "Escape" && isOpen then
      event.preventDefault()
      close()
  node.addEventListener("keydown", escape)

  def dispose(): Unit =
    node.removeEventListener("keydown", escape)
    toggle.remove()
    node.remove()

private[frontend] object ReferencePanel:
  /** Whether Foundation I is Wide Horizons, the face that adds Explore. */
  def wideHorizons(foundations: Vector[FoundationProjection]): Boolean =
    foundations.exists(foundation => foundation.number == 1 &&
      foundation.name == ReferenceText.WideHorizons)
```

If `-Werror` flags the `focus` `asInstanceOf` chain or the
`querySelectorAll(...).foreach` (no `foreach` on `NodeList` in this
scalajs-dom version), use the forms the codebase already uses: grep
`querySelectorAll` under `frontend/src/main` and copy one.

- [ ] **Step 4: Run the test to verify it passes**

Run: `./sbtw "frontend/testOnly distantlands.frontend.ReferencePanelSuite"`
Expected: PASS, 9 tests.

- [ ] **Step 5: Commit**

```bash
git add frontend/src/main/scala/distantlands/frontend/ReferencePanel.scala frontend/src/test/scala/distantlands/frontend/ReferencePanelSuite.scala
git commit -m "feat(reference): draw the reference as a panel

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 4: The Reference button on the table, and the panel's look

**Files:**
- Modify: `frontend/src/main/scala/distantlands/frontend/GameTableShell.scala`
- Modify: `frontend/src/main/scala/distantlands/frontend/TableScreen.scala:133`
- Modify: `frontend/styles.css`
- Test: `frontend/src/test/scala/distantlands/frontend/SettingsDialogSuite.scala`

**Interfaces:**
- Consumes: `ReferencePanel` and `ReferencePanel.wideHorizons` (Task 3).
- Produces: `GameTableShell.showReference(projection: Option[GameProjection]): Unit`.
  Slice 2 also adds a way for the action panel to call `reference.open`;
  this task does not.

- [ ] **Step 1: Write the failing tests**

In `SettingsDialogSuite`, change the first test's expectations, since the
header now starts with Reference:

```scala
  test("every player has Reference and Settings buttons in the Players " +
      "pane header, beside Dev tools when those are shown"):
    withShell() { browser =>
      assertEquals(all(browser.mount,
        ".pane-players .pane-header .header-controls > button")
        .map(_.textContent), Vector("Reference", "Settings"))
    }
    withShell(developmentTools = true) { browser =>
      assertEquals(all(browser.mount,
        ".pane-players .pane-header .header-controls > button")
        .map(_.textContent), Vector("Reference", "Settings", "Dev tools"))
    }
```

and add:

```scala
  test("Reference, Settings and Dev tools share one place: opening one " +
      "closes the others"):
    withShell(developmentTools = true) { browser =>
      val reference = one(browser.mount, ".reference-toggle")
        .asInstanceOf[dom.html.Button]
      val referencePanel = one(browser.mount, ".reference-panel")
      val dev = one(browser.mount, ".dev-toggle")
        .asInstanceOf[dom.html.Button]
      reference.click()
      assert(!referencePanel.hasAttribute("hidden"))
      toggle(browser).click()
      assert(referencePanel.hasAttribute("hidden"))
      assert(!panel(browser).hasAttribute("hidden"))
      reference.click()
      assert(panel(browser).hasAttribute("hidden"))
      assert(!referencePanel.hasAttribute("hidden"))
      dev.click()
      assert(referencePanel.hasAttribute("hidden"))
    }
```

Check the Dev tools toggle's class with
`grep -n "devToggle = button" frontend/src/main/scala/distantlands/frontend/GameTableShell.scala`
and use it in place of `.dev-toggle` if it differs.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `./sbtw "frontend/testOnly distantlands.frontend.SettingsDialogSuite"`
Expected: FAIL: the header lists `Vector("Settings")`, and
`expected exactly one .reference-toggle, found 0`.

- [ ] **Step 3: Wire the panel into the shell**

In `GameTableShell`, replace the Settings construction and the header lines
(around line 194):

```scala
  // Reference and Settings for every player; Dev tools beside them where
  // they are shown. The three open in one place, so each closes the others.
  private val settings = new SettingsDialog(mount, () => {
    hideDev(); reference.close(returnFocus = false) })
  private val reference = new ReferencePanel(mount, () => {
    hideDev(); settings.close(returnFocus = false) })
  private val headerControls = element("span", "header-controls")
  players.header.appendChild(headerControls)
  headerControls.appendChild(reference.toggle)
  headerControls.appendChild(settings.toggle)
  if developmentTools then headerControls.appendChild(devToggle)
```

In `setDev`, close the Reference panel beside Settings:

```scala
    if open then
      settings.close(returnFocus = false)
      reference.close(returnFocus = false)
      dev.removeAttribute("hidden")
```

In `inertBehind`, add `reference.node` to the list, so the full log and
Chronicle Details make it inert as they do Settings:

```scala
    Vector(table, dev, settings.node, reference.node).foreach(node =>
```

`inertBehind` is defined above `reference`; it runs only after the shell is
built, so the forward reference is safe. If the compiler rejects it, move
the `settings` and `reference` declarations above `inertBehind`.

After `showChronicleDetails`, add:

```scala
  /** Every snapshot reaches the Reference panel, which shows Explore while
    * Foundation I is Wide Horizons. */
  def showReference(projection: Option[GameProjection]): Unit =
    reference.showWideHorizons(ReferencePanel.wideHorizons(
      projection.fold(Vector.empty)(_.foundations)))
```

In `dispose`, after `settings.dispose()`, add `reference.dispose()`.

In `TableScreen`, after `shell.showChronicleDetails(projection)` (line 133):

```scala
    shell.showReference(projection)
```

- [ ] **Step 4: Run the tests to verify they pass**

Run: `./sbtw "frontend/testOnly distantlands.frontend.SettingsDialogSuite distantlands.frontend.ReferencePanelSuite"`
Expected: PASS.

- [ ] **Step 5: Style the panel**

In `frontend/styles.css`:

1. Add `.reference-panel button` to the cursor rule at line 2012:

```css
.game-table button, .development-panel button, .settings-panel button,
.reference-panel button {
  cursor: pointer; }
```

2. Add `.reference-toggle, .reference-close` to the header button rule
(line 2015) and `.reference-toggle:hover, .reference-close:hover` to its
hover rule (line 2022).

3. Add `.reference-panel button:focus-visible, .reference-panel
[tabindex]:focus-visible, .reference-panel a:focus-visible` to the
focus-visible rule (line 2377).

4. After the `.setting-reason[hidden]` rule (line 2375), add:

```css
/* The Reference panel (player aid design): where Settings opens and built
   as it is, wider for the Campaign summary's table. It is not modal; the
   table stays live beside it. */
.reference-panel { position: fixed; z-index: 50; right: 12px; top: 48px;
  width: min(440px, calc(100vw - 24px)); max-height: calc(100dvh - 64px);
  display: flex; flex-direction: column; background: var(--base);
  border: 1px solid var(--brass-line); box-shadow: 0 12px 45px #000b; }
.reference-panel[hidden] { display: none; }
.reference-content { overflow-y: auto; padding: 10px 12px 16px;
  font-size: .86rem; }
.reference-jump ul { display: flex; flex-wrap: wrap; gap: 4px 12px;
  margin: 0 0 4px; padding: 0; list-style: none; font-size: .78rem; }
.reference-jump a { color: var(--brass-bright); }
.reference-section { margin-top: 12px; padding-top: 8px;
  border-top: 1px solid var(--brass-line); }
.reference-section-heading, .reference-entry-name, .reference-subheading {
  display: flex; justify-content: space-between; align-items: baseline;
  gap: 8px; margin: 0 0 4px; }
.reference-section-heading { font-size: 1rem; }
.reference-entry-name, .reference-subheading { font-size: .9rem; }
.reference-cost { flex: 0 0 auto; font-weight: 400; font-size: .78rem;
  color: var(--ink-dim); }
.reference-entry { margin: 0 0 10px; }
.reference-entry[hidden] { display: none; }
.reference-marked { display: flex; align-items: flex-start; gap: 8px;
  margin: 0 0 6px; }
.reference-mark { flex: 0 0 1.75em; display: flex; justify-content: center; }
.reference-table { width: 100%; margin: 0 0 10px; border-collapse: collapse; }
.reference-table th, .reference-table td { padding: 4px 6px;
  border: 1px solid var(--brass-line); text-align: left; vertical-align: top; }
/* A phone's panel is too narrow for three columns: each row becomes a
   block, and each cell names its column. */
@media (max-width: 480px) {
  .reference-table thead { display: none; }
  .reference-table tr { display: block; margin: 0 0 8px;
    border: 1px solid var(--brass-line); }
  .reference-table td { display: block; border: 0; }
  .reference-table td::before { content: attr(data-label) ": ";
    font-weight: 700; }
}
```

Check that `--base`, `--brass-line`, `--brass-bright` and `--ink-dim` are
defined in `:root` (`grep -n "\-\-ink-dim:" frontend/styles.css`); they are
the ones the Settings rules already use.

- [ ] **Step 6: Run the whole frontend suite and the stylesheet suites**

Run: `./sbtw "frontend/test"`
Expected: PASS.
Run: `./sbtw "testOnly distantlands.server.Stylesheet*"`
Expected: PASS.

- [ ] **Step 7: Commit**

```bash
git add frontend/src/main/scala/distantlands/frontend/GameTableShell.scala frontend/src/main/scala/distantlands/frontend/TableScreen.scala frontend/styles.css frontend/src/test/scala/distantlands/frontend/SettingsDialogSuite.scala
git commit -m "feat(reference): open the Reference panel from the table header

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 5: Check it in a browser and hand off the text review

**Files:** none changed unless the check finds a defect.

- [ ] **Step 1: Build and start a scratch server**

```bash
./sbtw "frontend/fastLinkJS"
```

Then, with Bash `run_in_background`:

```bash
./sbtw "runMain distantlands.server.DistantLandsServer --port 8081 --database-path <scratchpad>/scratch-db/dl"
```

Never use `preview_start`: it runs the main checkout's server on the live
database.

- [ ] **Step 2: Open a game**

In the built-in browser, open `http://localhost:8081/`, click "New
Chronicle", then "Create game".

- [ ] **Step 3: Check at desktop width**

- Reference sits before Settings in the Players header.
- Reference opens the panel at its heading; every jump link lands on its
  section heading, at the top of the panel.
- Glyphs, bold and italics render; the three restriction banners and four
  cost glyphs line up with their text.
- With a decision parked in the action panel, the panel stays open while
  an option is clicked, and the table answers.
- Settings closes it, and it closes Settings.
- Explore is absent in a game whose Foundation I is not Wide Horizons.

- [ ] **Step 4: Check at 375px**

`resize_window` to the mobile preset and reload. The panel fits the width
without horizontal scroll; the Campaign summary stacks into labelled rows;
Close and the toggle are reachable. Reset to desktop afterwards.

- [ ] **Step 5: Fix what the check found**

Fix each defect in the file it belongs to, rerun the suites from Task 4
Step 6, and commit each fix with a message naming the defect. Record any
decision the spec does not settle as a ruling in
`2026-11-28-player-aid-implementation-rulings.md`.

- [ ] **Step 6: Stop the server**

Stop the background server task with TaskStop.

- [ ] **Step 7: Hand off the text review**

Report to the owner, for review before merge: the Explore entry (including
"on the Imperial Maps foundation", the owner's wording in place of "on the back of this card"), the six Citizenship entries, and
the Campaign summary's Targets / Defense dice cells, whose dice icons are
written as "? [defense-die]" and "2 [defense-die] + ? [defense-die]". Do not
merge until the owner approves the text.
