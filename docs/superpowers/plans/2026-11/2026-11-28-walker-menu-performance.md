# Walker Menu Performance Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make the Act Phase menu cost one pricing per game state instead of one per tree build, then make that one pricing cheaper, without changing what the menu shows.

**Architecture:** One long-lived `WalkerPowers` instance (`automatic`) replaces the copies each caller makes, so memos survive between the driver and the projectors. A bounded memo on that instance keeps the result of `PhaseMenu.offers` per state. Slice 2 gathers each restriction window once inside `WalkerPowerGather.attributed` and builds the power-id map once per instance.

**Tech Stack:** Scala 3.9, sbt through `./sbtw`, munit, Java Flight Recorder for profiles.

**Spec:** `docs/superpowers/specs/2026-11/2026-11-28-walker-menu-performance-design.md`

## Global Constraints

- The menu's output is identical before and after: the same options in the same order, the same cost badges, the same unavailable reasons.
- No rule, wire-format or journal change.
- Protected in `WalkerPowerGather`: the fold order, the gathered contributions, the order of violations, the reasons of options.
- `WalkerPowers.selected` keeps its output. A copy made by `without` keeps its own memos.
- Budget: a warm read of the menu takes under 50 ms on a standalone JVM. A cold run is reported and has no hard limit.
- The measure of record is the standalone JVM, never `./sbtw "Test/runMain ..."`, which reads about three times higher for an unknown reason.
- Work happens in the worktree `.worktrees/walker-menu-performance` on branch `walker-menu-performance`. Never commit on `0.2-alpha`.
- Gate before every commit that touches Scala: `./sbtw root/test frontend/test`.
- When a subagent is spawned, it uses no higher model or effort level than the main agent.

## Before Task 1: worktree tooling

A new worktree has no `.tooling` or `node_modules`. From the worktree root:

```bash
ln -s /Users/roman/projects/distantlands/.tooling .tooling
```

```bash
ln -s /Users/roman/projects/distantlands/node_modules node_modules
```

## How to run the benchmark on a standalone JVM

Every "measure" step below uses these three commands. `$S` is any scratch directory outside the repository.

```bash
./sbtw -error "export Test/fullClasspath" 2>/dev/null | tail -1 > $S/cp.txt
```

```bash
java -cp "$(cat $S/cp.txt)" distantlands.gameplay.ActMenuBudget
```

To profile, add the recorder and read the samples with `jfr print`:

```bash
java -XX:StartFlightRecording:filename=$S/menu.jfr,settings=profile,jdk.ExecutionSample#period=1ms -cp "$(cat $S/cp.txt)" distantlands.gameplay.ActMenuBudget
```

## File Structure

| File | Responsibility |
|---|---|
| `src/main/scala/distantlands/gameplay/walker/BoundedMemo.scala` (new) | A bounded concurrent memo, emptied when full. The one shape every memo here takes. |
| `src/main/scala/distantlands/gameplay/phases/OffersMemo.scala` (new) | The key and the store of `PhaseMenu.offers` results. |
| `src/main/scala/distantlands/gameplay/walker/WalkerPowers.scala` | Gains `automatic`, `powerById`, `offersMemo`. |
| `src/main/scala/distantlands/gameplay/walker/SearchMemo.scala` | Stores through `BoundedMemo`. |
| `src/main/scala/distantlands/gameplay/phases/PhaseMenu.scala` | `offers` looks the memo up; today's body moves to `priced`. |
| `src/main/scala/distantlands/gameplay/phases/PhasePowerProcedure.scala` | `startsFor` stores through `BoundedMemo`. |
| `src/main/scala/distantlands/gameplay/walker/WalkerPowerGather.scala` | One gather per window in `attributed`; `powers.powerById` at three sites. |
| `OathRules.scala`, `OathRulesWalker.scala`, `WalkerDecisionProjector.scala`, `GamePresentationProjector.scala`, `GameApplicationService.scala`, `GameProjection.scala`, `ServerRuntime.scala` | Read `automatic`; share one catalog instance. |
| `src/test/scala/distantlands/gameplay/ActMenuBudget.scala` | Gains the "command" measure, cold and warm. |
| `src/test/scala/distantlands/gameplay/WalkerPowersInstanceSuite.scala` (new) | `automatic` and `powerById`. |
| `src/test/scala/distantlands/gameplay/BoundedMemoSuite.scala` (new) | The memo's limit. |
| `src/test/scala/distantlands/gameplay/OffersMemoSuite.scala` (new) | The offers memo agrees with a fresh pricing. |

---

### Task 1: Measure a whole command

The benchmark measures one park and one read. A browser waits for one command and then one read per seat. This task adds that measure and records the baseline. It enforces no new budget yet, because the warm budget fails until Task 4.

**Files:**
- Modify: `src/test/scala/distantlands/gameplay/ActMenuBudget.scala`
- Modify: `docs/superpowers/specs/2026-11/2026-11-28-walker-menu-performance-design.md` (section "Measurement")

**Interfaces:**
- Consumes: `Table.turn(player, phase)`, `Table.phaseMenuParked`, `Table.state`, `MenuPlay.picked(rules, state, player, option)`, `MenuPlay.bandedOptions(state, catalog, walkerPowers, phasePowers)`, `MenuPlay.parked(state)`.
- Produces: `ActMenuBudget.command(walkerCatalog: WalkerPowers, start: OathState, actor: PlayerId): OathState`, which Task 4 times again.

- [ ] **Step 1: Add the command measure**

In `ActMenuBudget.scala`, add these imports (`Phase`, `OathState` and `OathRules` are already in scope):

```scala
import distantlands.gameplay.phases.PhaseMenu
import distantlands.testkit.MenuPlay
```

Change `beastSites` to return its `Table` as well, so the command can start from Wake. Replace its last line `(table.ready, Table.p1)` and its return type:

```scala
  private def beastSites(allies: Boolean): (Table, ReadyGame, PlayerId) =
```

```scala
    (table, table.ready, Table.p1)
```

and at its one call site in `main`:

```scala
      val (_, ready, actor) = beastSites(allies)
```

Add the command and its timing after `beastSites`:

```scala
  /** One command as a table of three seats waits for it: the pick that ends
    * Wake, which the driver follows into Act and parks the Act menu, then
    * one read of the park for each seat. `walkerCatalog` is the catalog
    * every caller shares. It returns the state the menu is parked in. */
  def command(walkerCatalog: WalkerPowers, start: OathState, actor: PlayerId)
      : OathState =
    val phasePowers = PhasePowerCatalog.default
    val rules = new OathRules(catalog, walkerPowerCatalog = walkerCatalog,
      phasePowerCatalog = phasePowers)
    val after = MenuPlay.picked(rules, start, actor,
      PhaseMenu.Menu.Wake.endingOption).fold(
      violation => sys.error(s"End Wake must be accepted: $violation"),
      _.state)
    if !MenuPlay.parked(after).contains(PhaseMenu.Menu.Act) then
      sys.error(s"the command must park the Act menu: $after")
    (1 to 3).foreach(_ =>
      MenuPlay.bandedOptions(after, catalog, walkerCatalog, phasePowers))
    after

  private def millis(body: => Any): Long =
    val start = System.nanoTime()
    body
    (System.nanoTime() - start) / 1000000L

  /** The command at five Beast sites with Wild Allies, the dearest board:
    * cold with a catalog nothing has used, best of five after three
    * warm-up runs, then warm with one catalog that has already priced the
    * state. */
  private def commandMeasures(): (Long, Long) =
    val (table, _, actor) = beastSites(allies = true)
    val start = table.turn(actor, Phase.Wake).phaseMenuParked.state
    def fresh = WalkerPowerCatalog.default(catalog)
    (1 to 3).foreach(_ => command(fresh, start, actor))
    val cold = (1 to 5).map(_ => millis(command(fresh, start, actor))).min
    val shared = fresh
    command(shared, start, actor)
    val warm = (1 to 5).map(_ => millis(command(shared, start, actor))).min
    (cold, warm)
```

At the end of `main`, before the `if measures.exists` line, print it:

```scala
    val (cold, warm) = commandMeasures()
    println(s"Act menu command, three seats: cold $cold ms; warm $warm ms")
```

`Table.phaseMenuParked` and `Table.state` take a `munit.Location`. Outside a suite, supply one at the top of the object:

```scala
  private given munit.Location = munit.Location.empty
```

- [ ] **Step 2: Run it on a standalone JVM**

Run the two commands under "How to run the benchmark".
Expected: the four existing lines, then `Act menu command, three seats: cold N ms; warm M ms`. The process still exits with status 1, as it does before this plan, because the existing park and read measures are over 50 ms.

If the command stops with "End Wake must be accepted" or "must park the Act menu", the Wake table needs a different start. Do not work around it. Report the violation text and stop.

- [ ] **Step 3: Record the baseline in the spec**

In the spec's "Measurement" section, after the paragraph that ends "each from the standalone JVM.", add this paragraph with the numbers from Step 2:

```markdown
Before slice 1 (2026-11-28): park and read as in the table under "Problem";
the command at five Beast sites with Wild Allies took COLD ms cold and WARM ms
warm.
```

- [ ] **Step 4: Gate and commit**

Run: `./sbtw root/test frontend/test`
Expected: all tests pass.

```bash
git add src/test/scala/distantlands/gameplay/ActMenuBudget.scala docs/superpowers/specs/2026-11/2026-11-28-walker-menu-performance-design.md
git commit -m "test(walker): measure a whole Act menu command in the budget benchmark"
```

---

### Task 2: One long-lived powers instance

**Files:**
- Modify: `src/main/scala/distantlands/gameplay/walker/WalkerPowers.scala`
- Modify: `src/main/scala/distantlands/gameplay/OathRules.scala:45`
- Modify: `src/main/scala/distantlands/gameplay/OathRulesWalker.scala:131-132`
- Modify: `src/main/scala/distantlands/application/WalkerDecisionProjector.scala:81,102,179`
- Modify: `src/main/scala/distantlands/application/GamePresentationProjector.scala:472-473`
- Modify: `src/main/scala/distantlands/application/GameApplicationService.scala`
- Modify: `src/main/scala/distantlands/application/GameProjection.scala:15-33`
- Modify: `src/main/scala/distantlands/server/ServerRuntime.scala:34-41`
- Test: `src/test/scala/distantlands/gameplay/WalkerPowersInstanceSuite.scala` (new)

**Interfaces:**
- Produces: `WalkerPowers.automatic: WalkerPowers` (a `lazy val`). `GameApplicationService` and `GameProjector` each gain a `walkerPowerCatalog: WalkerPowers` constructor parameter.

- [ ] **Step 1: Write the failing test**

Create `src/test/scala/distantlands/gameplay/WalkerPowersInstanceSuite.scala`:

```scala
package distantlands.gameplay

import distantlands.gameplay.powers.WalkerPowerCatalog
import distantlands.gameplay.setup.FirstGameSetupFixture.catalog
import distantlands.gameplay.walker.WalkerPowers

/** The powers instance every caller of one catalog shares (walker menu
  * performance design, "One long-lived powers instance"). */
class WalkerPowersInstanceSuite extends munit.FunSuite:
  test("a catalog hands every caller the same automatic powers"):
    val walkerCatalog = WalkerPowerCatalog.default(catalog)
    assert(walkerCatalog.automatic eq walkerCatalog.automatic)

  test("the automatic powers are the selection with no modifier picked"):
    val walkerCatalog = WalkerPowerCatalog.default(catalog)
    assertEquals(walkerCatalog.automatic,
      WalkerPowers.selected(walkerCatalog, Vector.empty))
```

- [ ] **Step 2: Run it to see it fail**

Run: `./sbtw "root/testOnly distantlands.gameplay.WalkerPowersInstanceSuite"`
Expected: a compile error, `value automatic is not a member of ... WalkerPowers`.

- [ ] **Step 3: Add `automatic`**

In `WalkerPowers.scala`, inside the case class, after the `previewed` lazy val:

```scala
  /** These powers as a catalog offers them to a command with no modifier
    * picked (`WalkerPowers.selected`), built once per instance. Every
    * caller of one catalog reads this one instance, so its memos and its
    * derived values live as long as the catalog does (walker menu
    * performance design). */
  lazy val automatic: WalkerPowers = WalkerPowers.selected(this, Vector.empty)
```

- [ ] **Step 4: Run the test**

Run: `./sbtw "root/testOnly distantlands.gameplay.WalkerPowersInstanceSuite"`
Expected: 2 tests pass.

- [ ] **Step 5: Read `automatic` at every call site**

Replace each `WalkerPowers.selected(X, Vector.empty)` with `X.automatic`:

`OathRules.scala:45`:

```scala
    walkerPowerCatalog.automatic.operationRestrictions
```

`OathRulesWalker.scala:131-132`:

```scala
  def walkerPowers: WalkerPowers = walkerPowerCatalog.automatic
```

`WalkerDecisionProjector.scala:81`:

```scala
      powers = walkerPowerCatalog.automatic
        .withAnswers(pending.answered)
```

`WalkerDecisionProjector.scala:102`:

```scala
    yield ProcedureWalker.openDecisions(ready, tree, pending,
      walkerPowerCatalog.automatic,
      probing = false)).getOrElse(Vector.empty)
```

`WalkerDecisionProjector.scala:179`:

```scala
      WalkerProcedureRegistry.rebuild(procedure, catalog, ready, actor, args,
        phasePowers, walkerPowers = walkerPowerCatalog.automatic)
```

Then run `grep -rn "WalkerPowers.selected(" src/main/scala`. The only hits left are `WalkerPowers.scala` (the definition, `automatic` and `withAnswers`), `ModifierOffers.scala:47`, which selects real picks, and `GamePresentationProjector.scala:473`, changed in Step 6.

- [ ] **Step 6: Share one catalog instance between the service and the projector**

`GameApplicationService.scala`: add a constructor parameter after `genesis`, and use it.

```scala
    val genesis: OathState = OathState.NoGame,
    /** The walker power catalog the rules run with. The server hands the
      * projector the same instance, so both share its memos. */
    walkerPowerCatalog: Option[WalkerPowers] = None
):
```

```scala
  private val rules = new OathRules(catalog,
    roundEndRandomPort = roundEndRandomPort,
    walkerPowerCatalog =
      walkerPowerCatalog.getOrElse(WalkerPowerCatalog.default(catalog)),
    phasePowerCatalog = PhasePowerCatalog.default,
    walkerDice = CampaignDicePort.walkerDice(campaignDicePort))
```

Add `import distantlands.gameplay.walker.WalkerPowers` if the file does not have it. The parameter is an `Option` because a default argument cannot read `catalog`, a parameter of the same list.

`GameProjection.scala`: give `GameProjector` the same parameter and one instance for its three users.

```scala
final class GameProjector(catalog: ExecutableCatalog, phasePowers: PhasePowers,
    entries: ChronicleEntries = ChronicleEntries(),
    walkerPowerCatalog: Option[WalkerPowers] = None):
  def this(catalog: ExecutableCatalog) =
    this(catalog, PhasePowerCatalog.default)

  private val walkerCatalog: WalkerPowers =
    walkerPowerCatalog.getOrElse(WalkerPowerCatalog.default(catalog))
  private val presentation =
    new GamePresentationProjector(catalog, walkerCatalog)
```

and in the same class replace both remaining `WalkerPowerCatalog.default(catalog)` arguments (to `WalkerDecisionProjector` and to the `OathRules` inside `aid`) with `walkerCatalog`.

`GamePresentationProjector.scala`: take the catalog instead of building one. Read the class header first. Add a second constructor parameter with the existing one-argument form kept as an auxiliary constructor, and replace `setupPowers`:

```scala
  def this(catalog: ExecutableCatalog) =
    this(catalog, WalkerPowerCatalog.default(catalog))
```

```scala
  /** The full walker catalog, for reading Setup's open decisions. */
  private lazy val setupPowers: WalkerPowers = walkerCatalog.automatic
```

where `walkerCatalog: WalkerPowers` is the new second parameter of the primary constructor.

`ServerRuntime.scala:34-41`:

```scala
      val catalog = NewFoundations.catalog
      val walkerCatalog =
        distantlands.gameplay.powers.WalkerPowerCatalog.default(catalog)
      val firstGameService =
        new distantlands.application.GameApplicationService(
          catalog,
          repository,
          walkerPowerCatalog = Some(walkerCatalog)
        )
      val projector =
        new distantlands.application.GameProjector(
          catalog,
          distantlands.gameplay.powers.PhasePowerCatalog.default,
          walkerPowerCatalog = Some(walkerCatalog)
        )
```

- [ ] **Step 7: Gate and commit**

Run: `./sbtw root/test frontend/test`
Expected: all tests pass. A failure here means some caller relied on a fresh instance; report it, do not paper over it.

```bash
git add -A src/main/scala src/test/scala/distantlands/gameplay/WalkerPowersInstanceSuite.scala
git commit -m "perf(walker): share one automatic powers instance per catalog"
```

---

### Task 3: One memo shape

**Files:**
- Create: `src/main/scala/distantlands/gameplay/walker/BoundedMemo.scala`
- Modify: `src/main/scala/distantlands/gameplay/walker/SearchMemo.scala:22-33`
- Modify: `src/main/scala/distantlands/gameplay/phases/PhasePowerProcedure.scala:153-175`
- Test: `src/test/scala/distantlands/gameplay/BoundedMemoSuite.scala` (new)

**Interfaces:**
- Produces: `private[gameplay] final class BoundedMemo[K, V](limit: Int)` with `def get(key: K)(compute: => V): V` and `def size: Int`. Task 4 stores offers in one.

- [ ] **Step 1: Write the failing test**

Create `src/test/scala/distantlands/gameplay/BoundedMemoSuite.scala`:

```scala
package distantlands.gameplay

import distantlands.gameplay.walker.BoundedMemo

/** The bounded memo every walker cache stores through (walker menu
  * performance design, "One memo shape"). */
class BoundedMemoSuite extends munit.FunSuite:
  test("a key is computed once"):
    val memo = new BoundedMemo[String, Int](limit = 4)
    var computed = 0
    def length(word: String): Int = memo.get(word) { computed += 1; word.length }
    assertEquals(length("oath"), 4)
    assertEquals(length("oath"), 4)
    assertEquals(computed, 1)

  test("a full memo is emptied before the next value is kept"):
    val memo = new BoundedMemo[Int, Int](limit = 2)
    memo.get(1)(1)
    memo.get(2)(2)
    assertEquals(memo.size, 2)
    memo.get(3)(3)
    assertEquals(memo.size, 1)
```

- [ ] **Step 2: Run it to see it fail**

Run: `./sbtw "root/testOnly distantlands.gameplay.BoundedMemoSuite"`
Expected: a compile error, `BoundedMemo` not found.

- [ ] **Step 3: Write `BoundedMemo`**

Create `src/main/scala/distantlands/gameplay/walker/BoundedMemo.scala`:

```scala
package distantlands.gameplay.walker

/** A memo of at most `limit` values: when it is full it is emptied, so one
  * that lives as long as the application never holds more than that. A
  * value must be a pure function of its key, and must not be `null`. Two
  * threads that ask for one missing key may both compute it; they find the
  * same value, so either may be kept. */
private[gameplay] final class BoundedMemo[K, V](limit: Int):
  private val entries = new java.util.concurrent.ConcurrentHashMap[K, V]

  def get(key: K)(compute: => V): V =
    Option(entries.get(key)).getOrElse:
      val found = compute
      if entries.size >= limit then entries.clear()
      entries.put(key, found)
      found

  def size: Int = entries.size
```

- [ ] **Step 4: Run the test**

Run: `./sbtw "root/testOnly distantlands.gameplay.BoundedMemoSuite"`
Expected: 2 tests pass.

- [ ] **Step 5: Store `SearchMemo` through it**

In `SearchMemo.scala`, replace the class body (lines 22-33) and leave the doc comment and the companion object as they are:

```scala
private[walker] final class SearchMemo(limit: Int = 256):
  private val entries =
    new BoundedMemo[SearchMemo.Key, Either[OathViolation, Unit]](limit)

  def verdict(base: SearchMemo.Base, answer: DecisionAnswer)(
      compute: => Either[OathViolation, Unit]): Either[OathViolation, Unit] =
    entries.get(SearchMemo.Key(base, answer))(compute)
```

- [ ] **Step 6: Store `startsFor` through it**

In `PhasePowerProcedure.scala`, inside `startsFor`, replace the two `ConcurrentHashMap`s and the `kept` helper (lines 155-164) with:

```scala
    val refusals = new BoundedMemo[ReadyGame, Option[OathViolation]](256)
    val verdicts = new BoundedMemo[ReadyGame, QueuedStarts.Verdict](256)
```

and the two uses with:

```scala
        refusals.get(QueuedStart.startingFrom(ready, entry))(
          QueuedStart.refusal(catalog, ready, entry, walkerPowers,
            phasePowers))
```

```scala
        verdicts.get(QueuedStart.startingFrom(ready, entry))(
          QueuedStart.consent(catalog, ready, entry, walkerPowers,
            phasePowers))
```

Add `BoundedMemo` to the file's import from `distantlands.gameplay.walker`. In the doc comment above `startsFor`, change "as `SearchMemo` keys a state" to "in a `BoundedMemo`, as `SearchMemo` keeps its verdicts".

- [ ] **Step 7: Gate and commit**

Run: `./sbtw root/test frontend/test`
Expected: all tests pass.

```bash
git add src/main/scala/distantlands/gameplay/walker/BoundedMemo.scala src/main/scala/distantlands/gameplay/walker/SearchMemo.scala src/main/scala/distantlands/gameplay/phases/PhasePowerProcedure.scala src/test/scala/distantlands/gameplay/BoundedMemoSuite.scala
git commit -m "refactor(walker): give the walker memos one bounded shape"
```

---

### Task 4: The offers memo

The key holds the whole state by value. The spec proposed clearing the five open-walk fields from the key. That is not sound: `PhasePowerProcedure.sources` calls `PowerAccess.accessible`, which reads `CurrentGameState.walkActor`, and `walkActor` reads `walkerEntry`. So one state is priced at most twice, once before the menu parks and once after, instead of once. Step 6 records this in the spec.

**Files:**
- Create: `src/main/scala/distantlands/gameplay/phases/OffersMemo.scala`
- Modify: `src/main/scala/distantlands/gameplay/walker/WalkerPowers.scala`
- Modify: `src/main/scala/distantlands/gameplay/phases/PhaseMenu.scala:105-180`
- Modify: `src/test/scala/distantlands/gameplay/ActMenuBudget.scala`
- Modify: `docs/superpowers/specs/2026-11/2026-11-28-walker-menu-performance-design.md`
- Test: `src/test/scala/distantlands/gameplay/OffersMemoSuite.scala` (new)

**Interfaces:**
- Consumes: `BoundedMemo[K, V]` from Task 3; `WalkerPowers.automatic` from Task 2.
- Produces: `private[gameplay] final class OffersMemo` with `def offers(key: OffersMemo.Key)(compute: => Vector[PhaseMenu.Offered]): Vector[PhaseMenu.Offered]` and `def size: Int`; `WalkerPowers.offersMemo: OffersMemo`.

- [ ] **Step 1: Write the failing tests**

Create `src/test/scala/distantlands/gameplay/OffersMemoSuite.scala`:

```scala
package distantlands.gameplay

import distantlands.gameplay.cards.{AncientCitySite, BrokenPeaksSite,
  BuriedGiantSite}
import distantlands.gameplay.phases.PhaseMenu
import distantlands.gameplay.powers.{PhasePowerCatalog, WalkerPowerCatalog}
import distantlands.gameplay.setup.FirstGameSetupFixture.catalog
import distantlands.gameplay.walker.WalkerPowers
import distantlands.model.{Phase, ReadyGame}
import distantlands.testkit.Table
import distantlands.testkit.Table.{p1, p2, p3}

/** The memo of a menu's priced options (walker menu performance design,
  * "An offers memo"): a state is priced once, and a kept pricing is the
  * one a fresh pricing gives. */
class OffersMemoSuite extends munit.FunSuite:
  private val phasePowers = PhasePowerCatalog.default

  private def freshPowers: WalkerPowers =
    WalkerPowerCatalog.default(catalog).automatic

  /** p1's Act with `supply` Supply, each pawn at a site of its own. */
  private def actingWithSupply(supply: Int): ReadyGame = Table.start
    .pawn(p1, at = AncientCitySite.id).pawn(p2, at = BrokenPeaksSite)
    .pawn(p3, at = BuriedGiantSite).turn(p1, Phase.Act).supply(p1, supply)
    .ready

  private def actOffers(ready: ReadyGame, powers: WalkerPowers)
      : Vector[PhaseMenu.Offered] =
    PhaseMenu.offers(PhaseMenu.Menu.Act, catalog, ready, p1, phasePowers,
      powers)

  test("a state priced twice is kept once and gives the same options"):
    val powers = freshPowers
    val ready = actingWithSupply(7)
    val first = actOffers(ready, powers)
    val second = actOffers(ready, powers)
    assertEquals(second, first)
    assertEquals(powers.offersMemo.size, 1)

  test("a kept pricing is the pricing fresh powers give"):
    val powers = freshPowers
    val ready = actingWithSupply(7)
    actOffers(ready, powers)
    assertEquals(actOffers(ready, powers), actOffers(ready, freshPowers))

  test("a state with less Supply is priced on its own"):
    val powers = freshPowers
    val rich = actOffers(actingWithSupply(7), powers)
    val poor = actOffers(actingWithSupply(0), powers)
    assertEquals(powers.offersMemo.size, 2)
    assertEquals(poor, actOffers(actingWithSupply(0), freshPowers))
    assertNotEquals(poor, rich)

  test("an equal state built again finds the kept pricing"):
    val powers = freshPowers
    actOffers(actingWithSupply(7), powers)
    actOffers(actingWithSupply(7), powers)
    assertEquals(powers.offersMemo.size, 1)
```

- [ ] **Step 2: Run them to see them fail**

Run: `./sbtw "root/testOnly distantlands.gameplay.OffersMemoSuite"`
Expected: a compile error, `value offersMemo is not a member of ... WalkerPowers`.

- [ ] **Step 3: Write `OffersMemo`**

Create `src/main/scala/distantlands/gameplay/phases/OffersMemo.scala`:

```scala
package distantlands.gameplay.phases

import distantlands.catalog.ExecutableCatalog
import distantlands.gameplay.powerresolver.PhasePowers
import distantlands.gameplay.walker.BoundedMemo
import distantlands.model.{PlayerId, ReadyGame}

/** The priced options of the menus one [[distantlands.gameplay.walker
  * .WalkerPowers]] instance has built (walker menu performance design, "An
  * offers memo"). The walker rebuilds a menu's tree on every command and
  * on every read of its park, and each build prices every option. A
  * pricing is a pure function of the menu, the actor, the catalogs and
  * the state, so it is kept.
  *
  * The state is in the key whole, by value. Its open-walk fields stay in:
  * a phase power's sources read the walk's actor, which the open entry
  * names. So one state is priced before its menu parks and once more
  * after, and never again. */
private[gameplay] final class OffersMemo(limit: Int = 64):
  private val entries =
    new BoundedMemo[OffersMemo.Key, Vector[PhaseMenu.Offered]](limit)

  def offers(key: OffersMemo.Key)(compute: => Vector[PhaseMenu.Offered])
      : Vector[PhaseMenu.Offered] = entries.get(key)(compute)

  def size: Int = entries.size

private[gameplay] object OffersMemo:
  /** What one pricing depends on. The card catalog is named by identity,
    * since it is large and one instance serves the application. The hash is
    * taken once, since the state inside it is large. */
  final class Key(private val menu: PhaseMenu.Menu,
      private val actor: PlayerId, private val catalog: ExecutableCatalog,
      private val phasePowers: PhasePowers, private val ready: ReadyGame):
    private lazy val hash: Int = (menu, actor,
      System.identityHashCode(catalog), phasePowers, ready).##

    override def hashCode: Int = hash

    override def equals(other: Any): Boolean = other match
      case that: Key => (this eq that) || (hash == that.hash &&
        menu == that.menu && actor == that.actor &&
        catalog.eq(that.catalog) && phasePowers == that.phasePowers &&
        ready == that.ready)
      case _ => false
```

In `WalkerPowers.scala`, after `searchMemo`:

```scala
  /** The menu options this instance has priced (see
    * [[distantlands.gameplay.phases.OffersMemo]]). */
  private[gameplay] lazy val offersMemo
      : distantlands.gameplay.phases.OffersMemo =
    new distantlands.gameplay.phases.OffersMemo
```

- [ ] **Step 4: Look the memo up in `PhaseMenu.offers`**

In `PhaseMenu.scala`, rename today's `offers` method to `priced`, make it private, and leave its body untouched. Give its doc comment to the new public `offers` and add one sentence:

```scala
  /** The menu's options, in order: Take Wealth's two resources in Wake, the
    * Act actions in Act, each phase power's source, then the ending. A
    * source that offers two powers of one phase lists a button for each,
    * named for its power. A resource Take Wealth cannot take now is left
    * out rather than shown with its reason. `powers` keeps each state's
    * options once priced (`OffersMemo`). */
  def offers(menu: Menu, catalog: ExecutableCatalog, ready: ReadyGame,
      actor: PlayerId, phasePowers: PhasePowers, powers: WalkerPowers)
      : Vector[Offered] =
    powers.offersMemo.offers(
      new OffersMemo.Key(menu, actor, catalog, phasePowers, ready))(
      priced(menu, catalog, ready, actor, phasePowers, powers))

  private def priced(menu: Menu, catalog: ExecutableCatalog, ready: ReadyGame,
      actor: PlayerId, phasePowers: PhasePowers, powers: WalkerPowers)
      : Vector[Offered] =
```

- [ ] **Step 5: Run the tests**

Run: `./sbtw "root/testOnly distantlands.gameplay.OffersMemoSuite distantlands.gameplay.PhaseMenuSuite"`
Expected: all pass.

If "a state with less Supply is priced on its own" fails on `assertNotEquals`, the two boards price alike and the test proves nothing: change the second board to `actingWithSupply(1)` or another amount that changes a badge, and say so in the commit body.

- [ ] **Step 6: Gate**

Run: `./sbtw root/test frontend/test`
Expected: all tests pass. A failure that appears only now means some test reads a menu from a state that equals an earlier one by value but should price differently. That would be a hole in the key. Report it; do not widen or bypass the memo to make it pass.

- [ ] **Step 7: Enforce the warm budget and measure**

In `ActMenuBudget.scala`, make the read measure warm by construction and fail on the warm command. The existing `walkerPowers` val is built once in `main` and shared by every `best(...)` call, so after this task the existing "reading it" numbers are warm. Replace the last lines of `main`:

```scala
    val (cold, warm) = commandMeasures()
    println(s"Act menu command, three seats: cold $cold ms; warm $warm ms " +
      s"(budget $budgetMillis ms warm)")
    // The park is cold only on its first run and is reported, not judged:
    // the budget is on what a state costs once it has been priced.
    if measures.exists((_, read) => read >= budgetMillis) ||
        warm >= budgetMillis then sys.exit(1)
```

and in the object's doc comment replace the sentence that begins "on a full board, building and walking the menu to its park" with:

```scala
  * full board, reading a menu already priced takes under 50 ms, and so does
  * a whole command on a state already priced. The first pricing of a state
  * is reported with no limit. A benchmark run by hand, never by
```

Run the benchmark on a standalone JVM.
Expected: every "reading it" figure and the warm command under 50 ms, exit status 0. If a warm figure is 50 ms or more, stop and report the numbers: the plan's premise is wrong and the next step is a profile, not a tweak.

- [ ] **Step 8: Record the result and the key decision in the spec**

In the spec, replace the "Key" bullet and the paragraph that begins "Clearing the open-walk fields is sound" with:

```markdown
- **Key.** The menu, the actor, the `PhasePowers` by value, the
  `ExecutableCatalog` by identity, and the whole state by value. The hash is
  taken once per key, as `SearchMemo.Base` takes it.

The open-walk fields stay in the key. `PhasePowerProcedure.sources` calls
`PowerAccess.accessible`, which reads the walk's actor, and the open entry
names that actor. A state is therefore priced at most twice, before its menu
parks and after, rather than once.
```

Replace "the driver's check, the tree build and every projector read of one state share one pricing" with "every build of the menu tree on one state shares one pricing". In "Testing", delete the bullet "two states that differ only in their open-walk fields share one entry" and the bullet "the memo is emptied at its limit" (it is `BoundedMemoSuite`'s). In "Measurement", add after the baseline paragraph:

```markdown
After slice 1: the command took COLD ms cold and WARM ms warm; reads took
R1, R2, R3 and R4 ms on the four boards.
```

- [ ] **Step 9: Commit**

```bash
git add src/main/scala/distantlands/gameplay/phases/OffersMemo.scala src/main/scala/distantlands/gameplay/phases/PhaseMenu.scala src/main/scala/distantlands/gameplay/walker/WalkerPowers.scala src/test/scala/distantlands/gameplay/OffersMemoSuite.scala src/test/scala/distantlands/gameplay/ActMenuBudget.scala docs/superpowers/specs/2026-11/2026-11-28-walker-menu-performance-design.md
git commit -m "perf(menu): price a phase menu's options once per state"
```

---

### Task 5: Build the power-id map once

**Files:**
- Modify: `src/main/scala/distantlands/gameplay/walker/WalkerPowers.scala`
- Modify: `src/main/scala/distantlands/gameplay/walker/WalkerPowerGather.scala:65-66,236-237,321-322`
- Test: `src/test/scala/distantlands/gameplay/WalkerPowersInstanceSuite.scala`

**Interfaces:**
- Produces: `WalkerPowers.powerById: Map[PowerId, ContributingPower]` (a `lazy val`).

- [ ] **Step 1: Write the failing test**

Add to `WalkerPowersInstanceSuite`:

```scala
  test("the powers are found by id, the last of a repeated id winning"):
    val powers = WalkerPowerCatalog.default(catalog).automatic
    assertEquals(powers.powerById,
      powers.powers.map(power => power.id -> power).toMap)
```

- [ ] **Step 2: Run it to see it fail**

Run: `./sbtw "root/testOnly distantlands.gameplay.WalkerPowersInstanceSuite"`
Expected: a compile error, `value powerById is not a member of ... WalkerPowers`.

- [ ] **Step 3: Add the lazy val and use it**

In `WalkerPowers.scala`, after `windowIndex`:

```scala
  /** These powers by id, built once per instance. The fold of a window
    * looks each contribution's power up here. */
  lazy val powerById: Map[PowerId, ContributingPower] =
    powers.map(power => power.id -> power).toMap
```

In `WalkerPowerGather.scala`, at each of the three sites (lines 65-66, 236-237 and 321-322), replace

```scala
        val byId: Map[PowerId, ContributingPower] =
          powers.powers.map(power => power.id -> power).toMap
```

with

```scala
        val byId: Map[PowerId, ContributingPower] = powers.powerById
```

keeping each site's own indentation. Read line 236's surroundings first and confirm the map is built from the same `powers` value the method was handed; if a site builds it from a different `WalkerPowers` (a `quiet` or `without` copy), use that value's `powerById`.

- [ ] **Step 4: Gate and commit**

Run: `./sbtw root/test frontend/test`
Expected: all tests pass.

```bash
git add src/main/scala/distantlands/gameplay/walker/WalkerPowers.scala src/main/scala/distantlands/gameplay/walker/WalkerPowerGather.scala src/test/scala/distantlands/gameplay/WalkerPowersInstanceSuite.scala
git commit -m "perf(walker): build the power-id map once per powers instance"
```

---

### Task 6: Gather each restriction window once

`attributed` gathers every window for its rejections and gathers each `Decide` window again for its emptied decisions. `ContributionCollector.gather` is a pure function of its arguments (`docs/architecture/rule-resolution.md`, "Contribution functions must be pure"), and both calls pass the same arguments, so one result serves both.

This task adds no test. The spec asked for one on a fixture with a rejecting restriction and an emptied decision; the existing suites already cover both through `WalkerPowerGather.restrictionViolations`: `RestrictionAnswersSuite` and `RestrictionLookAheadSuite` for rejections, `OptionRestrictionSuite` and `PassWhenEmptySuite` for emptied decisions. They are the gate. A green gate proves only the paths those suites reach.

Reusing the gather inside `applyWindow` is out of this task. `windowsIn` calls `applyWindow` on a node to get its children; `attributed` gathers on the window of each node it lists. Those are different calls on different contexts, and joining them changes the shape of `applyWindow`, which the walk, the answer check and the projector share.

**Files:**
- Modify: `src/main/scala/distantlands/gameplay/walker/WalkerPowerGather.scala:352-371`
- Modify: `docs/ROADMAP.md` (the item "Gather each restriction window once")
- Modify: `docs/superpowers/specs/2026-11/2026-11-28-walker-menu-performance-design.md`

**Interfaces:**
- Consumes: `WalkerPowers.powerById` from Task 5.
- Produces: nothing new. `restrictionViolations` and `attributed` keep their signatures and results.

- [ ] **Step 1: Run the gate suites before the change**

Run: `./sbtw "root/testOnly distantlands.gameplay.RestrictionAnswersSuite distantlands.gameplay.RestrictionLookAheadSuite distantlands.gameplay.OptionRestrictionSuite distantlands.gameplay.PassWhenEmptySuite"`
Expected: all pass. Note the test count.

- [ ] **Step 2: Gather once**

In `attributed`, replace everything from `val windows = windowsIn(tree, Vector.empty)` to the end of the method with:

```scala
    // Each window is gathered once: its restrictions reject, and a
    // decision's option restrictions say whether it was emptied.
    val gathered = windowsIn(tree, Vector.empty).map:
      case (window, path, operation) =>
        val ctx = ctxFor(window, path, operation)
        (operation, ctx, ContributionCollector.gather(window,
          powers.windowIndex, ctx,
          power => deniedUse(powers)(power, ctx(power))))
    val rejected = gathered.flatMap:
      case (_, ctx, found) =>
        found.restrictions.flatMap { case (powerId, restriction) =>
          val at = ctx(byId(powerId))
          restriction.fn(at, tree).filterNot(_ => waived(powerId,
            restriction, at)).map(Attributed(powerId, at, restriction, _))
        }
    val emptied = gathered.flatMap:
      case (decide: Decide, ctx, found) =>
        emptiedDecision(decide, found.optionRestrictions, ctx, byId)
      case _ => Vector.empty
    (rejected, emptied)
```

The windows keep their order, each window's restrictions keep theirs, and `rejected` and `emptied` are built in the same order as before.

- [ ] **Step 3: Run the gate suites after the change**

Run the command from Step 1.
Expected: all pass, the same test count.

- [ ] **Step 4: Full gate**

Run: `./sbtw root/test frontend/test`
Expected: all tests pass.

- [ ] **Step 5: Measure and profile**

Run the benchmark on a standalone JVM, then the profile command. Aggregate the samples whose stack contains `ActMenuBudget` and note the inclusive share of `WalkerPowerGather.attributed`, `QueuedStart.needs` and `QueuedStart.waiting`.

In the spec's "Measurement" section add:

```markdown
After slice 2: the command took COLD ms cold and WARM ms warm; parks took
P1, P2, P3 and P4 ms on the four boards. In the profile,
`WalkerPowerGather.attributed` is A% of the samples (37% before), and
`QueuedStart.needs` with `waiting` is N% (24% before).
```

Change the spec's status line to `Status: approved design; implemented 2026-11-28.` with the real date.

- [ ] **Step 6: Delete the ROADMAP item**

In `docs/ROADMAP.md`, delete the whole item that begins `- [ ] **Gather each restriction window once.**` through its last line, which ends with the link to the test speed design. Delete it outright; leave no checked box and no note that it landed.

- [ ] **Step 7: Commit**

```bash
git add src/main/scala/distantlands/gameplay/walker/WalkerPowerGather.scala docs/ROADMAP.md docs/superpowers/specs/2026-11/2026-11-28-walker-menu-performance-design.md
git commit -m "perf(walker): gather each restriction window once per pass"
```

- [ ] **Step 8: Report to the product owner**

Report the three sets of numbers (before, after slice 1, after slice 2), the cold command time, and the two profile shares. The product owner decides from the cold number whether the staged menu is needed, and from the `needs` and `waiting` share whether refused options are the next target. Do not start either.

---

## Not in this plan

- The staged menu (spec, "Goal").
- `QueuedStart.needs` and `waiting`, which price a refused option again on a different state.
- Reusing the gather inside `applyWindow`.
- Why `./sbtw "Test/runMain ..."` reads about three times the standalone JVM.
