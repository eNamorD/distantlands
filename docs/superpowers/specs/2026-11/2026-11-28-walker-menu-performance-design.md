# Walker menu performance

Date: 2026-11-28. Status: approved design; implemented 2026-11-28.

## Problem

The Act Phase menu is slow to appear. The `ActMenuBudget` benchmark, whose
budget is 50 ms for the park and 50 ms for each read, measured this on
2026-11-28 (0.2-alpha at 041782054, standalone JVM, best of five runs):

| Board | Park | Read |
|---|---|---|
| 7 Supply | 113 ms | 70 ms |
| 0 Supply | 73 ms | 67 ms |
| Five Beast sites | 205 ms | 187 ms |
| Five Beast sites with Wild Allies | 294 ms | 300 ms |

The same benchmark run through `./sbtw "Test/runMain ..."` measured about
three times as much (park 170 to 924 ms). The cause of that difference is not
known. The standalone JVM is the measure of record from here on.

The benchmark runs by hand only, so nothing caught the drift past the budget.

### Where the time goes

A Java Flight Recorder profile of the benchmark (406 samples at 1 ms) gives
these inclusive shares:

| Share | Where |
|---|---|
| 82% | `PhaseMenu.offers`, run inside every build of the menu tree |
| 60% | `QueuedStart.priced`, once per menu option |
| 37% | `WalkerPowerGather.attributed`, the restriction-window fold |
| 25% | `WalkerPowerGather.applyWindow` |
| 24% | `QueuedStart.needs` and `waiting`, which price a refused option again |
| 9% | `DecideNarrowing.narrowAt`, the look-ahead search itself |

The look-ahead search is not the hot spot. The menu's pricing of its options
is, together with the restriction-window fold that each pricing runs.

### Why the cost repeats

Three things read from the code explain why a read costs as much as a park.
None of the three has been measured as a count.

1. **The menu is priced on every tree build.** `PhaseMenu.build` calls
   `PhaseMenu.offers`, which prices every option. The walker rebuilds the
   tree on every command and on every read of a park.
2. **One command builds the menu several times.** `OathDriver.phaseEnd` calls
   `offers` to see whether only the ending is available, `startTriggered`
   builds the tree, and then each projector read (`WalkerDecisionProjector`,
   `ConsentProjector`, `ChoiceWords`) builds it again, once per seat
   projected.
3. **No memo survives between callers.** `OathRulesWalker.walkerPowers` is a
   `def` that calls `WalkerPowers.selected`, which copies the catalog.
   `WalkerDecisionProjector` does the same at three call sites and
   `GamePresentationProjector` at one. `GameApplicationService` and
   `GameProjection` build three separate `WalkerPowerCatalog.default`
   instances between them. Each copy has its own `SearchMemo`, `quiet`,
   `windowIndex` and `withPicks`, so the driver and each projector read start
   cold. `SearchMemo`'s doc speaks of "an instance that lives as long as the
   application"; no such instance exists today.

### The browser

The frontend does not run the engine. `build.sbt` gives the Scala.js project
three shared model files, and the frontend talks to the server through
`GameClient`. Lag seen in the browser is therefore server time: one command
and the projections that follow it. A table with several seats in one tab
projects once per seat, and each projection prices the menu again.

## Goal

Make the menu cost less without changing what it shows. The same options, the
same cost badges and the same unavailable reasons come out. No rule, wire
format or journal changes.

A staged menu, which would show its options first and fill in their costs
afterwards, is out of scope. It comes back to the product owner only if the
numbers after slice 2 are still too slow. A cheaper, shallower start check is
ruled out: the menu must never offer an action that cannot end legally.

## Design

The work is two slices, each measured.

### Slice 1: price a state once

**One long-lived powers instance.** `WalkerPowers` gains
`lazy val automatic: WalkerPowers`, the result of
`WalkerPowers.selected(this, Vector.empty)`, built once per catalog instance.
Every call site that writes `WalkerPowers.selected(catalog, Vector.empty)`
reads `catalog.automatic` instead: `OathRules`, `OathRulesWalker.walkerPowers`,
the three sites in `WalkerDecisionProjector` and the one in
`GamePresentationProjector`. `GameApplicationService` and `GameProjection`
share one `WalkerPowerCatalog.default(catalog)` instance.

`selected` keeps its output. A copy made by `without` keeps its own memos, as
it does today.

The effect is that `SearchMemo`, `windowIndex`, `quiet` and `withPicks` live
across commands and projections, as their docs already assume.

**An offers memo.** A new class `OffersMemo` has the shape of `SearchMemo`: a
bounded concurrent map that is emptied when it is full. `WalkerPowers` holds
one beside `searchMemo`.

- **Key.** The menu, the actor, the `PhasePowers` by value, the
  `ExecutableCatalog` by identity, and the state by value with no walk open
  (see "Cold-cost fixes"). The hash is taken once per key, as
  `SearchMemo.Base` takes it.
- **Value.** The `Vector[PhaseMenu.Offered]` that `offers` returns.

`PhaseMenu.offers` becomes a memo lookup around today's body, which moves
unchanged into a private method.

As first built, the key held the whole state, so a state was priced twice:
before its menu parked and after. "Cold-cost fixes" below removes the second
pricing.

After slice 1, every build of the menu tree on one state shares one
pricing. The first menu on a new state still pays the full cost.

### Slice 2: make the first pricing cheaper

The target is `WalkerPowerGather.attributed`.

**Gather each window once.** `attributed` gathers one window up to three
times: `applyWindow` inside `windowsIn`, then `ContributionCollector.gather`
for the rejections, then `gather` again for the emptied decisions. The
rejections and the emptied decisions read one `gather` result per window.
That reuse was not done. The context is the same, so it is possible, but
`attributed` is about 2% of the profile after slice 1, so it would buy
nothing measurable.

**Build the power-id map once.** `attributed` rebuilds its `byId` map on
every call. It moves to a `lazy val` on `WalkerPowers`. With the long-lived
instance from slice 1 it is built once per application.

**One memo shape.** `PhasePowerProcedure.startsFor` keeps two unbounded
per-tree maps keyed by state. They take the bounded shape that `SearchMemo`
and `OffersMemo` share.

Slice 2 does not touch `QueuedStart.needs` or `waiting`. Each prices the
start on a different state (with grants supposed, or with Supply lifted), so
there is no shared build to reuse. The profile is taken again after slice 2
and that cost is addressed only if it still shows.

Slice 2 must not change the fold order, the gathered contributions, the order
of violations or the reasons of options.

When slice 2 lands, the ROADMAP item "Gather each restriction window once" is
deleted.

### Cold-cost fixes (2026-11-28, after the merge)

A profile of the cold command alone (about 24,000 samples) found two causes
that the first profile, which was mostly warm runs, had hidden. A new state
costs the same on a used catalog as on a new one, so the cost is per state.

**Sort the burn takers once.** `BurnTakes.replace` sorted every power on
every recorded batch, and each sort key builds a string. `WalkerPowers` gains
`lazy val burnTakers`, the powers that take burns in chaining order, and
`BurnTakes` reads it. A stable sort of the takers alone gives the order the
sort of every power gave them.

**Price a state once.** The memo's key and the pricing itself use the state
with no walk open: nothing pending, no procedure, no start arguments and no
start facts (`OffersMemo.settled`). `QueuedStart.startingFrom` already clears
those four fields before it prices an option. The entry the walk started
from stays, since `PowerAccess.accessible` reads the walk's actor from it.
A menu's park therefore finds the pricing made before it parked.

That the pricing of a parked state equals the pricing of the same state with
no walk open was checked once: a temporary assertion compared the two on
every call, and the root suite passed with it (7037 tests, no difference).
The assertion is not in the code, so this proves only the paths the suites
reach.

## Testing

**Slice 1.** A new `OffersMemoSuite` covers:

- one board: a kept pricing equals a fresh one;
- a state with less Supply is priced apart;
- another actor's menu is priced apart;
- an equal state built again shares the entry;
- a parked menu shares the entry of the state before its park;
- a walk started from another entry is priced apart.

**Slice 2.** It changes no behavior, so the existing suites are the gate:
no test was added. `RestrictionAnswersSuite` and `RestrictionLookAheadSuite`
(rejections) and `OptionRestrictionSuite` and `PassWhenEmptySuite` (emptied
decisions) are the gate, and a green gate proves only the paths those suites
reach.

## Measurement

`ActMenuBudget` gains a "command" measure: it drives the game to the menu
park through `OathDriver` and then projects for every seat, on one shared
powers instance. This is what a browser waits for. The benchmark reports a
cold run (a new state) and a warm run (the same state again) separately.
Cold means a new state on a catalog already built, after JIT warm-up;
building the catalog costs under 1 ms. The command's per-seat reads go
through the test helper `ParkedNode.of`, not `GameProjector`, so
`ConsentProjector`, `ChoiceWords` and the presentation are not timed; by
reading, they hit the same memo.

The numbers are recorded in this document before slice 1, after slice 1 and
after slice 2, each from the standalone JVM.

Before slice 1 (2026-11-28): park and read as in the table under "Problem";
the command at five Beast sites with Wild Allies took 1341 ms cold and 1313 ms
warm.

After slice 1: the command took 574 ms cold and 11 ms warm; reads took 2, 0,
2 and 2 ms on the four boards.

After slice 2: the command took 472 ms cold and 10 ms warm (three runs: 473,
470 and 472 ms cold); parks took 2, 0, 2 and 2 ms on the four boards. In the
profile (101 samples, so the shares are rough),
`WalkerPowerGather.attributed` is 2% of the samples (37% before), and
`QueuedStart.needs` with `waiting` is 1% (24% before).

After the cold-cost fixes: the command took 230 ms cold and 5 ms warm (three
runs: 229, 231 and 230 ms cold); parks and reads took 1, 0, 1 and 1 ms on
the four boards.

**Budget.** A warm read takes under 50 ms; the benchmark fails otherwise. A
cold run is reported with no hard limit. After slice 2 the cold number goes
to the product owner, who decides whether the staged menu is needed.

## Error handling

Nothing new. The memo holds the `Offered` values, which already carry a
refusal as an unavailable option, and pricing does not throw past
`QueuedStart`.
