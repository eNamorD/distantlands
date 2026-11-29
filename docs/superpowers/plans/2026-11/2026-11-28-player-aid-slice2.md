# Player Aid, Slice 2: Aid on the Table Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A `?` sits beside every major and minor action in the action
panel and beside each Citizen's and Chancellor's role. Its hover note gives
the card's text, drawn with glyphs, and a click opens the Reference panel
there. A "Player aid" switch in Settings hides every `?`.

**Architecture:** `ReferenceAid` (shared, beside `ReferenceText`) maps each
Act menu option id to its short text and the anchor its `?` opens. It
derives the text from `ReferenceText`, so the hover and the panel cannot
drift apart. A JVM suite checks it against `ActOffers`, so a new action
without reference text fails the build. In the frontend, `PlayerAid` holds
the preference (the `GameArt` idiom) and the slot a `?` opens the panel
through (the `ChronicleDetails` idiom), and it builds the `?` button.
`HoverTip` learns to draw a note as card markup. `MenuPanel` and
`WorldBoardRenderer` draw a `?` where `PlayerAid` says to.

**Tech Stack:** Scala 3, Scala.js, munit, jsdom, CSS, `./sbtw` (the sbt
wrapper), compiler flags including `-Werror`.

**Spec:** [Player Aid](../../specs/2026-11/2026-11-28-player-aid-design.md).
This plan builds its slice 2 ("Aid on the table"). Read the spec in full
before starting, and the slice 1 rulings in
`docs/superpowers/specs/2026-11/2026-11-28-player-aid-implementation-rulings.md`
(R1 to R5). New rulings are appended there as R6, R7, ....

## Readings of the spec folded in

- **Where a `?` opens.** Campaign, Recover and Challenge print "(See next
  page.)", which their hover note turns into "Click ? for the full rules.";
  so their `?` opens at their full section (`campaign`, `recover`,
  `challenge`), not at the short entry under Major actions. Every other
  major action's `?` opens at its entry (`action-search`, ...). Each minor
  action's opens at the Minor actions section, whose paragraph holds every
  clause. Transfer warbands and Exile yourself open at their laws
  (`warband-transfers`, `self-exile`). Recorded as R6 in Task 1.
- **Short text, derived.** A major action's short text is its entry's body
  (paragraphs joined by a space), plus " Click ? for the full rules." for
  the three above. The minor clauses are written out, and a test checks
  each appears word for word in the Minor actions paragraph. The cost line
  is never part of a body, so it is never in a note.
- **Glyphs in a hover note.** `HoverTip` today draws plain text. A new
  `HoverTip.setMarkup` marks a note as card markup, and the tip draws it
  through `RulesTextRenderer.rich`. Every other note is unchanged.
  Recorded as R7 in Task 1.
- **The role `?`'s name and note** are both "Laws and Restrictions of
  Citizenship", as the spec says.
- **Redraw.** As Game art does, flipping the switch calls `PlayerAid`'s
  change listener, which `ServerModeUi` points at `screen.render()`.

## Global Constraints

- Work only in `/Users/roman/projects/distantlands/.worktrees/player-aid-2`,
  on branch `player-aid-2`. Never commit on `0.2-alpha` or `main`.
- `.tooling` and `node_modules` are already symlinked into the worktree.
- Build and test only through `./sbtw` from the worktree root. Root (JVM)
  tests: `./sbtw "testOnly <suite>"`. Frontend tests:
  `./sbtw "frontend/testOnly <suite>"`. `shared/src/test` compiles into
  both; run its suites from the root.
- `-Werror` is on: no unused imports, no warnings.
- Stage files by name; `git add -A` is blocked by a hook. Never use bare
  `git stash`.
- In zsh commands, never write a bare `===` or `=word`.
- Reference text is the printed wording, as `ReferenceText` holds it. Do
  not reword it.
- The `?`'s accessible name is "Rules for" and the option's label (such as
  "Rules for Search"); beside a role it is "Laws and Restrictions of
  Citizenship".
- The `?` is always active: it works when its option is withheld and when
  the player cannot act.
- Touch floor: 44px on a coarse pointer, as the table's other controls.
- The setting: "Player aid", On/Off, default On, stored in `localStorage`
  under `distantlands.player-aid`; "off" turns it off, anything else or
  nothing leaves it on. Hint: "Rules notes beside each action. The
  Reference button stays." Off hides every `?`; the Reference button stays.
- No `?` beside Powers, the unheaded band, the phase's ending, Place on
  banner, or an Exile's role.
- Commit messages and code comments are normal prose. End each commit
  message with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.

## File Structure

- Modify `shared/src/main/scala/distantlands/protocol/reference/ReferenceText.scala`:
  add `body(anchor)`.
- Create `shared/src/main/scala/distantlands/protocol/reference/ReferenceAid.scala`:
  the option-id map and the citizenship aid.
- Create `shared/src/test/scala/distantlands/protocol/reference/ReferenceAidSuite.scala`.
- Create `src/test/scala/distantlands/gameplay/phases/ActOffersReferenceSuite.scala`:
  the coverage test against `ActOffers`.
- Modify `frontend/src/main/scala/distantlands/frontend/HoverTip.scala` and
  `frontend/src/test/scala/distantlands/frontend/HoverTipSuite.scala`:
  markup notes.
- Create `frontend/src/main/scala/distantlands/frontend/PlayerAid.scala`
  and `frontend/src/test/scala/distantlands/frontend/PlayerAidSuite.scala`.
- Modify `frontend/src/main/scala/distantlands/frontend/SettingsDialog.scala`,
  `GameTableShell.scala`, `Main.scala`, `ServerModeUi.scala`, and
  `frontend/src/test/scala/distantlands/frontend/SettingsDialogSuite.scala`.
- Modify `frontend/src/main/scala/distantlands/frontend/MenuPanel.scala`
  and `frontend/src/test/scala/distantlands/frontend/MenuPanelSuite.scala`.
- Modify `frontend/src/main/scala/distantlands/frontend/WorldBoardRenderer.scala`
  and `frontend/src/test/scala/distantlands/frontend/PlayerBoardSuite.scala`.
- Modify `frontend/styles.css`; create
  `src/test/scala/distantlands/server/StylesheetPlayerAidSuite.scala`.

---

### Task 1: `ReferenceAid`, and the coverage test

**Files:**
- Modify: `shared/src/main/scala/distantlands/protocol/reference/ReferenceText.scala`
- Create: `shared/src/main/scala/distantlands/protocol/reference/ReferenceAid.scala`
- Create: `shared/src/test/scala/distantlands/protocol/reference/ReferenceAidSuite.scala`
- Create: `src/test/scala/distantlands/gameplay/phases/ActOffersReferenceSuite.scala`
- Modify: `docs/superpowers/specs/2026-11/2026-11-28-player-aid-implementation-rulings.md`

**Interfaces:**
- Consumes: `ReferenceText.sections`, `ReferenceText.anchors`,
  `ReferenceBlock.{Entry, Paragraph}` (slice 1); `ActOffers.all` and
  `ActOffer.ref.key`, `ActionRef.PlaceBannerResource.key` (engine).
- Produces:
  - `ReferenceText.body(anchor: String): Option[String]`
  - `final case class ReferenceAid(text: String, anchor: String, source: String)`
  - `object ReferenceAid { val FullRules: String; val actions: Map[String, ReferenceAid]; val citizenship: ReferenceAid }`

Note: `.gitignore` used to hide files in this package; slice 1 anchored the
rule to `/reference/`, so new files here stage normally. Check with
`git status` that both new shared files show as untracked before you
commit.

- [ ] **Step 1: Write the failing shared suite**

Create `shared/src/test/scala/distantlands/protocol/reference/ReferenceAidSuite.scala`:

```scala
package distantlands.protocol.reference

/** What each `?` gives (player aid design, "The `?` buttons"): the card's
  * wording less its cost line, and where the Reference panel opens. */
class ReferenceAidSuite extends munit.FunSuite:
  private val pointing = Set("campaign", "recover", "challenge")

  test("a body is an entry's paragraphs, or a section's own paragraphs, " +
      "joined by a space"):
    assertEquals(ReferenceText.body("action-recover"),
      Some("Try to take a relic from your site by rolling [defense-die]."))
    assert(ReferenceText.body("action-trade").exists(
      _.contains("matching adviser. **or** Burn")))
    assert(ReferenceText.body("minor-actions").exists(
      _.startsWith("**Play** or discard facedown adviser.")))
    assertEquals(ReferenceText.body("no-such-anchor"), None)

  test("every aid opens at an anchor the reference has, and quotes one"):
    (ReferenceAid.actions.values.toVector :+ ReferenceAid.citizenship)
      .foreach { aid =>
        assert(ReferenceText.anchors.contains(aid.anchor), aid)
        assert(ReferenceText.anchors.contains(aid.source), aid)
      }

  test("every action's note, less the closing pointer, appears word for " +
      "word in the text it quotes"):
    ReferenceAid.actions.foreach { (id, aid) =>
      val quoted = aid.text.stripSuffix(s" ${ReferenceAid.FullRules}")
      assert(ReferenceText.body(aid.source).exists(_.contains(quoted)),
        s"$id: $quoted")
    }

  test("Campaign, Recover and Challenge point to the full rules and open " +
      "at their sections; no other note does"):
    ReferenceAid.actions.foreach { (id, aid) =>
      assertEquals(aid.text.endsWith(ReferenceAid.FullRules),
        pointing(id), id)
    }
    pointing.foreach(id =>
      assertEquals(ReferenceAid.actions(id).anchor, id))
    assertEquals(ReferenceAid.FullRules, "Click ? for the full rules.")
    assert(!ReferenceAid.actions.values.exists(
      _.text.contains("(See next page.)")))

  test("both Trade buttons give the one Trade entry"):
    assertEquals(ReferenceAid.actions("trade.favor"),
      ReferenceAid.actions("trade.secret"))
    assertEquals(ReferenceAid.actions("trade.favor").anchor, "action-trade")

  test("each minor action gives its own clause and opens at Minor actions"):
    assertEquals(ReferenceAid.actions("peek-site-relics"),
      ReferenceAid("**Peek** at relics at your site.", "minor-actions",
        "minor-actions"))
    Vector("play-facedown-adviser", "reveal-owned-relic", "move-warbands",
      "negotiation").foreach(id =>
      assertEquals(ReferenceAid.actions(id).anchor, "minor-actions", id))

  test("Transfer warbands and Exile yourself open at their laws"):
    assertEquals(ReferenceAid.actions("transfer-warbands").anchor,
      "warband-transfers")
    assertEquals(ReferenceAid.actions("self-exile").anchor, "self-exile")
    assert(ReferenceAid.actions("self-exile").text
      .startsWith("As a minor action, you may give [favor]"))

  test("Explore opens at its entry with its whole text"):
    assertEquals(ReferenceAid.actions("explore").anchor, "action-explore")
    assert(ReferenceAid.actions("explore").text
      .contains("Explore works like a Recover action"))

  test("the role's aid is the Citizenship section, named as it is headed"):
    assertEquals(ReferenceAid.citizenship, ReferenceAid(
      "Laws and Restrictions of Citizenship", "citizenship", "citizenship"))
    assertEquals(ReferenceText.sections.find(_.anchor == "citizenship")
      .map(_.heading), Some(ReferenceAid.citizenship.text))
```

- [ ] **Step 2: Write the failing coverage suite**

Create `src/test/scala/distantlands/gameplay/phases/ActOffersReferenceSuite.scala`:

```scala
package distantlands.gameplay.phases

import distantlands.model.ActionRef
import distantlands.protocol.reference.ReferenceAid

/** Every action the Act menu offers has reference text for its `?`
  * (player aid design, "Testing"), so an action added later without it
  * fails the build. Place on banner is a power printed on the banner, and
  * has none. */
class ActOffersReferenceSuite extends munit.FunSuite:
  private val offered = ActOffers.all.map(_.ref.key)

  test("every major and minor action has reference text, except Place " +
      "on banner"):
    assertEquals(offered.filterNot(_ == ActionRef.PlaceBannerResource.key)
      .filterNot(ReferenceAid.actions.contains), Vector.empty)
    assert(!ReferenceAid.actions.contains(ActionRef.PlaceBannerResource.key))

  test("the aid names only options the Act menu offers"):
    assertEquals(ReferenceAid.actions.keySet -- offered.toSet, Set.empty)
```

- [ ] **Step 3: Run both to verify they fail**

Run: `./sbtw "testOnly distantlands.protocol.reference.ReferenceAidSuite distantlands.gameplay.phases.ActOffersReferenceSuite"`
Expected: compile errors, "Not found: ReferenceAid" and "value body is not
a member of object ReferenceText".

- [ ] **Step 4: Add `body` to `ReferenceText`**

In `ReferenceText.scala`, after `def texts`, add:

```scala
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
```

- [ ] **Step 5: Create `ReferenceAid`**

Create `shared/src/main/scala/distantlands/protocol/reference/ReferenceAid.scala`:

```scala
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
```

- [ ] **Step 6: Run both suites to verify they pass**

Run: `./sbtw "testOnly distantlands.protocol.reference.* distantlands.gameplay.phases.ActOffersReferenceSuite"`
Expected: PASS, all of ReferenceTextSuite, ReferenceAidSuite and
ActOffersReferenceSuite, no warnings.

- [ ] **Step 7: Record rulings R6 and R7**

Append to
`docs/superpowers/specs/2026-11/2026-11-28-player-aid-implementation-rulings.md`,
in the file's existing format:

```markdown

**R6. Where a `?` opens.**
Decision: Campaign's, Recover's and Challenge's `?` open at their full
sections; each other major action's opens at its entry; each minor
action's opens at the Minor actions section; Transfer warbands' and Exile
yourself's open at the Warband Transfers and Self-Exile laws.
Reason: those three notes end "Click ? for the full rules.", so the click
must land on the full rules; a minor clause lives in the section's one
paragraph; the two Imperial actions have no entries of their own.

**R7. Glyphs in a hover note.**
Decision: `HoverTip.setMarkup` marks a note as card markup, which the tip
draws through `RulesTextRenderer.rich`; every other note stays plain text.
Reason: the spec draws a `?` note's icons as glyphs, and the tip drew
only text.
```

- [ ] **Step 8: Commit**

```bash
git add shared/src/main/scala/distantlands/protocol/reference/ReferenceText.scala shared/src/main/scala/distantlands/protocol/reference/ReferenceAid.scala shared/src/test/scala/distantlands/protocol/reference/ReferenceAidSuite.scala src/test/scala/distantlands/gameplay/phases/ActOffersReferenceSuite.scala docs/superpowers/specs/2026-11/2026-11-28-player-aid-implementation-rulings.md
git commit -m "feat(reference): give each action's ? its note and anchor

ReferenceAid maps every Act menu option to the card text its ? shows and
where the Reference panel opens, derived from ReferenceText. A JVM suite
fails the build when an offered action has no aid.

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 2: Hover notes drawn as card markup

**Files:**
- Modify: `frontend/src/main/scala/distantlands/frontend/HoverTip.scala`
- Test: `frontend/src/test/scala/distantlands/frontend/HoverTipSuite.scala`

**Interfaces:**
- Consumes: `RulesTextRenderer.rich(value: String, into: dom.Element)`
  (slice 1).
- Produces: `HoverTip.MarkupAttribute: String` (`"data-tip-markup"`) and
  `HoverTip.setMarkup(target: dom.Element, markup: String): Unit`.
  `HoverTip.set` clears the markup mark.

- [ ] **Step 1: Write the failing tests**

Add to `HoverTipSuite`, after the first test:

```scala
  fixture.test("a markup note draws its glyphs and emphasis") { page =>
    val control = ServerUiSupport.button("?", "")
    HoverTip.setMarkup(control, "Gain [favor] per **matching** adviser.")
    page.mount.appendChild(control)
    pointer("pointerover", control)
    page.elapse()
    val shown = page.tip.getOrElse(fail("no tip"))
    assertEquals(shown.textContent, "Gain  per matching adviser.")
    assertEquals(Dom.all(shown, ".token-glyph")
      .map(_.getAttribute("aria-label")), Vector("favor"))
    assertEquals(Dom.all(shown, "strong").map(_.textContent),
      Vector("matching"))
  }

  fixture.test("a plain note after a markup note is plain text again") {
    page =>
      val rich = ServerUiSupport.button("?", "")
      HoverTip.setMarkup(rich, "Gain [favor].")
      page.mount.appendChild(rich)
      val plain = page.noted("Recover", "Needs [favor]")
      pointer("pointerover", rich)
      page.elapse()
      pointer("pointerout", rich, related = Some(plain))
      pointer("pointerover", plain)
      page.elapse()
      val shown = page.tip.getOrElse(fail("no tip"))
      assertEquals(shown.textContent, "Needs [favor]")
      assertEquals(Dom.all(shown, ".token-glyph"), Vector.empty)
      HoverTip.set(rich, "plain now")
      assert(!rich.hasAttribute(HoverTip.MarkupAttribute))
  }
```

- [ ] **Step 2: Run them to verify they fail**

Run: `./sbtw "frontend/testOnly distantlands.frontend.HoverTipSuite"`
Expected: compile errors, "value setMarkup is not a member of object
HoverTip" and "value MarkupAttribute is not a member".

- [ ] **Step 3: Implement**

In `HoverTip.scala`, in `show`, replace

```scala
      val face = tip.getOrElse(create())
      face.textContent = text
```

with

```scala
      val face = tip.getOrElse(create())
      if target.hasAttribute(MarkupAttribute) then
        face.textContent = ""
        RulesTextRenderer.rich(text, face)
      else face.textContent = text
```

In `object HoverTip`, after `val Attribute = "data-tip"`, add:

```scala
  /** Marks a note as card markup, drawn with its glyphs and emphasis. */
  val MarkupAttribute = "data-tip-markup"
```

Replace `set` with:

```scala
  /** Gives `target` the hover note `text`, as plain text. */
  def set(target: dom.Element, text: String): Unit =
    target.setAttribute(Attribute, text)
    target.removeAttribute(MarkupAttribute)

  /** Gives `target` the hover note `markup`: card markup (`**bold**`,
    * `_italic_`, `[token]`), drawn as the Reference panel draws it
    * (player aid design, implementation ruling R7). */
  def setMarkup(target: dom.Element, markup: String): Unit =
    set(target, markup)
    target.setAttribute(MarkupAttribute, "")
```

Update the class doc comment's first paragraph to add one sentence: "A
note set with `setMarkup` is card markup, drawn with its glyphs."

- [ ] **Step 4: Run the tests to verify they pass**

Run: `./sbtw "frontend/testOnly distantlands.frontend.HoverTipSuite"`
Expected: PASS, every test, no warnings.

- [ ] **Step 5: Run the frontend suite**

Run: `./sbtw "frontend/test"`
Expected: PASS, 0 failures.

- [ ] **Step 6: Commit**

```bash
git add frontend/src/main/scala/distantlands/frontend/HoverTip.scala frontend/src/test/scala/distantlands/frontend/HoverTipSuite.scala
git commit -m "feat(hover): draw a note as card markup when asked

HoverTip.setMarkup marks a note as card markup, which the tip draws with
its glyphs and emphasis. Plain notes are unchanged.

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 3: `PlayerAid`, the Settings switch, and the shell's slot

**Files:**
- Create: `frontend/src/main/scala/distantlands/frontend/PlayerAid.scala`
- Create: `frontend/src/test/scala/distantlands/frontend/PlayerAidSuite.scala`
- Modify: `frontend/src/main/scala/distantlands/frontend/SettingsDialog.scala`
- Modify: `frontend/src/main/scala/distantlands/frontend/GameTableShell.scala`
  (after `headerControls.appendChild(settings.toggle)`, about line 203;
  and `dispose`, about line 315)
- Modify: `frontend/src/main/scala/distantlands/frontend/Main.scala:16`
- Modify: `frontend/src/main/scala/distantlands/frontend/ServerModeUi.scala:36`
- Test: `frontend/src/test/scala/distantlands/frontend/SettingsDialogSuite.scala`

**Interfaces:**
- Consumes: `ReferenceAid` (Task 1); `HoverTip.setMarkup` (Task 2);
  `ReferencePanel.open(anchor: Option[String], origin: dom.html.Element)`
  (slice 1); `ChronicleStorage`, `MemoryChronicleStorage` (existing).
- Produces:
  - `PlayerAid.PreferenceKey: String` (`"distantlands.player-aid"`)
  - `PlayerAid.start(browser: Option[ChronicleStorage]): Unit`
  - `PlayerAid.enabled: Boolean`, `PlayerAid.setEnabled(value: Boolean): Unit`
  - `PlayerAid.onChange(value: () => Unit): Unit`
  - `PlayerAid.onOpen(value: (String, dom.html.Element) => Unit): Unit`,
    `PlayerAid.open(anchor: String, origin: dom.html.Element): Unit`,
    `PlayerAid.clear(): Unit`
  - `PlayerAid.button(name: String, aid: ReferenceAid): dom.html.Button`:
    class `aid-button`, text "?", `aria-label` `name`, markup note
    `aid.text`; a click opens `aid.anchor` and does not bubble.
  - `PlayerAid.reset(): Unit`, for suites.
  - The Settings dialog's Game art switch gains the class
    `setting-switch-art`; the new switch has `setting-switch-aid`.

- [ ] **Step 1: Write the failing `PlayerAidSuite`**

Create `frontend/src/test/scala/distantlands/frontend/PlayerAidSuite.scala`:

```scala
package distantlands.frontend

import distantlands.protocol.reference.ReferenceAid
import org.scalajs.dom

/** The player aid's preference, its slot and its `?` (player aid design,
  * "The Player aid setting" and "The `?` buttons"). Runs under jsdom. */
class PlayerAidSuite extends munit.FunSuite:
  override def afterEach(context: AfterEach): Unit = PlayerAid.reset()

  test("the aid is on by default, with no store or an empty one"):
    assert(PlayerAid.enabled)
    PlayerAid.start(None)
    assert(PlayerAid.enabled)
    PlayerAid.start(Some(new MemoryChronicleStorage()))
    assert(PlayerAid.enabled)

  test("a stored off turns it off; anything else leaves it on"):
    PlayerAid.start(Some(new MemoryChronicleStorage(
      Map(PlayerAid.PreferenceKey -> "off"))))
    assert(!PlayerAid.enabled)
    PlayerAid.start(Some(new MemoryChronicleStorage(
      Map(PlayerAid.PreferenceKey -> "maybe"))))
    assert(PlayerAid.enabled)

  test("flipping it saves the preference and tells the listener"):
    val store = new MemoryChronicleStorage()
    PlayerAid.start(Some(store))
    var told = 0
    PlayerAid.onChange(() => told += 1)
    PlayerAid.setEnabled(false)
    assertEquals(store.read(PlayerAid.PreferenceKey), Some("off"))
    assert(!PlayerAid.enabled)
    PlayerAid.setEnabled(true)
    assertEquals(store.read(PlayerAid.PreferenceKey), Some("on"))
    assertEquals(told, 2)

  test("a ? is named, carries its note as markup, and opens its anchor " +
      "without reaching what holds it"):
    var opened = Vector.empty[(String, dom.html.Element)]
    PlayerAid.onOpen((anchor, origin) => opened :+= (anchor, origin))
    val holder = dom.document.createElement("div")
    var bubbled = false
    holder.addEventListener("click", (_: dom.Event) => bubbled = true)
    val ask = PlayerAid.button("Rules for Recover",
      ReferenceAid.actions("recover"))
    holder.appendChild(ask)
    dom.document.body.appendChild(holder)
    try
      assertEquals(ask.textContent, "?")
      assertEquals(ask.getAttribute("aria-label"), "Rules for Recover")
      assert(ask.classList.contains("aid-button"))
      assertEquals(ask.getAttribute(HoverTip.Attribute),
        ReferenceAid.actions("recover").text)
      assert(ask.hasAttribute(HoverTip.MarkupAttribute))
      assert(!ask.disabled)
      ask.click()
      assertEquals(opened, Vector(("recover", ask)))
      assert(!bubbled)
    finally holder.remove()

  test("with nothing registered a ? does nothing"):
    PlayerAid.clear()
    PlayerAid.button("Rules for Search", ReferenceAid.actions("search"))
      .click()
```

- [ ] **Step 2: Write the failing Settings and shell tests**

In `SettingsDialogSuite`:

1. Change `afterEach` to reset both:

```scala
  override def afterEach(context: AfterEach): Unit =
    GameArt.reset()
    PlayerAid.reset()
```

2. Change the `switch` helper's selector from `".setting-switch"` to
   `".setting-switch-art"`, and add:

```scala
  private def aidSwitch(browser: TestBrowser): dom.html.Button =
    one(browser.mount, ".setting-switch-aid").asInstanceOf[dom.html.Button]
```

3. Add these tests at the end of the suite:

```scala
  test("the Player aid switch follows Game art, on by default, with its " +
      "hint"):
    withShell() { browser =>
      toggle(browser).click()
      assertEquals(all(browser.mount, ".setting-switch-label")
        .map(_.textContent), Vector("Game art", "Player aid"))
      val aid = aidSwitch(browser)
      assertEquals(aid.getAttribute("role"), "switch")
      assertEquals(aid.getAttribute("aria-checked"), "true")
      assertEquals(one(aid, ".setting-switch-state").textContent, "On")
      assertEquals(aid.getAttribute("aria-describedby"), "player-aid-hint")
      assertEquals(one(browser.mount, "#player-aid-hint").textContent,
        "Rules notes beside each action. The Reference button stays.")
    }

  test("the Player aid switch saves the preference and redraws"):
    val store = new MemoryChronicleStorage()
    PlayerAid.start(Some(store))
    var redraws = 0
    PlayerAid.onChange(() => redraws += 1)
    withShell() { browser =>
      toggle(browser).click()
      aidSwitch(browser).click()
      assertEquals(store.read(PlayerAid.PreferenceKey), Some("off"))
      assertEquals(redraws, 1)
      assertEquals(aidSwitch(browser).getAttribute("aria-checked"), "false")
      assertEquals(one(aidSwitch(browser), ".setting-switch-state")
        .textContent, "Off")
      aidSwitch(browser).click()
      assertEquals(store.read(PlayerAid.PreferenceKey), Some("on"))
      assertEquals(redraws, 2)
      assertEquals(aidSwitch(browser).getAttribute("aria-checked"), "true")
    }

  test("a stored off shows the switch off"):
    PlayerAid.start(Some(new MemoryChronicleStorage(
      Map(PlayerAid.PreferenceKey -> "off"))))
    withShell() { browser =>
      toggle(browser).click()
      assertEquals(aidSwitch(browser).getAttribute("aria-checked"), "false")
    }

  test("a ? opens the Reference panel at its anchor through the shell, " +
      "and the Reference button stays with Player aid off"):
    PlayerAid.setEnabled(false)
    withShell() { browser =>
      assertEquals(all(browser.mount, ".reference-toggle").size, 1)
      val ask = PlayerAid.button("Rules for Recover",
        distantlands.protocol.reference.ReferenceAid.actions("recover"))
      browser.mount.appendChild(ask)
      ask.click()
      assert(!one(browser.mount, ".reference-panel").hasAttribute("hidden"))
      assertEquals(dom.document.activeElement.textContent, "Recover")
    }
```

- [ ] **Step 3: Run them to verify they fail**

Run: `./sbtw "frontend/testOnly distantlands.frontend.PlayerAidSuite distantlands.frontend.SettingsDialogSuite"`
Expected: compile error, "Not found: PlayerAid".

- [ ] **Step 4: Create `PlayerAid`**

Create `frontend/src/main/scala/distantlands/frontend/PlayerAid.scala`:

```scala
package distantlands.frontend

import distantlands.protocol.reference.ReferenceAid
import org.scalajs.dom

/** The table's player aid (player aid design, "The Player aid setting"
  * and "The `?` buttons"): whether the `?` buttons are drawn, the slot
  * they open the Reference panel through, and the `?` itself.
  *
  * One object, as `GameArt` is: the `?` buttons are drawn by renderers
  * that carry no session. The preference lives in `localStorage`, and
  * `onChange`'s listener redraws the table when it flips. The action panel
  * and the player areas are rebuilt on every snapshot and cannot own the
  * panel, so a `?` asks whatever `GameTableShell` registered, as the
  * Chronicle Details button asks `ChronicleDetails`.
  */
private[frontend] object PlayerAid:
  /** The preference's `localStorage` key; "off" turns the aid off, and
    * anything else, or nothing, leaves it on. */
  val PreferenceKey = "distantlands.player-aid"

  private var storage: ChronicleStorage = new MemoryChronicleStorage()
  private var on = true
  private var listener: () => Unit = () => ()
  private var handler = Option.empty[(String, dom.html.Element) => Unit]

  /** Reads the preference from `browser`, or keeps it for the page alone
    * when the browser stores nothing. */
  def start(browser: Option[ChronicleStorage]): Unit =
    storage = browser.getOrElse(new MemoryChronicleStorage())
    on = !storage.read(PreferenceKey).contains("off")

  def enabled: Boolean = on

  /** Saves the preference and tells the listener, which redraws the table.
    * The switch holds for the page even when the browser refuses to store
    * it. */
  def setEnabled(value: Boolean): Unit =
    on = value
    storage.write(PreferenceKey, if value then "on" else "off")
    listener()

  def onChange(value: () => Unit): Unit = listener = value

  def onOpen(value: (String, dom.html.Element) => Unit): Unit =
    handler = Some(value)

  def clear(): Unit = handler = None

  /** Opens the Reference panel at `anchor`; closing it returns focus to
    * `origin`. */
  def open(anchor: String, origin: dom.html.Element): Unit =
    handler.foreach(_(anchor, origin))

  /** A `?` named `name` for `aid`: its hover note is the aid's text, drawn
    * with its glyphs, and a click opens the Reference panel at the aid's
    * anchor. It is never withheld, since reading the rules is never
    * refused, and its click stops here, so a player area that answers a
    * click does not take it too. */
  def button(name: String, aid: ReferenceAid): dom.html.Button =
    val control = ServerUiSupport.button("?", "aid-button")
    control.setAttribute("aria-label", name)
    HoverTip.setMarkup(control, aid.text)
    control.addEventListener("click", (event: dom.Event) => {
      event.stopPropagation()
      open(aid.anchor, control)
    })
    control

  /** Back to a page that has asked for nothing, for the suites. */
  def reset(): Unit =
    storage = new MemoryChronicleStorage()
    on = true
    listener = () => ()
    handler = None
```

- [ ] **Step 5: Add the switch to `SettingsDialog`**

1. Give the Game art switch its own class: change
   `button("", "setting-switch")` to
   `button("", "setting-switch setting-switch-art")`.
2. After `content.appendChild(setting)`, add:

```scala
  // Player aid (player aid design, "The Player aid setting"), built as
  // Game art is, and never withheld.
  private val aid = button("", "setting-switch setting-switch-aid")
  aid.setAttribute("role", "switch")
  aid.setAttribute("aria-describedby", "player-aid-hint")
  aid.appendChild(text("span", "setting-switch-label", "Player aid"))
  private val aidState = text("span", "setting-switch-state", "On")
  aidState.setAttribute("aria-hidden", "true")
  aid.appendChild(aidState)
  private val aidHint = text("p", "setting-hint", SettingsDialog.AidHint)
  aidHint.id = "player-aid-hint"
  private val aidSetting = element("div", "setting")
  Vector(aid, aidHint).foreach(aidSetting.appendChild)
  content.appendChild(aidSetting)
```

3. At the end of `refresh()`, add:

```scala
    aid.setAttribute("aria-checked", PlayerAid.enabled.toString)
    aidState.textContent = if PlayerAid.enabled then "On" else "Off"
```

4. After `art.onclick = ...`, add:

```scala
  // Saves the preference and redraws the table, which hides or shows
  // every `?`; the direct refresh covers a page with no table to redraw.
  aid.onclick = _ =>
    PlayerAid.setEnabled(!PlayerAid.enabled)
    refresh()
```

5. In `object SettingsDialog`, add:

```scala
  val AidHint = "Rules notes beside each action. The Reference button stays."
```

6. Change the class doc comment's "It holds one switch, Game art." to "It
   holds two switches, Game art and Player aid."

- [ ] **Step 6: Wire the shell, `Main` and `ServerModeUi`**

In `GameTableShell.scala`, after
`if developmentTools then headerControls.appendChild(devToggle)`, add:

```scala
  // A `?` beside an action or a role opens the Reference panel at its
  // rules (player aid design, "The `?` buttons").
  PlayerAid.onOpen((anchor, origin) => reference.open(Some(anchor), origin))
```

In `dispose()`, after `ChronicleDetails.clear()`, add
`PlayerAid.clear()`.

In `Main.scala`, after `GameArt.start(transport, ChronicleStorage.browser)`,
add:

```scala
    PlayerAid.start(ChronicleStorage.browser)
```

In `ServerModeUi.scala`, after
`GameArt.onChange(() => screen.render())`, add:

```scala
    // The Player aid switch redraws the table, showing or hiding each `?`.
    PlayerAid.onChange(() => screen.render())
```

- [ ] **Step 7: Run the tests to verify they pass**

Run: `./sbtw "frontend/testOnly distantlands.frontend.PlayerAidSuite distantlands.frontend.SettingsDialogSuite"`
Expected: PASS, every test, no warnings.

- [ ] **Step 8: Run the frontend suite**

Run: `./sbtw "frontend/test"`
Expected: PASS, 0 failures. If another suite selected `.setting-switch`
with `one`, point it at `.setting-switch-art`.

- [ ] **Step 9: Commit**

```bash
git add frontend/src/main/scala/distantlands/frontend/PlayerAid.scala frontend/src/test/scala/distantlands/frontend/PlayerAidSuite.scala frontend/src/main/scala/distantlands/frontend/SettingsDialog.scala frontend/src/main/scala/distantlands/frontend/GameTableShell.scala frontend/src/main/scala/distantlands/frontend/Main.scala frontend/src/main/scala/distantlands/frontend/ServerModeUi.scala frontend/src/test/scala/distantlands/frontend/SettingsDialogSuite.scala
git commit -m "feat(player-aid): the Player aid switch and the ? that opens the panel

PlayerAid holds the preference, stored as Game art's is, and the slot a ?
opens the Reference panel through. Settings gains a Player aid switch,
on by default, which redraws the table.

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 4: The `?` beside each action in the action panel

**Files:**
- Modify: `frontend/src/main/scala/distantlands/frontend/MenuPanel.scala`
- Test: `frontend/src/test/scala/distantlands/frontend/MenuPanelSuite.scala`
- Modify: `frontend/styles.css` (after `.action-option { margin: 4px 0; }`,
  about line 1829; the `@media (pointer: coarse)` block, about line 2952)
- Create: `src/test/scala/distantlands/server/StylesheetPlayerAidSuite.scala`

**Interfaces:**
- Consumes: `ReferenceAid.actions` (Task 1); `PlayerAid.enabled`,
  `PlayerAid.button`, `PlayerAid.onOpen`, `PlayerAid.reset`,
  `PlayerAid.setEnabled` (Task 3); `HoverTip.Attribute`,
  `HoverTip.MarkupAttribute` (Task 2).
- Produces: a row holding a `?` carries the class `action-option-aided`;
  CSS for `.aid-button`.

- [ ] **Step 1: Write the failing `MenuPanelSuite` tests**

In `MenuPanelSuite`:

1. Add `import distantlands.protocol.reference.ReferenceAid` and
   `override def afterEach(context: AfterEach): Unit = PlayerAid.reset()`.
2. Give `draw` a `canControl` parameter:

```scala
  private def draw(options: Vector[DecisionOptionState],
      ui: RecordingControls = new RecordingControls(),
      canControl: Boolean = true): dom.Element =
```

   and pass `canControl = canControl` to `MenuPanel.render` in place of
   `canControl = true`.
3. Add:

```scala
  private def asks(panel: dom.Element): Vector[String] =
    all(panel, ".aid-button").map(_.getAttribute("aria-label"))

  test("major and minor actions get a ?, after their own button"):
    val panel = draw(Vector(search, recover, peek, power, flame, ending))
    assertEquals(asks(panel), Vector("Rules for Search",
      "Rules for Recover", "Rules for Peek at relics at your site"))
    val row = all(panel, ".action-option").head
    assert(row.classList.contains("action-option-aided"))
    assert(row.firstElementChild.classList.contains("menu-option"))
    assert(row.lastElementChild.classList.contains("aid-button"))

  test("powers, the unheaded band and the ending get no ?, whatever " +
      "their ids"):
    val unheaded = button("search", "Search", "other")
    val closing = button("recover", "End Act and Rest", "ending")
    assertEquals(asks(draw(Vector(unheaded, power, flame, closing))),
      Vector.empty)
    assert(!all(draw(Vector(power, ending)), ".action-option")
      .exists(_.classList.contains("action-option-aided")))

  test("Place on banner, and an option the reference does not know, get " +
      "no ?"):
    val banner = button("place-banner-resource",
      "Place favor or secrets on a banner", "minor")
    val unknown = button("take-wealth", "Take wealth", "major")
    assertEquals(asks(draw(Vector(banner, unknown, ending))), Vector.empty)

  test("the ? note is the card's text drawn as markup; Campaign's points " +
      "to the full rules"):
    val campaign = button("campaign", "Campaign", "major", Some("2 Supply"))
    val aid = Dom.one(draw(Vector(campaign, ending)), ".aid-button")
    assertEquals(aid.getAttribute(HoverTip.Attribute),
      ReferenceAid.actions("campaign").text)
    assert(aid.hasAttribute(HoverTip.MarkupAttribute))
    assert(aid.getAttribute(HoverTip.Attribute)
      .endsWith("Click ? for the full rules."))

  test("both Trade buttons give the Trade note"):
    val favor = button("trade.favor", "Trade for favor", "major")
    val secret = button("trade.secret", "Trade for secrets", "major")
    val notes = all(draw(Vector(favor, secret, ending)), ".aid-button")
      .map(_.getAttribute(HoverTip.Attribute))
    assertEquals(notes, Vector.fill(2)(ReferenceAid.actions("trade.favor")
      .text))

  test("a withheld option keeps its reason, and its ? still opens the " +
      "panel"):
    var opened = Vector.empty[(String, String)]
    PlayerAid.onOpen((anchor, origin) =>
      opened :+= (anchor, origin.getAttribute("aria-label")))
    val panel = draw(Vector(recover, ending))
    val choose = all(panel, ".menu-option").head
    assertEquals(choose.getAttribute(HoverTip.Attribute),
      "Needs 1 Supply; you have 0")
    assertEquals(choose.getAttribute("aria-disabled"), "true")
    click(Dom.one(panel, ".aid-button"))
    assertEquals(opened, Vector(("recover", "Rules for Recover")))

  test("a ? still opens the panel when the player cannot act"):
    var opened = Vector.empty[String]
    PlayerAid.onOpen((anchor, _) => opened :+= anchor)
    val panel = draw(Vector(search, ending), canControl = false)
    assert(all(panel, ".menu-option").head
      .asInstanceOf[dom.html.Button].disabled)
    val aid = Dom.one(panel, ".aid-button").asInstanceOf[dom.html.Button]
    assert(!aid.disabled)
    click(aid)
    assertEquals(opened, Vector("action-search"))

  test("with Player aid off, no ? is drawn"):
    PlayerAid.setEnabled(false)
    val panel = draw(Vector(search, recover, peek, ending))
    assertEquals(asks(panel), Vector.empty)
    assert(!all(panel, ".action-option")
      .exists(_.classList.contains("action-option-aided")))
```

- [ ] **Step 2: Write the failing stylesheet suite**

Create `src/test/scala/distantlands/server/StylesheetPlayerAidSuite.scala`:

```scala
package distantlands.server

/** The `?`'s styles (player aid design, "The `?` buttons"): a row that
  * holds one lays the two buttons side by side, the `?` meets the touch
  * floor on a coarse pointer, and beside a role it takes no separator. */
class StylesheetPlayerAidSuite extends StylesheetText:
  /** The body of the coarse-pointer block. */
  private def coarse: String =
    val at = css.indexOf("@media (pointer: coarse) {")
    assert(at >= 0, "no coarse-pointer block")
    css.substring(at, css.indexOf("\n}", at))

  test("a row with a ? lays its buttons side by side"):
    val row = rule(".action-option-aided")
    assert(row.contains("display: flex;"), row)
    assert(row.contains("align-items: center;"), row)

  test("the ? meets the 44px floor on a coarse pointer"):
    assert(coarse.contains(".aid-button"), coarse)
    assert(rule(".aid-button").contains("min-height: 30px;"))
```

If `StylesheetText.rule` does not match a selector at the start of a
line followed by " {", read its doc comment and write the selectors to fit
it; do not change the trait.

- [ ] **Step 3: Run them to verify they fail**

Run: `./sbtw "frontend/testOnly distantlands.frontend.MenuPanelSuite"`
Expected: the new tests FAIL (no `.aid-button`).

Run: `./sbtw "testOnly distantlands.server.StylesheetPlayerAidSuite"`
Expected: FAIL, "no rule .action-option-aided".

- [ ] **Step 4: Draw the `?` in `MenuPanel`**

1. Add `import distantlands.protocol.reference.ReferenceAid`.
2. Change `control`'s signature to

```scala
    def control(option: DecisionOptionState, style: String,
        aided: Boolean = false): dom.Element =
```

3. Replace

```scala
      row.appendChild(choose)
      WalkerPanelSupport.withholds(choose, option)
      row
```

with

```scala
      row.appendChild(choose)
      WalkerPanelSupport.withholds(choose, option)
      // The action's rules, beside it (player aid design, "The `?`
      // buttons"): only a major or minor action the reference covers,
      // and only while Player aid is on.
      if aided && PlayerAid.enabled then
        ReferenceAid.actions.get(option.id).foreach { aid =>
          row.classList.add("action-option-aided")
          row.appendChild(PlayerAid.button(s"Rules for ${option.label}", aid))
        }
      row
```

4. In `group`, replace
   `members.foreach(option => section.appendChild(control(option, "")))`
   with

```scala
        val aided = key == "major" || key == "minor"
        members.foreach(option =>
          section.appendChild(control(option, "", aided)))
```

- [ ] **Step 5: Style it**

In `frontend/styles.css`, after `.action-option { margin: 4px 0; }`, add:

```css
/* An action and its rules note share a row, the note's `?` after the
   action's own button (player aid design, "The `?` buttons"). */
.action-option-aided { display: flex; align-items: center; gap: 6px; }
.aid-button { flex: none; color: #e8d9bb; background: var(--raised);
  border: 1px solid var(--brass-line); border-radius: 999px;
  min-width: 30px; min-height: 30px; padding: 0 8px; font-size: .78rem;
  font-weight: 700; line-height: 1; }
.aid-button:hover { border-color: var(--cream-bright);
  background: var(--pressed); }
```

In the `@media (pointer: coarse)` block, add `.aid-button` to the first
selector list, after `.reference-toggle, .reference-close,`.

- [ ] **Step 6: Run the tests to verify they pass**

Run: `./sbtw "frontend/testOnly distantlands.frontend.MenuPanelSuite"`
Expected: PASS, every test.

Run: `./sbtw "testOnly distantlands.server.StylesheetPlayerAidSuite"`
Expected: PASS.

- [ ] **Step 7: Run the suites**

Run: `./sbtw "frontend/test"` and `./sbtw "testOnly *Stylesheet*"`
Expected: PASS, 0 failures, no warnings.

- [ ] **Step 8: Commit**

```bash
git add frontend/src/main/scala/distantlands/frontend/MenuPanel.scala frontend/src/test/scala/distantlands/frontend/MenuPanelSuite.scala frontend/styles.css src/test/scala/distantlands/server/StylesheetPlayerAidSuite.scala
git commit -m "feat(player-aid): a ? beside each major and minor action

Each action the reference covers gets a ? after its button: its hover
gives the card's text, and a click opens the Reference panel there. It
works when the action is withheld and when the player cannot act.

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 5: The `?` beside an Imperial role

**Files:**
- Modify: `frontend/src/main/scala/distantlands/frontend/WorldBoardRenderer.scala:58`
- Test: `frontend/src/test/scala/distantlands/frontend/PlayerBoardSuite.scala`
- Modify: `frontend/styles.css` (after
  `.player-identity > .player-first-badge::before { content: none; }`,
  about line 1961; the coarse-pointer block)
- Modify: `src/test/scala/distantlands/server/StylesheetPlayerAidSuite.scala`

**Interfaces:**
- Consumes: `ReferenceAid.citizenship` (Task 1); `PlayerAid.enabled`,
  `PlayerAid.button`, `PlayerAid.onOpen`, `PlayerAid.reset`,
  `PlayerAid.setEnabled` (Task 3); `RoleText.imperial` (existing).
- Produces: nothing later tasks use.

- [ ] **Step 1: Write the failing tests**

In `PlayerBoardSuite`, add
`import distantlands.protocol.reference.ReferenceAid`,
`import distantlands.frontend.Dom.click` (merge it into the existing
`Dom` import), and
`override def afterEach(context: AfterEach): Unit = PlayerAid.reset()`.
Then add:

```scala
  /** Red an Exile, Blue the Chancellor and Purple a Citizen, as the
    * players pane renders them for red. */
  private def renderRoles(): dom.Element =
    WorldBoardRenderer.playerBoards(TestProjections.actingProjection(
      players = Vector(redExile,
        GamePlayer("blue", "Blue", "Chancellor", PlayerColor.Blue),
        GamePlayer("purple", "Purple", "Citizen", PlayerColor.Purple))),
      "red")

  private def rolesAsk(node: dom.Element, id: String): Vector[dom.Element] =
    all(identityOf(node, id), ".aid-button")

  test("a Citizen's and the Chancellor's role get a ? after it; an " +
      "Exile's does not"):
    val node = renderRoles()
    assertEquals(rolesAsk(node, "red"), Vector.empty)
    Vector("blue", "purple").foreach { id =>
      val asks = rolesAsk(node, id)
      assertEquals(asks.map(_.getAttribute("aria-label")),
        Vector("Laws and Restrictions of Citizenship"), id)
      assertEquals(asks.map(_.getAttribute(HoverTip.Attribute)),
        Vector("Laws and Restrictions of Citizenship"), id)
      assert(asks.head.previousElementSibling.classList
        .contains("player-role"), id)
    }

  test("the role's ? opens the Citizenship section"):
    var opened = Vector.empty[String]
    PlayerAid.onOpen((anchor, _) => opened :+= anchor)
    click(rolesAsk(renderRoles(), "blue").head)
    assertEquals(opened, Vector(ReferenceAid.citizenship.anchor))
    assertEquals(opened, Vector("citizenship"))

  test("with Player aid off, no role gets a ?"):
    PlayerAid.setEnabled(false)
    assertEquals(all(renderRoles(), ".aid-button"), Vector.empty)
```

In `StylesheetPlayerAidSuite`, add:

```scala
  test("beside a role the ? takes no separator, and a finger still gets " +
      "44px"):
    assert(css.contains(
      ".player-identity > .aid-button::before { content: none; }"))
    assert(coarse.contains(".player-identity > .aid-button"), coarse)
```

- [ ] **Step 2: Run them to verify they fail**

Run: `./sbtw "frontend/testOnly distantlands.frontend.PlayerBoardSuite"`
Expected: the three new tests FAIL (no `.aid-button` in an identity).

Run: `./sbtw "testOnly distantlands.server.StylesheetPlayerAidSuite"`
Expected: the new test FAILS.

- [ ] **Step 3: Draw it**

In `WorldBoardRenderer.scala`, add
`import distantlands.protocol.reference.ReferenceAid`, and after

```scala
      identity.appendChild(RoleText.span(player.role, "player-role"))
```

add:

```scala
      // The laws an Imperial lives under (player aid design, "The `?`
      // beside an Imperial role"), before the First Player badge.
      if RoleText.imperial(player.role) && PlayerAid.enabled then
        identity.appendChild(PlayerAid.button(
          ReferenceAid.citizenship.text, ReferenceAid.citizenship))
```

- [ ] **Step 4: Style it**

In `frontend/styles.css`, after
`.player-identity > .player-first-badge::before { content: none; }`, add:

```css
/* The role's `?` belongs to the role, as the badge does: no separator,
   and small enough to keep the strip one line (player aid design). */
.player-identity > .aid-button::before { content: none; }
.player-identity > .aid-button { align-self: center; min-width: 22px;
  min-height: 22px; padding: 0 6px; font-size: .72rem; }
```

In the `@media (pointer: coarse)` block, after the first rule, add:

```css
  .player-identity > .aid-button { min-width: 44px; min-height: 44px; }
```

- [ ] **Step 5: Run the tests to verify they pass**

Run: `./sbtw "frontend/testOnly distantlands.frontend.PlayerBoardSuite"`
and `./sbtw "testOnly distantlands.server.StylesheetPlayerAidSuite"`
Expected: PASS.

- [ ] **Step 6: Run the suites**

Run: `./sbtw "frontend/test"`, `./sbtw "testOnly *Stylesheet*"` and
`./sbtw "frontend/fastLinkJS"`.
Expected: PASS, 0 failures; the link succeeds.

- [ ] **Step 7: Commit**

```bash
git add frontend/src/main/scala/distantlands/frontend/WorldBoardRenderer.scala frontend/src/test/scala/distantlands/frontend/PlayerBoardSuite.scala frontend/styles.css src/test/scala/distantlands/server/StylesheetPlayerAidSuite.scala
git commit -m "feat(player-aid): a ? beside each Imperial role

A Citizen's and the Chancellor's role get a ? that opens the Laws and
Restrictions of Citizenship. An Exile's gets none.

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 6: Check it in a browser

**Files:** none changed unless the check finds a defect.

- [ ] **Step 1: Build and start a scratch server**

```bash
./sbtw "frontend/fastLinkJS"
```

Then, with Bash `run_in_background`, using a fresh empty folder in the
scratchpad:

```bash
./sbtw "runMain distantlands.server.DistantLandsServer --port 8081 --database-path <scratchpad>/scratch-db/dl"
```

Never use `preview_start`: it runs the main checkout's server on the live
database.

- [ ] **Step 2: Open a game and reach an Act menu**

In the built-in browser, open `http://localhost:8081/`, click "New
Chronicle", then "Create game". Play each seat's setup (open each seat with
`?mode=server&gameId=<id>&playerId=<seat>`) until a player's Act menu
shows Major actions and Minor actions.

- [ ] **Step 3: Check at desktop width**

- Each major and minor action has a `?` after its button, in the same
  row; Place on banner, Powers and End Act have none.
- Hovering a `?` shows the card's text with glyphs; Campaign's, Recover's
  and Challenge's end "Click ? for the full rules."
- Clicking a `?` opens the Reference panel at the matching heading
  (Recover at the Recover section, Search at its entry, Peek at Minor
  actions), and Close returns focus to the `?`, or to the Reference button
  if the menu has redrawn.
- A withheld action keeps its own hover reason; its `?` still opens the
  panel. On a seat that is not acting, the `?` still works.
- The Chancellor's and each Citizen's role has a `?` on the same line,
  with no separator dot before it; clicking it opens Laws and Restrictions
  of Citizenship and does not pick the player.
- Settings shows Player aid On; switching it Off removes every `?` at once
  and keeps the Reference button; reloading keeps it Off; switching it On
  brings them back.

- [ ] **Step 4: Check at 375px**

`resize_window` to the mobile preset and reload. Each `?` is at least
44px; an action's row does not overflow the panel; the players strip stays
usable. Reset to desktop afterwards.

- [ ] **Step 5: Fix what the check found**

Fix each defect in the file it belongs to, rerun the suites from Task 5
Step 6, and commit each fix with a message naming the defect. Record any
decision the spec does not settle as the next ruling in the rulings file.

- [ ] **Step 6: Stop the server**

Stop the background server task.
