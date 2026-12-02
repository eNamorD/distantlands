# Player Aid implementation rulings

Rulings made while the
[Player Aid design](2026-11-28-player-aid-design.md) was implemented, on
questions the design and its slice plans did not settle. Each entry gives
the question, the decision and the reason.

## Slice 1

**R1. Explore's wording.**
Decision: Explore says "populate it as described on the Imperial Maps
foundation" instead of the printed "on the back of this card".
Reason: the owner's instruction; the app has no card back.

**R2. Where Escape closes the Reference panel.**
Decision: Escape closes the panel only when focus is inside it, the same
scoping as SettingsDialog.
Reason: the panel is non-modal, so a document-level Escape would also close
it when the player presses Escape for the table's own menus and dialogs.

**R3. Which element the panel focuses.**
Decision: the panel focuses the first element with a tabindex attribute
(`hasAttribute("tabindex")`), not one whose `tabIndex == -1`.
Reason: browsers report -1 for every non-focusable element.

**R4. The reference folder and the ignore rule.**
Decision: `.gitignore` anchors the rule as `/reference/`.
Reason: the unanchored `reference/` rule, meant for the top-level folder of
source PDFs, also matched `shared/.../protocol/reference/` and its test
twin.

**R5. Rulebook pointers.**
Decision: Explore's "(rulebook page 9)" is set in italics, as Challenge's
"(rulebook page 32)" is.
Reason: the owner asked for the two to match; the reference cards italicise
theirs.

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
