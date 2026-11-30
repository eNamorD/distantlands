package distantlands.gameplay.actions.negotiation

import distantlands.catalog.ExecutableCatalog
import distantlands.gameplay.SpendableFavor
import distantlands.gameplay.actions.AdviserLimits
import distantlands.gameplay.operations.{OperationExecutor,
  OperationRestrictions, TheGrandScepterCard}
import distantlands.gameplay.powerresolver.PowerUseRestriction
import distantlands.gameplay.roles.Citizenship
import distantlands.model._
import distantlands.model.DecisionAnswer.{AcceptDeal, ChooseManyAnswer, DeclineDeal, ProposeTerms}

/** One deal, derived from the answers recorded so far under `prefix`, the
  * deal walk's decision-id prefix ([[DealWalk]]). */
final case class DealState(prefix: String, participants: Vector[PlayerId],
    terms: Map[PlayerId, NegotiationTerms], accepted: Set[PlayerId],
    declined: Boolean):
  def hasSubstance: Boolean = terms.values.exists(t =>
    t.transfers.exists(x => x.favor > 0 || x.secrets > 0 ||
      x.relics.nonEmpty || x.advisers.nonEmpty || x.sites.nonEmpty) ||
      t.disclosures.nonEmpty || t.citizenship.nonEmpty ||
      t.promises.nonEmpty || t.bindingPromises.nonEmpty)
  def unanimous: Boolean =
    participants.nonEmpty && accepted == participants.toSet
  def closed: Boolean = declined || unanimous
  def agreed: Boolean = !declined && unanimous && hasSubstance

/** The deal rules, pure: who may negotiate, what the answers so far amount
  * to, what each author may still offer, and what settling does. Nothing here
  * is stored: the walker's `PendingTree.answered` is the only record, and
  * everything else is recomputed from it and from live state on every
  * command, which is safe because nothing that changes a bound can run while
  * a deal is open.
  */
object NegotiationDeal:
  /** The Negotiate action's decision-id prefix. */
  val NegotiationPrefix: String = "negotiation"
  val negotiatorsDecisionId: String = s"$NegotiationPrefix.negotiators"

  /** The deal decision of the deal walked under `prefix` (catalog batch
    * 12, "One decision id per deal"). */
  def dealId(prefix: String): String = s"$prefix.deal"
  val dealDecisionId: String = dealId(NegotiationPrefix)

  /** The players the actor may deal with, in table order: the others whose
    * pawn is at the actor's pawn site, and the others a power lets the
    * actor reach ([[NegotiationReach]], judged under `restrictions`, the
    * walk's power-use restrictions). The one place that rule lives. The
    * start reads it once and stores it ([[NegotiationStartFacts]]).
    */
  def eligible(catalog: ExecutableCatalog, state: ReadyGame, actor: PlayerId,
      restrictions: Vector[PowerUseRestriction] = Vector.empty)
      : Vector[PlayerId] =
    val current = state.game.current
    val site = current.pawnSite(actor)
    current.players.map(_.player).filter(other => other != actor &&
      (site.exists(current.pawnSite(other).contains) ||
        NegotiationReach.reaches(catalog, state, actor, other, restrictions)))

  /** The players the actor chose, in the order the answer named them, or
    * the one candidate when the choice was omitted. The Game Log's opening
    * line names them in this order. */
  def chosen(candidates: Vector[PlayerId],
      pending: PendingTree): Vector[PlayerId] =
    pending.answered.reverse.collectFirst {
      case Answered(`negotiatorsDecisionId`, ChooseManyAnswer(selected), _) =>
        selected.collect { case DecisionOptionRef.Player(id) => id }
    }.getOrElse(candidates)

  /** Actor first, then the chosen players in table order. With no recorded
    * negotiator answer the one candidate is the negotiator: the tree omits
    * the choice when there is only one.
    */
  def participants(state: ReadyGame, actor: PlayerId,
      candidates: Vector[PlayerId], pending: PendingTree): Vector[PlayerId] =
    val picked = chosen(candidates, pending).toSet
    actor +: state.game.current.players.map(_.player).filter(picked)

  /** The deal under `prefix`: only the answers to `<prefix>.deal` count, so
    * one walk may hold several deals. */
  def fold(prefix: String, participants: Vector[PlayerId],
      answered: Vector[Answered]): DealState =
    val id = dealId(prefix)
    answered.filter(_.decisionId == id).foldLeft(DealState(prefix,
      participants, participants.map(_ -> NegotiationTerms()).toMap,
      Set.empty, declined = false)):
      case (deal, Answered(_, ProposeTerms(terms), by)) =>
        deal.copy(terms = deal.terms.updated(by, terms), accepted = Set.empty)
      case (deal, Answered(_, AcceptDeal, by)) =>
        deal.copy(accepted = deal.accepted + by)
      case (deal, Answered(_, DeclineDeal, _)) => deal.copy(declined = true)
      case (deal, _) => deal

  /** The question the deal asks now: everyone's terms, who accepted, what
    * each author may still offer under `rules`, and who may accept (anyone
    * who has not, once the deal has substance and leaves nobody over their
    * adviser limit or short of warbands for a site). */
  def snapshot(catalog: ExecutableCatalog, state: ReadyGame, deal: DealState,
      rules: DealRules, limits: AdviserLimits): DecisionQuery.Negotiate =
    val over = overAdviserLimit(catalog, state, deal, limits)
    val short = NegotiationSites.shortOfWarbands(state, deal)
    DecisionQuery.Negotiate(deal.participants, deal.terms, deal.accepted,
      deal.participants.map(author => author ->
        bounds(catalog, state, author, deal, rules)).toMap,
      if deal.hasSubstance && !deal.declined && over.isEmpty &&
          short.isEmpty then
        deal.participants.filterNot(deal.accepted).toSet
      else Set.empty[PlayerId],
      heading = Some("Negotiation"), overAdviserLimit = over,
      shortOfWarbands = short, privateDeal = rules.privateDeal)

  private def bounds(catalog: ExecutableCatalog, state: ReadyGame,
      author: PlayerId, deal: DealState,
      rules: DealRules): NegotiationBounds =
    val participants = deal.participants
    val player = state.game.current.player(author).get
    val exiles = offerable(state, author, participants)
    val ignored = Citizenship.ignored(state)
    val adviserRecipients =
      rules.recipients(TermKind.Adviser, author, participants)
    val siteRecipients = rules.recipients(TermKind.Site, author, participants)
      .filter(NegotiationSites.mayReceive(state, author, _))
    val secretRecipients =
      rules.recipients(TermKind.Secret, author, participants)
    NegotiationBounds(participants.filter(_ != author),
      SpendableFavor.of(state, author),
      player.relics.map(_.id), disclosable(state, player),
      citizenship = exiles,
      citizenshipRefused = Option.when(ignored && exiles.nonEmpty)(
        Citizenship.ignoredReason),
      bindingPromises = rules.bindingPromises,
      advisers = adviserRecipients.headOption.fold(Vector.empty)(
        movable(catalog, state, player, _)),
      adviserRecipients = adviserRecipients,
      sites = if siteRecipients.isEmpty then Vector.empty
        else NegotiationSites.giftable(state, author).filterNot(
          NegotiationSites.offeredByOthers(deal, author)),
      siteRecipients = siteRecipients,
      maxSecrets = if secretRecipients.isEmpty then 0
        else player.board.faceUpSecrets,
      secretRecipients = secretRecipients)

  /** `player`'s advisers that may change hands: those no printed
    * restriction refuses to give, which keeps a faceup locked adviser and
    * an Ancient Bloodline denizen in place (ruling 16). A facedown card
    * shows no lock. Which recipient is judged makes no difference: no
    * printed restriction reads a play-area move's destination for an
    * adviser. */
  private def movable(catalog: ExecutableCatalog, state: ReadyGame,
      player: PlayerState, recipient: PlayerId): Vector[WorldCardId] =
    val printed = OperationRestrictions.forCatalog(catalog).printed
    player.advisers.collect {
      case DenizenState(id, _, _) => id: WorldCardId
      case VisionState(id, _) => id: WorldCardId
    }.filter(card => printed.forall(_.reason(state, Give(Piece.Card(card),
      player.player, Location.PlayArea(player.player),
      Location.PlayArea(recipient))).isEmpty))

  /** The participants the deal's adviser moves would leave over their
    * adviser limit, in participant order (ruling 17). The limit is read on
    * the state after the moves, made by the settlement's own `Give`s, so a
    * moved card that changes a limit counts. Only a player who gives or
    * receives an adviser is judged. A move that no longer applies (its
    * author gave the card away) is left out; settlement refuses it. */
  def overAdviserLimit(catalog: ExecutableCatalog, state: ReadyGame,
      deal: DealState, limits: AdviserLimits): Vector[PlayerId] =
    val moves = adviserMoves(deal)
    val touched = moves.flatMap((from, to, _) => Vector(from, to)).toSet
    if touched.isEmpty then Vector.empty
    else
      val executor = new OperationExecutor()
      val after = moves.foldLeft(state)((now, move) =>
        executor.execute(now, adviserGive.tupled(move)).getOrElse(now))
      deal.participants.filter(player => touched(player) &&
        limits.exceeded(catalog, after, player))

  /** Every adviser the deal moves: giver, recipient, card. */
  private def adviserMoves(deal: DealState)
      : Vector[(PlayerId, PlayerId, WorldCardId)] =
    deal.participants.flatMap(author =>
      deal.terms(author).transfers.flatMap(transfer =>
        transfer.advisers.map((author, transfer.recipient, _))))

  /** `author` gives `card` to `recipient`, keeping its face. Required: a
    * refused adviser rejects the settlement rather than being skipped. The
    * bounds never offer one a restriction refuses. */
  private def adviserGive(author: PlayerId, recipient: PlayerId,
      card: WorldCardId): CoreOperation =
    Give(Piece.Card(card), author, Location.PlayArea(author),
      Location.PlayArea(recipient), required = true)

  /** The participants `author` may offer Citizenship: the other Exiles,
    * when `author` holds the Grand Scepter. The holder never names
    * themself; the Scepter's Action is theirs for that. */
  private def offerable(state: ReadyGame, author: PlayerId,
      participants: Vector[PlayerId]): Vector[PlayerId] =
    val holder = state.game.current.player(author)
      .exists(_.relics.exists(_.id == TheGrandScepterCard.id))
    if !holder then Vector.empty
    else participants.filter(other => other != author &&
      Imperials.role(state, other).contains(Role.Exile))

  /** What `author` may promise to reveal: their facedown advisers and held
    * relics, and site relics they know that are still at that site.
    */
  private def disclosable(state: ReadyGame,
      player: PlayerState): Vector[NegotiationDisclosureRef] =
    val advisers = player.advisers.collect:
      case DenizenState(id, Orientation.FaceDown, _) =>
        NegotiationDisclosureRef.Adviser(player.player, id): NegotiationDisclosureRef
      case VisionState(id, Orientation.FaceDown) =>
        NegotiationDisclosureRef.Adviser(player.player, id): NegotiationDisclosureRef
    val held = player.relics.collect:
      case relic if relic.orientation == Orientation.FaceDown =>
        NegotiationDisclosureRef.HeldRelic(player.player, relic.id): NegotiationDisclosureRef
    val known = state.knowledge.siteRelics.getOrElse(player.player, Map.empty)
      .toVector.sortBy(_._1.value).flatMap { case (site, ids) =>
        state.game.current.map.sites.get(site).toVector.flatMap(
          _.relics.filter(relic => ids.contains(relic.id)).map(relic =>
            NegotiationDisclosureRef.SiteRelic(site, relic.id): NegotiationDisclosureRef))
      }
    advisers ++ held ++ known

  /** What an agreed deal does: every disclosure records knowledge first, while
    * the cards are still where they were disclosed, then every transfer moves:
    * favor, secrets, relics, then advisers, each keeping its face.
    * Refused (nothing recorded, the deal stays open) when an author can no
    * longer afford their terms, or a recipient would be short of warbands
    * for the sites they receive. A site's warbands and placements are the
    * procedure's next steps (`NegotiationSites.returns`, the placement
    * questions).
    */
  def settle(state: ReadyGame,
      deal: DealState): Either[OathViolation, Vector[CoreOperation]] =
    Either.cond(NegotiationSites.shortOfWarbands(state, deal).isEmpty, (),
      OathViolation.NegotiationUnavailable(
        "a recipient has too few warbands for the sites they receive"))
      .flatMap(_ => deal.participants.foldLeft[Either[OathViolation, Unit]](
        Right(())) { (result, author) => result.flatMap(_ =>
          affordable(state, author, deal.terms(author))) })
      .map(_ => knowledge(deal) ++ transfers(deal))

  private def affordable(state: ReadyGame, author: PlayerId,
      terms: NegotiationTerms): Either[OathViolation, Unit] =
    val player = state.game.current.player(author).get
    val favor = terms.transfers.map(_.favor).sum
    val secrets = terms.transfers.map(_.secrets).sum
    for
      _ <- Either.cond(favor <= SpendableFavor.of(state, author), (),
        OathViolation.InsufficientFavor(favor, SpendableFavor.of(state, author)))
      _ <- Either.cond(secrets <= player.board.faceUpSecrets, (),
        OathViolation.InsufficientSecrets(secrets,
          player.board.faceUpSecrets))
      _ <- Either.cond(terms.transfers.flatMap(_.relics).forall(id =>
        player.relics.exists(_.id == id)), (), OathViolation.NegotiationUnavailable(
        "an offered relic is no longer held by its author"))
      _ <- Either.cond(terms.transfers.flatMap(_.advisers).forall(id =>
        player.advisers.exists(_.id == id)), (),
        OathViolation.NegotiationUnavailable(
          "an offered adviser is no longer held by its author"))
      _ <- Either.cond(terms.transfers.flatMap(_.sites).forall(
        NegotiationSites.giftable(state, author).contains), (),
        OathViolation.NegotiationUnavailable(
          "an offered site is no longer held by its author's warbands"))
      _ <- Either.cond(terms.citizenship.isEmpty || (!Citizenship.ignored(state) &&
        terms.citizenship.forall(offerable(state, author,
          state.game.current.players.map(_.player)).contains)), (),
        OathViolation.NegotiationUnavailable(
          "a Citizenship offer no longer stands"))
    yield ()

  /** The players an agreed deal makes Imperial, in participant order. */
  def citizens(deal: DealState): Vector[PlayerId] =
    deal.participants.flatMap(deal.terms(_).citizenship).distinct

  private def knowledge(deal: DealState): Vector[CoreOperation] =
    deal.participants.flatMap(deal.terms(_).disclosures).map:
      case NegotiationDisclosure(recipient,
          NegotiationDisclosureRef.Adviser(owner, card)) =>
        Peek(recipient, card, Location.PlayArea(owner)): CoreOperation
      case NegotiationDisclosure(recipient,
          NegotiationDisclosureRef.HeldRelic(owner, relic)) =>
        Peek(recipient, relic, Location.PlayArea(owner)): CoreOperation
      case NegotiationDisclosure(recipient,
          NegotiationDisclosureRef.SiteRelic(site, relic)) =>
        Peek(recipient, relic, Location.Site(site)): CoreOperation

  private def transfers(deal: DealState): Vector[CoreOperation] =
    deal.participants.flatMap { author =>
      deal.terms(author).transfers.flatMap { transfer =>
        val favor = Option.when(transfer.favor > 0)(Give(Piece.Favor(
          transfer.favor), author, Location.PlayArea(author),
          Location.PlayArea(transfer.recipient)): CoreOperation).toVector
        // Faceup secrets only, which keep their side (rulings 6 and 31):
        // `Give` names no side, so this is the move a `Give` wraps.
        val secrets = Option.when(transfer.secrets > 0)(Move(
          Piece.Secrets(transfer.secrets),
          PositionedLocation(Location.PlayArea(author),
            side = Some(SecretSide.FaceUp)),
          PositionedLocation(Location.PlayArea(transfer.recipient)),
          by = Some(author)): CoreOperation).toVector
        val relics = transfer.relics.map(relic => Give(Piece.Card(relic),
          author, Location.PlayArea(author),
          Location.PlayArea(transfer.recipient)): CoreOperation)
        val advisers = transfer.advisers.map(
          adviserGive(author, transfer.recipient, _))
        favor ++ secrets ++ relics ++ advisers
      }
    }
