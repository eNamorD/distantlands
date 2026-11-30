package distantlands.model

final case class PlayerBoardState(
    favor: Int,
    faceUpSecrets: Int,
    faceDownSecrets: Int,
    warbands: Int,
    supply: SupplyTrack
):
  require(favor >= 0, "player favor must be non-negative")
  require(faceUpSecrets >= 0, "faceup secrets must be non-negative")
  require(faceDownSecrets >= 0, "facedown secrets must be non-negative")
  require(warbands >= 0, "player-board warbands must be non-negative")

final case class PlayerState(
    player: PlayerId,
    lineage: LineageId,
    pawnSite: Option[SiteId],
    board: PlayerBoardState,
    advisers: Vector[AdviserState],
    relics: Vector[RelicState],
    /** Faceup, in reveal order. One unless Desecrated Ground kept the
      * earlier ones (catalog batch 11, ruling 13). */
    revealedVisions: Vector[VisionState]
)

/**
 * Persistent lineage facts. Starting advisers are populated between games and
 * moved into the active player's adviser container during setup.
 */
final case class LineageState(
    id: LineageId,
    previousPlayer: Option[PlayerId],
    role: Role,
    legacies: Vector[LegacyState],
    startingAdvisers: Vector[AdviserState],
    /** Relics the lineage keeps between games, as the TTS player section
      * stores them. Game start hands a seated lineage's to its player
      * facedown; no rule yet creates them (Heirloom, a legacy power, will). */
    startingRelics: Vector[RelicId] = Vector.empty
)

/** One player's row for one game on the era scorepad: their lineage's
  * total after the game and their role when Score Lineage Points recorded
  * it, after the Sun has crowned (Chronicle ruling 19). */
final case class EraEntry(lineage: LineageId, totalScore: Int,
    endingRole: Role):
  require(totalScore >= 0, "lineage scores must be non-negative")

/** One game's column on the era scorepad: an entry per participating
  * player. */
final case class EraGame(entries: Vector[EraEntry]):
  require(entries.map(_.lineage).distinct.size == entries.size,
    "a game records each lineage once")

/** The era scorepad. `carriedScores` holds lineage totals that arrived
  * without their games, as a TTS import carries them; a lineage's total is
  * its latest game's entry, else its carried score. Resetting `games` and
  * `carriedScores` at an era's end belongs to the Eras item. */
final case class EraState(targetScore: Int, games: Vector[EraGame],
    carriedScores: Map[LineageId, Int] = Map.empty):
  require(targetScore > 0, "era target score must be positive")
  require(carriedScores.values.forall(_ >= 0),
    "lineage scores must be non-negative")

  /** The lineage's latest total, or 0 before it has one. */
  def score(lineage: LineageId): Int =
    games.reverseIterator.flatMap(_.entries.find(_.lineage == lineage))
      .nextOption().fold(carriedScores.getOrElse(lineage, 0))(_.totalScore)

final case class CampaignState(
    atlas: AtlasState,
    foundations: Map[FoundationNumber, FoundationState],
    lineages: Map[LineageId, LineageState],
    reliquary: Vector[RelicId],
    dispossessed: Vector[WorldCardId],
    suitedReserves: Map[Suit, Vector[DenizenId]],
    oathkeeperGoal: OathkeeperGoal,
    era: EraState,
    baseline: Chronicle,
    evolved: Option[Chronicle] = None,
    // Roles this Chronicle gave to lineages nobody seated, which the
    // baseline holds (Crown Chancellor: "even in the box", CR p. 36).
    boxRoles: Map[LineageId, Role] = Map.empty,
    // Setup With No Empire discards the Reliquary until the Chronicle
    // Phase: its relics stay in `reliquary`, no one can take one in play,
    // and Crown Chancellor discards them whoever wins (Foundations ruling
    // 3).
    reliquarySetAside: Boolean = false,
    // The Chronicle as `GameStarted` carried it, when game start changed it
    // into `baseline`: a first game played exile-only wipes its stored
    // legacies (Legacy Setup powers R40). The projection's starting digest
    // is this one's, so a browser still matches its saved entry.
    saved: Option[Chronicle] = None
):
  /** The Chronicle the game was started from, as saved. */
  def savedChronicle: Chronicle = saved.getOrElse(baseline)

  /** Every lineage in the Chronicle as it stands, by id (Chronicle Details
    * implementation ruling R1): a seated lineage's live record, and each
    * lineage nobody seated as the Chronicle the game started from records
    * it, with the role this game gave it in the box (Crown Chancellor:
    * "even in the box", CR p. 36). */
  def standingLineages: Vector[LineageState] =
    val boxed = baseline.lineages
      .filterNot(lineage => lineages.contains(lineage.id))
      .map(lineage => lineage.copy(role =
        boxRoles.getOrElse(lineage.id, lineage.role)))
    (lineages.values.toVector ++ boxed).sortBy(_.id.value)

  /** The Reliquary's relics a player may take in play: none while the
    * Reliquary is set aside. Every taker reads this, never `reliquary`,
    * which the card index and the Chronicle Phase read whole. */
  def reliquaryInPlay: Vector[RelicId] =
    if reliquarySetAside then Vector.empty else reliquary

/** `key` is the phase's wire spelling, carried here rather than in a codec
  * because the phase is now a journalled value: `EnterPhase` records a phase
  * change as a walker operation, so replay has to read one back. Following
  * [[OathkeeperGoal]]'s shape keeps the spelling next to the case that owns
  * it instead of in a match a new phase could be added without touching.
  */
sealed trait Phase extends Product with Serializable { def key: String }
object Phase:
  case object Setup extends Phase { val key = "setup" }
  case object Wake extends Phase { val key = "wake" }
  case object Act extends Phase { val key = "act" }
  case object Rest extends Phase { val key = "rest" }
  private[distantlands] case object RoundEnd extends Phase:
    val key = "round-end"
  private[distantlands] case object WarExhaustion extends Phase:
    val key = "war-exhaustion"
  /** The post-game Chronicle tasks. Entered once, after the game has a
    * result, when the winner starts the Chronicle. */
  case object Chronicle extends Phase { val key = "chronicle" }

  val all: Vector[Phase] =
    Vector(Setup, Wake, Act, Rest, RoundEnd, WarExhaustion, Chronicle)

  def fromKey(key: String): Option[Phase] = all.find(_.key == key)

final case class TurnState(
    activePlayer: PlayerId,
    phase: Phase,
    usedPowers: Set[PowerUseRef]
)

enum PowerTiming { case Wake, Act, Rest }

sealed trait PowerSourceRef extends Product with Serializable
object PowerSourceRef:
  final case class Site(id: SiteId) extends PowerSourceRef

  /** A globally named card whose printed power was used. This includes
    * denizens, relics, edifices, visions, and legacies. Where the card sat
    * when it was used is not part of the use's identity, just as a decision
    * option names a card without its location.
    */
  final case class Card(id: CardId) extends PowerSourceRef

  /** A banner whose printed face power was used. */
  final case class Banner(banner: distantlands.model.Banner) extends PowerSourceRef

  /** The source a phase power's start selection names, for its notes. */
  def of(ref: DecisionOptionRef): Option[PowerSourceRef] = ref match
    case DecisionOptionRef.Denizen(id) => Some(Card(id))
    case DecisionOptionRef.Relic(id) => Some(Card(id))
    case DecisionOptionRef.Vision(id) => Some(Card(id))
    case DecisionOptionRef.Edifice(id) => Some(Card(id))
    case DecisionOptionRef.Legacy(id) => Some(Card(id))
    case DecisionOptionRef.Site(id) => Some(Site(id))
    case DecisionOptionRef.Banner(banner) => Some(Banner(banner))
    case _ => None

/** A procedure the walker runs as its own walk once the current one ends
  * (walker-driven game loop design, "The queue"). `actor` owns the walk
  * (`CurrentGameState.walkActor`), and may be off turn. `startArgs` are what
  * a start would carry. `source` is the power that queued it, which the
  * Game Log credits; an entry with a source is a follow-up, whose walk
  * spends no Supply. `sender` is the player whose power sent `actor` on it
  * (catalog batch 8, slice 15): a restriction they could waive does not
  * block the walk. A `Run` starts at once; an `Offer` asks its actor first,
  * with Skip. */
final case class QueuedProcedure(actor: PlayerId, procedure: StartableRef,
    startArgs: Vector[DecisionOptionRef], source: Option[PowerSourceRef],
    kind: QueueKind, sender: Option[PlayerId] = None)

enum QueueKind:
  case Run, Offer

/** A stable identity for one use-limited power instance this turn. */
final case class PowerUseRef(
    timing: PowerTiming,
    source: PowerSourceRef,
    powerId: PowerId
)

/** `roundStarter` is the player who began the round in progress. It is
  * recorded when the round begins, so a Chancellor who appears mid-round
  * leaves the round's order alone (ruling R4). */
final case class GameTracks(
    round: Int,
    visionsDrawn: Int,
    usurperLimited: Boolean,
    roundStarter: PlayerId
):
  require(round >= 1, "round must be positive")
  require(round <= 8, "round must be eight or less")
  require(visionsDrawn >= 0, "Visions Drawn must be non-negative")

/** A prediction Conspirator's holder wrote down: the round the game will
  * end in and who will win (Legacy in-play powers ruling 25). */
final case class Prediction(round: Int, winner: PlayerId)

enum VictoryKind(val key: String):
  case Usurper extends VictoryKind("usurper")
  case Visionary extends VictoryKind("visionary")
  case Oathkeeper extends VictoryKind("oathkeeper")
  case RandomSelection extends VictoryKind("random-selection")
  /** The Chancellor's win on the end die, or at round eight while an
    * Imperial player holds the Oathkeeper title (CR p. 19). */
  case StableRegime extends VictoryKind("stable-regime")
  /** The Chancellor's win at round eight when no earlier step wins. */
  case ChancellorExhaustion extends VictoryKind("chancellor-exhaustion")
  /** A Citizen's win in the Chancellor's place (Successor to the
    * Chancellor). */
  case Successor extends VictoryKind("successor")
  /** Conspirator's holder's win, when they wrote down the round the game
    * ended in and its final winner (Legacy in-play powers ruling 27). */
  case Conspirator extends VictoryKind("conspirator")

/** `visions` is a Visionary win's qualifying Visions, which Swear an Oath
  * reads (catalog batch 11, ruling 30); empty for every other win. */
final case class GameResult(winner: PlayerId,
    kind: VictoryKind,
    visions: Vector[VisionId] = Vector.empty)

/** One pick a pick-and-pay menu took in the current walk: a battle plan or a
  * modifier (`OpenPick`), and what it has paid so far, priced as its option
  * was. `label` names a button pick, whose words the menu authored and which
  * no state can give back once the menu stops listing it; a card names
  * itself. `open` while its payment runs, so each `PayCost` and `Sacrifice`
  * applied adds to it, until `ClosePick`.
  */
final case class PlayedPick(decisionId: String, option: DecisionOptionRef,
    label: Option[String], paid: OptionPrice = OptionPrice(),
    open: Boolean = true)

final case class CurrentGameState(
    players: Vector[PlayerState],
    map: MapState,
    commonCards: CardZones,
    banners: BannersState,
    title: OathkeeperState,
    turn: TurnState,
    tracks: GameTracks,
    result: Option[GameResult],
    temporaryHands: Map[PlayerId, Vector[WorldCardId]] = Map.empty,
    setAsideRelics: Vector[RelicId] = Vector.empty,
    // Edifices discarded this game, in discard order (Chronicle ruling 9).
    // Build Edifice offers one only when its suit has none left in the
    // edifice deck, and returns them all to the deck when it ends.
    setAsideEdifices: Vector[EdificeId] = Vector.empty,
    // Who holds each Chronicle task card (Assign Tasks, CR p. 36).
    chronicleTasks: Map[ChronicleTask, PlayerId] = Map.empty,
    // The legacies scored this game, which no later scoring counts again
    // (Legacy Chronicle powers design, ruling 8).
    scoredLegacies: Set[LegacyId] = Set.empty,
    // Cards gathered for a shuffle: the World task's dealt denizens (CR p.
    // 38), stack by stack, the facedown stack last when the protected stack
    // leaves; or the discard piles Autumn Wind deals out again.
    cardGathering: Vector[WorldCardId] = Vector.empty,
    // The six denizens the World task dispossessed. Beacon's return leaves
    // them alone (CR p. 39); the Stars slice records them as Dispossessed.
    newlyDispossessed: Vector[WorldCardId] = Vector.empty,
    // Walker (procedure-walker) pending state: the only pending procedure
    // position. Walker procedures read and write `walkerPending`.
    walkerPending: Option[PendingTree] = None,
    rollPools: Map[PoolKey, DicePoolState] = Map.empty,
    rollOutcomes: Map[PoolKey, RollOutcome] = Map.empty,
    // Stored beside, not inside, pointer-only PendingTree. Rebuilds the
    // command-local operation tree after reload.
    walkerProcedure: Option[ProcedureRef] = None,
    // What the player selected when the walker procedure started, for an action
    // whose tree cannot be built without it (batch-1 Task 5) -- Search's
    // source is one. They are `DecisionOptionRef`s, the
    // same game-object vocabulary a decision option names, so nothing outside
    // the action that declared them learns what they mean: empty is "this
    // action declares none", and the action itself rejects a shape it did not
    // ask for.
    //
    // Durable because a resumed command rebuilds the tree the start built,
    // and a selection -- unlike a pawn site -- cannot be re-derived from
    // state. Restored by replay from the `WalkerParked` fact and cleared by
    // `WalkerCompleted` alongside the other walker-owned scratch fields.
    walkerStartArgs: Vector[DecisionOptionRef] = Vector.empty,
    // What the engine derived when the walker procedure started and cannot
    // read back once the walk changes it (travel destination design, ruling
    // 6): Travel's source site, after the pawn has moved. Engine-owned, where
    // `walkerStartArgs` is what the player selected. Restored by replay from
    // the `WalkerParked` fact and cleared by `WalkerCompleted`.
    walkerStartFacts: Vector[DecisionOptionRef] = Vector.empty,
    // The public result of the last Campaign fought. Not walker scratch:
    // `WalkerCompleted` leaves it, and the next Campaign replaces it.
    lastCampaignResult: Option[CampaignResult] = None,
    // Procedures to run once the current walk ends, in order (walker-driven
    // game loop design, "The queue"). Not walker scratch: it outlives walks
    // and phases, and only `ProcedureDequeued` takes from it.
    queue: Vector[QueuedProcedure] = Vector.empty,
    // The entry the current walk was started from. Walker scratch: replay
    // sets it from `ProcedureDequeued` and `WalkerCompleted` clears it, so
    // the cost waiver and the phase exemption hold on every resume.
    walkerEntry: Option[QueuedProcedure] = None,
    // Whether an action's walk has finished since the last action boundary
    // (walker-driven game loop design, ruling 5). Not walker scratch:
    // `WalkerCompleted` of an action sets it, and only `ActionBoundaryRan`
    // clears it, once the queue is empty.
    boundaryDue: Boolean = false,
    // Ops a step of the current action holds for a later step of it
    // (operation rewrite design, "Deferral"). Walker scratch: replay
    // rebuilds it from the recorded `Defer`s, and the walker and
    // `WalkerCompleted` clear it with the dice pools. Never projected.
    walkerDeferred: Map[DeferralKey, Vector[CoreOperation]] = Map.empty,
    // The site the walk's actor acts as if their pawn were at, for the rest
    // of the walk (catalog batch 8, item 13c). Walker scratch, set by
    // `ActAsIf`: replay rebuilds it from the recorded `ActAsIf`, and the
    // walker and `WalkerCompleted` clear it with the dice pools. Never
    // projected.
    walkerAsIfSite: Option[SiteId] = None,
    // The player whose advisers the walk's actor acts as if they held, for
    // the rest of the walk (Master of Disguise, catalog batch 11, slice 3).
    // Walker scratch, set by `ActAsIfAdvisers`: replay rebuilds it from
    // the recorded `ActAsIfAdvisers`, and the walker and `WalkerCompleted`
    // clear it with the dice pools. Never projected.
    walkerAsIfAdvisers: Option[PlayerId] = None,
    // The picks the walk's pick-and-pay menus took, in pick order, with what
    // each paid (`PlayedPick`). Walker scratch: replay rebuilds it from the
    // recorded `OpenPick`, payments and `ClosePick`, and the walker and
    // `WalkerCompleted` clear it with the dice pools.
    walkerPicks: Vector[PlayedPick] = Vector.empty,
    // The options chosen this turn on a granted consent request (`UseMark`;
    // reconsider design, "State"). Not walker scratch: a mark outlives
    // its walk and locks the answer until the choice is undone. The fold
    // of a recorded answer sets it; nothing clears it but an undo.
    useMarks: Set[UseMark] = Set.empty,
    // Warbands that stand on a card rather than a board or a site, by card
    // and force (Obsidian Cage). They stay on the card wherever it goes,
    // and count as out of their bank. A kind with none is absent.
    warbandsOnCards: Map[CardId, Map[ForceKind, Int]] = Map.empty,
    // The pawn each Tracker holder chose with its ACTION, by holder
    // (catalog batch 10, slice 14). Not walker scratch: it outlives the
    // turn, and the holder's next End Wake clears it. Public, as the choice
    // was made openly.
    trackedPawns: Map[PlayerId, PlayerId] = Map.empty,
    // Arbiter's modifier, chosen before the end die and read by the roll,
    // which clears it (Legacy in-play powers ruling 21; R11). A round that
    // ends without a roll consuming it clears it too, so none outlives its
    // round. Public, as the choice was made openly.
    endDieModifier: Int = 0,
    // Conspirator's predictions, by holder: hidden information, written at
    // the holder's first Wake and read by `ChronicleWinnerProcedure`, after
    // Royal Line's choice and before Start Chronicle, which clears it
    // (Legacy in-play powers rulings 25-27; R36). Never projected; the
    // holder reads it in their own log line.
    predictions: Map[PlayerId, Prediction] = Map.empty,
    // Legacies drawn and not yet kept or discarded, by drawer (catalog
    // batch 13, ruling 6). The same `Location.Hand` as `temporaryHands`,
    // which holds world cards only, so a hand is private to its holder
    // whatever it holds. A draw's walk empties it.
    legacyHands: Map[PlayerId, Vector[LegacyId]] = Map.empty,
    // The players who burned a secret at Ruined Temple this game (catalog
    // batch 13, ruling 17), read at the win and by the scoring that
    // doubles. Public, as the burn was made openly. Not walker scratch: it
    // lasts the game, and a new game starts without it. Never projected.
    templePledges: Set[PlayerId] = Set.empty,
    // The dormant legacies Stone Baths kept at Sun step 2 (ruling 14):
    // not newly dormant, so Crown Chancellor and Offer Citizenship leave
    // them dormant. Public. Never projected.
    keptDormant: Set[LegacyId] = Set.empty
):
  /** The warbands of `kind` at `site`: 0 when it is out of play, empty or
    * held by another kind. */
  def warbandsAt(site: SiteId, kind: ForceKind): Int =
    map.sites.get(site).fold(0)(_.forces.count(kind))

  /** The warbands of `kind` on `card`. */
  def warbandsOn(card: CardId, kind: ForceKind): Int =
    warbandsOnCards.get(card).flatMap(_.get(kind)).getOrElse(0)

  /** Every warband of `kind` standing on a card. */
  def warbandsOnCardsOf(kind: ForceKind): Int =
    warbandsOnCards.valuesIterator.map(_.getOrElse(kind, 0)).sum

  /** The player the current walk belongs to (catalog batch 8, slice 14):
    * the actor of the queue entry it was started from, else the turn's
    * player. A queued walk's actor may be off turn (Sneak Attack, a
    * defender's Second Wind). */
  def walkActor: PlayerId = walkerEntry.fold(turn.activePlayer)(_.actor)

  /** The state of `id`'s seat: board, pawn, advisers, relics and banners.
    * `None` for a player who is not in this game. */
  def player(id: PlayerId): Option[PlayerState] =
    players.find(_.player == id)

  /** Where `player`'s pawn stands, if they are in the game and on the map. */
  def pawnSite(player: PlayerId): Option[SiteId] =
    this.player(player).flatMap(_.pawnSite)

  /** Where `edifice` stands showing `side`, if it is on the map at all: a
    * Homeland outside the first 8 Chronicle sites keeps its edifice in
    * storage, so a game may not place it anywhere (design spec, "The
    * first-game generator"), and the other side answers `None`. */
  def edificeSite(edifice: EdificeId, side: EdificeSide): Option[SiteId] =
    map.sites.collectFirst:
      case (site, state) if state.denizens.exists {
        case card: EdificeState => card.id == edifice && card.side == side
        case _ => false
      } => site

  /** The site holding `card` faceup: `None` while it is facedown, an
    * adviser, or off the map. */
  def faceUpDenizenSite(card: DenizenId): Option[SiteId] =
    map.sites.collectFirst:
      case (site, state) if state.denizens.exists {
        case DenizenState(`card`, Orientation.FaceUp, _) => true
        case _ => false
      } => site

final case class OathGame(
    campaign: CampaignState,
    current: CurrentGameState
):
  /** Where every card of this state is, with no expected cards (see
    * `CardIndex.from`). Built at most once per instance.
    *
    * The cache cannot go stale: `OathGame` is immutable and every change makes
    * a new instance through `copy`. Case-class equality, hashing and `copy`
    * read only the constructor fields, so the cache changes none of them, and
    * nothing serializes it.
    */
  lazy val cardIndex: Either[Vector[CardIndexProblem], CardIndex] =
    CardIndex.scan(this, Set.empty)
