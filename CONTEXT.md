# Distant Lands

A digital implementation of the board game Oath. Rulebook terms (site, adviser,
denizen, relic, Chronicle, campaign, recover) are defined with citations in
`docs/rules/glossary.yaml`; this file holds only the terms the code adds on top
of the rulebook.

## Language

### Walker

**Actor**:
The player a walk acts for: the actor of the queued entry it started from,
else the active player. It may be off turn, as in a queued follow-up such
as Sneak Attack's. The active player is the turn's player, whoever the walk
acts for.
_Avoid_: active player (that is the turn's player)

**Start selection**:
What the player chose when starting a procedure, such as the resource Trade
or Take Wealth is for, carried with the procedure from its start. A procedure
whose choices are all decisions takes none.
_Avoid_: start argument, start fact (the engine works that out)

**Start fact**:
Something the engine works out when a procedure starts and keeps until it
ends, because the walk itself changes it: Travel's starting site, once the
pawn has moved. The player never chooses it; a start selection is what the
player chose.
_Avoid_: start argument (that is the player's selection), pinned value

**Parked decision**:
A question the procedure walker has stopped on and is waiting for its owner
to answer, or, for a Negotiation deal or The Gathering's open question,
any of its co-owners. One walk is parked per game at a time. That park
usually holds one decision; a `Simultaneous` node holds one per player,
answered in any order, as the Throne's Citizenship offer does.
_Avoid_: pending decision, walker decision, park

**Phase menu**:
The parked decision over everything the active player may do now in Wake,
Act or Rest: each option starts one procedure, and the phase's ending is
always the last. The Act menu always asks. The Wake and Rest menus ask only
when more than the ending is available; otherwise the phase ends by itself.
_Avoid_: action list, phase controls, wake actions

**Form**:
The kind of answer a parked decision asks for: choose one, choose many, choose
an amount, partition, distribute, negotiate, gathering, or inspect. An
inspect shows cards in order and takes one answer, Done: it asks for
acknowledgement, not a choice. A parked decision has exactly one form. The
form determines what else the question carries: its options, its sections,
its slots, its cards, its bounds and the name of its confirm control.
_Avoid_: query type, decision type, panel type

**Surface**:
Where and how a viewer sees a parked decision: as a panel in the action pane,
or as clickable options (sites, cards, adviser slots) on the world board. A
viewer sees at most one surface for the parked decision. When the decision
awaits someone else, the status line names that player and the question.
_Avoid_: panel (a surface is one of the two kinds of panel), view, renderer

**Subject card**:
The card a parked decision is about, shown beside the question: the card being
placed, or the card a replacement would discard. A parked decision has zero or
more.
_Avoid_: context card, preview card, card in hand

**Roll feedback**:
The dice a parked decision shows beside itself: the faces rolled so far in one
pool, their score, and the target when the roll has one. A parked decision
declares at most one.
_Avoid_: roll outcome, difficulty, dice summary

**Answered options**:
The options already chosen at the parked decision when the same decision is
asked again in one action, such as the battle plans played so far this
Campaign.
_Avoid_: plans played (the panel heading, not the concept), history, answers

**Plan side**:
Which side of a Campaign a battle plan applies to: attack, defense, or both.
_Avoid_: badge, chip, colour, red/blue

**Board draft**:
The board options (sites, cards, adviser slots) a viewer has picked for the
parked decision and not yet confirmed, in the order picked. A choose-one
holds at most one pick. A viewer has at most one draft, and only for a
decision that asks to be confirmed.
_Avoid_: pending selection, staged choice, highlighted site

**Operation family**:
One sealed area of Oath's operation vocabulary, in its own file in `model`:
pieces, resources, cards, dice, the turn, or the Chronicle. `CoreOperation`
is the union of the families, so a match over it stays exhaustive, and a
new operation is a case of exactly one family.
_Avoid_: operation group (the operation codec's old name for it), operation category

### Note

**Note**:
One line of the Game Log in which a power, a game rule or a procedure says
what its own effect did: "Warning Signals: Blue redistributed their
warbands.", or "Mustered 2 warbands with Hearth" from the Muster procedure,
which writes no source. It is never text. It is an optional source, a key
and typed arguments, so a card it names still passes the log's knowledge
rule.
_Avoid_: log message, power text, log entry

**Note key**:
One line a power, a game rule or a procedure can write: its name and the
wording that renders it. The name is the wire spelling, journaled in
`LogNoted`, so a saved game's notes stay readable only while their keys
keep their names.
_Avoid_: note id, message key, line type

**Wording**:
The sentence a note key renders, as alternating text and argument slots. A
key carries its own, wherever it is declared: beside a power, beside a game
rule, or beside a procedure. The Game Log holds no sentence a key does not.
_Avoid_: template string, note text, format

**Declared set**:
Every key a power, a game rule or a procedure may write. Each owns a key it
defines itself, and borrows one defined in another object, which it must
declare too. A note whose key is outside its writer's declared set has no
wording to render.
_Avoid_: key list, note registry, declared keys list

**Note boundary**:
The line between what a procedure may declare and what the Game Log keeps. A
procedure declares what it did: a note key, its wording and typed
arguments, all `model` types. It never names how the line is laid out, so
not the kind, the depth, the section, the tag's anchor, the placement
order, covering, or whether a decision is narrated. Those live in
`application/gamelog`.
_Avoid_: layer rule, log boundary, gameplay/application split

### Consent

**Waivable power**:
A persistent power that restricts its ruler's enemies, whose ruler may
consent to a player ignoring it for one choice. A power worded "players" is
not one.
_Avoid_: optional power, consent power

**Granter**:
The player who may consent to a waivable power being ignored: the player who
rules it. Bandits, the Empire and nobody are never granters.
_Avoid_: ruler (the ruler may be bandits), owner

**Askable option**:
An option of a parked choose-one, or of a choose-many whose options a power
forbids one by one, blocked only by waivable powers whose granters are other
players, with nothing refused for it this turn, which a grant would open. An
option whose plan only a waivable operation restriction refuses (the Hall of
Ministers) is askable too. Choosing it asks the granters first. A grant
answers a choose-one with it, and only opens it in a choose-many.
_Avoid_: consent option, amber option

**Consent request**:
A player's ask, from an askable option, to the granters of the powers blocking
it. At most one waits at a time.
_Avoid_: consent prompt (that is what a granter sees)

**Consent answer**:
A granter's yes or no to a consent request, remembered for the rest of the
turn for its power, requester, decision and option, unless its granter
reconsiders it.
_Avoid_: consent, permission

**Reconsidering**:
A granter changing a consent answer they gave this turn, from a refusal to
a grant or back, while the answer is not locked.
_Avoid_: revoking, overriding

**Locked answer**:
A consent answer that cannot be reconsidered because the requester chose
the option it decided and that choice still stands. Undoing the choice
unlocks it.
_Avoid_: final answer, used consent

**Use mark**:
The record, kept in the game so that undo removes it, that a requester
chose an option on a granted consent request this turn. It is what locks
the answers about that option.
_Avoid_: lock flag

**Consent preference**:
A granter's private standing answer for one requester on one power: never,
always, or case by case (no entry).
_Avoid_: permission, auto-consent

**Consent ledger**:
The preferences, the turn's answers, the turn's settled requests and the
waiting request, kept beside the game so that undo leaves them be.
_Avoid_: consent state (the type's name, not the concept)

**Pay-or-ask step**:
The choice a toll or penalty card puts to an enemy of its ruling player: pay,
or go on without paying. The free option is askable until that ruler
answers, even for a payer who cannot pay.
_Avoid_: toll prompt, consent step

### Action pane

**Act-action control**:
An option of the Act menu that starts one major or minor action, from the
engine's `ActOffers` list. It shows its price as a badge when it can start,
or is withheld with its reason when it cannot. Picking it answers the Act
menu and queues that action. A phase power's source and End Act and Rest
are options of the same menu, but they are not act-action controls.
_Avoid_: button, action button, command, action control (a separate
per-action button, which no longer exists)

### Table session

**Draft set**:
Everything a viewer has staged at the table and not yet sent: the board
draft and the partition, distribute and selection drafts. A viewer has
exactly one, bound to one game, seat and position; it empties when any of
those change.
_Avoid_: session state, UI state, pending selections, the drafts

**Modifier decision**:
A major action's first walker decision, `{action}.modifiers`. It is asked
one modifier at a time, and each pick is paid at once. "Start" ends it.
Every major action has one; an action with nothing to pick is asked nothing.
_Avoid_: modifier stage, modifier step

**Table session**:
One viewer's live connection to one game from one seat. It knows the
position on display, holds the viewer's draft set, and says whether the
viewer can act; changing the game or the seat starts a new one.
_Avoid_: server session, connection, client state

### Game

**First-game input**:
Everything a game begins from before anyone plays: the Chronicle, the seated
participants and the recorded shuffle orders. Two games with the same input
begin identically.
_Avoid_: setup fixture, setup data, bootstrap

**Baseline**:
The Chronicle a game started from, kept whole on the campaign state by game
start, including the lineages of colors that did not play. The Chronicle
Phase evolves it.
_Avoid_: original chronicle, input chronicle

**Chronicle Phase**:
The post-game tasks (Sun, Throne, World, Beacon, Stars), run as triggered
walker procedures in the same game journal once the winner starts the
Chronicle. The driver chains them in a fixed order.
_Avoid_: post-game, campaign step

**Task holder**:
The seated player who resolves a Chronicle task card: the Throne (the
winner), the World (the People's Favor's holder) or the Beacon (the Darkest
Secret's holder), or whoever the winner or a double holder gives it to.
_Avoid_: task owner, task player

**Set-aside edifices**:
Edifices discarded during a game, kept in discard order apart from the
edifice deck. Build Edifice offers one only when its suit has none left in
the deck, then returns them all to the deck (Chronicle ruling 9).
_Avoid_: edifice discard pile, buried edifices

**Gathering pile**:
The denizens the World task deals into stacks: two faceup stacks and the
facedown stack, which is always the last three cards.
_Avoid_: World stacks, gathered denizens

**Newly Dispossessed**:
The six denizens the World task dispossessed this Chronicle, held apart from
the older Dispossessed so the Beacon's return leaves them alone. The
Chronicle record joins both.
_Avoid_: new Dispossessed, World Dispossessed

**Archived site**:
A rival site the Stars task stores at the atlas's Recent end with every card
left on it. The Empire's sites are kept in the Chronicle's `world` instead.
_Avoid_: rival storage, stored rival

**Evolved Chronicle**:
The Chronicle the Chronicle Phase ends with, recorded by the
`ChronicleUpdated` operation. The next game starts from it.
_Avoid_: next chronicle, result chronicle

**Situation**:
A game reached by real play from a first-game input: every command issued and
every parked decision answered along the way, in order. Named situations are
Wake (Setup complete: the first player's Wake menu, or their Act when that
Wake had nothing to decide), Act (a player's Wake ended) and Rest (a player's Act
ended); any other is described by the steps that reach it. A situation may
also start at a Table: the rules adapter directly, the journaled adapter
through a service begun at that Table. A situation settles at a phase menu:
it stops there, unanswered, because the menu asks what the player does next.
_Avoid_: position (a journal sequence number), fixture, snapshot, initial
game, setup state

**Table**:
A game state assembled directly for a rule test, not reached by play: the real
first-game start made quiet (p1's Act, pawns at their own sites, nothing at the
sites), plus one stated fact per step. A rule test states every fact it relies
on and inherits nothing incidental from Setup.
_Avoid_: board fixture, base state, initial ready

### Foundations

**Face**:
One of a foundation setup card's two sides, normal or altered. The campaign
keeps one for each of the six cards, and the next game's Setup reads them.
Shape Foundation restores an altered face to normal.
The same word names the two faces of a banner, the People's Favor or the
Darkest Secret.
_Avoid_: side (an edifice, the Oathkeeper title and a secret have sides),
variant

**Alteration source**:
A legacy that keeps a foundation's face altered. Shape Foundation cannot
restore a face while one of its sources is active. A face that Setup With No
Empire eroded, or that an imported Chronicle stored altered, has none.
_Avoid_: lock, altering legacy

**Empty slot**:
A place on the map that holds no site. The Cradle has two slots and the
Provinces and the Hinterland three each. The table draws an empty slot as an
empty frame, and Explore or Imperial Maps fills the next one going
Hinterward.
_Avoid_: gap, hole, missing site

**Hintermost site**:
The last site in Hinterward order; empty slots do not count. Under Wide
Horizons a pawn there may Explore, and with an Empire an Exile may start at
the Hintermost Empire site.
_Avoid_: last site, edge site

**Explore**:
The major action Wide Horizons gives. From the Hintermost site the explorer
rolls 2 defense dice per Supply against a difficulty of 4, then takes the
site at the Recent or Forgotten end of the Atlas and places it in the next
empty slot, and moves their pawn there. It borrows Recover's dice and
nothing else: only powers on its own windows and the generic reroll window
change it, so Jinx applies and Silver Charm does not (Foundations design,
ruling 2).
_Avoid_: recover a site, expand

**Festival marker**:
The token the Festival's holder places over the cards at their pawn's site
at the start of each Rest; that site is the marked site. A marker beside the
map guards nothing. Both of the Festival's ribbons remove it.
_Avoid_: festival token, festival site

**First game**:
The game a brand-new Chronicle starts: no Chancellor, no Citizen, no Empire
site and no history, as a New Chronicle has none. Only a first game ignores
"become a Citizen" powers and places its Homelands' edifices by suit.
_Avoid_: new game, fresh game

**Exile-only game** (a first game played exile-only, `FirstGameExileOnly`):
The game a Chronicle shaped like a first game's but carrying history starts,
an imported one for example. The Atlas's first eight sites fill the map as
bandit sites with their stored cards, and the stored foundations apply as
stored, with no erosion. Stored starting advisers and relics go to their
players, but every stored legacy, seated or boxed, is wiped back into the
legacy deck before the deal, since a first game has none.
_Avoid_: imported first game

**Set-aside Reliquary**:
The Reliquary of a game Setup With No Empire or an exile-only game
started. Its relics stay in the
campaign all game and no one can take one in play. Whoever wins, the Sun's
Crown Chancellor step discards them, so Stock Reliquary never adds to them.
_Avoid_: discarded Reliquary, empty Reliquary

### World map

**Site row**:
A site's card on the mat with everything it prints or holds in play: its
loose tokens, its defense badge, its name band, its pawns and warbands, its
power shield, its cards and its festival marker. `MatLayout` places each part
in the row. The world mat draws one in each filled slot, and Chronicle Details
draws the Atlas's Recent site as one.
_Avoid_: site box, site panel, site heading

**Round wheel**:
The eight-wedge round track the mat prints at the Cradle's foot, with what
lies on it in play: the round marker on the current round, the Usurper's token
on the limiter's round and, in a game with an Empire, the end die after rounds
5, 6 and 7. The track's line of words stands above it.

### Undo

**Command batch**:
The events one accepted command appends, opened by `CommandAccepted` with
the player who issued it. Begin's batch has no opening.
_Avoid_: transaction, append, step (a step is one walker event)

**Void marker**:
The `StepTakenBack` event an undo appends, or the `StepRestored` event a redo
appends. It names the range of the command batch it voids or restores; nothing
is deleted from the journal.
_Avoid_: delete, rollback, revert event

**Barrier**:
A command batch that undo never takes back: it showed someone something
new, handed the turn over or ended the game. It shields every batch before
it.
_Avoid_: commit point, checkpoint

**Taken-back group**:
A contiguous run of Game Log entries whose events an undo voided, shown
struck through under one header.
_Avoid_: undone section, deleted lines

### Legacies

**Public legacy**:
A legacy in the Public Ambitions row (Foundation III's altered face), held
by nobody. Players compete for it in the Chronicle.
_Avoid_: shared legacy, row legacy

**Derived deck**:
A pile the game works out from what nobody holds instead of storing it.
The legacy deck is one: every legacy no lineage holds and the public row
does not show. A legacy returned to it leaves play.
_Avoid_: legacy box (the box and the legacy deck are the same pile here)
