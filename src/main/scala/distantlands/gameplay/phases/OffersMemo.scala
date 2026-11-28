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
  * The state is in the key by value, as [[OffersMemo.settled]] leaves it:
  * with no walk open, so a menu's park finds the pricing made before it
  * parked. Every option is priced on a state its start would see, which
  * has no walk open either (`QueuedStart.startingFrom`). The entry the
  * walk started from stays in: a phase power's sources read the walk's
  * actor, which that entry names. The number of instances that hold a memo
  * is bounded too, since `withPicks` keeps at most 64. */
private[gameplay] final class OffersMemo(limit: Int = 64):
  private val entries =
    new BoundedMemo[OffersMemo.Key, Vector[PhaseMenu.Offered]](limit)

  def offers(key: OffersMemo.Key)(compute: => Vector[PhaseMenu.Offered])
      : Vector[PhaseMenu.Offered] = entries.get(key)(compute)

  def size: Int = entries.size

private[gameplay] object OffersMemo:
  /** `ready` with no walk open: nothing pending, no procedure, no start
    * arguments or facts. The entry the walk started from is kept. */
  def settled(ready: ReadyGame): ReadyGame =
    val current = ready.game.current
    if current.walkerPending.isEmpty && current.walkerProcedure.isEmpty &&
        current.walkerStartArgs.isEmpty && current.walkerStartFacts.isEmpty
    then ready
    else ready.updateCurrent(_.copy(walkerPending = None,
      walkerProcedure = None, walkerStartArgs = Vector.empty,
      walkerStartFacts = Vector.empty))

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
