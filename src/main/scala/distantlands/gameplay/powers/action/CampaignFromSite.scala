package distantlands.gameplay.powers.action

import distantlands.catalog.{ExecutableCatalog, PrintedPower}
import distantlands.gameplay.actions.campaign.CampaignProcedure
import distantlands.gameplay.powerresolver.QueuedStarts
import distantlands.gameplay.powers.AskOne
import distantlands.model._

/** An ACTION that campaigns from a site other than the pawn's (catalog
  * batch 8, slice 13): Wild Allies and Captains. It pays its cost onto the
  * card, asks the site, then queues a Campaign `Run` at the front of the
  * queue with the site as its origin and the card as its source, so it
  * spends no Supply. The Campaign judges its targets and force from the
  * origin, and the actor's warbands there join the force.
  *
  * The site question lists `sites` in map order, a site whose Campaign
  * would not start unavailable with why. With none that would, the ACTION
  * is unavailable with `noSite`.
  */
abstract class CampaignFromSite(power: PrintedPower, card: DenizenId)
    extends PaidAction(power):
  /** The sites the card lets its user campaign from, in map order. */
  protected def sites(catalog: ExecutableCatalog, ready: ReadyGame,
      player: PlayerId): Vector[SiteId]
  /** The menu's reason when no site's Campaign would start. */
  protected def noSite: String
  /** The card's name, for the question's heading. */
  protected def name: String

  def siteDecisionId: String
  /** "Campaign at {site}." */
  def campaignAt: NoteKey

  override def narratedDecisions: Set[String] = Set(siteDecisionId)

  def build(catalog: ExecutableCatalog, ready: ReadyGame, player: PlayerId,
      source: DecisionOptionRef)
      : Either[OathViolation, Operation] =
    build(catalog, ready, player, source, QueuedStarts.unchecked)

  override def build(catalog: ExecutableCatalog, ready: ReadyGame,
      player: PlayerId, source: DecisionOptionRef, starts: QueuedStarts)
      : Either[OathViolation, Operation] = Right(Sequence(Vector[Operation](
    Branch((live, _) => Vector(origin(site =>
        starts.refusal(live, entry(player, site))
          .map(CampaignFromSite.reason))
      .ask(player, sites(catalog, live, player))(DecisionQuery.ChooseOne(_,
        heading = Some(s"$name: choose the site to campaign at"),
        confirmVerb = Some("Campaign at")))
      .copy(passWhenEmpty = true))),
    Branch((live, pending) => origin()
      .chosen(pending.answered, inPlay(live)).toVector.map(site =>
        QueueProcedure(entry(player, site), atFront = true))),
    Note(id, states => origin().chosen(states.answered, inPlay(states.now))
      .map(site =>
        campaignAt(PowerSourceRef.Card(card), NoteArg.Site(site)))))))

  override def refusal(catalog: ExecutableCatalog, ready: ReadyGame,
      player: PlayerId, source: DecisionOptionRef, starts: QueuedStarts)
      : Option[String] =
    Option.unless(sites(catalog, ready, player).exists(site =>
      starts.refusal(ready, entry(player, site)).isEmpty))(noSite)

  /** The queued Campaign from `site`. */
  def entry(player: PlayerId, site: SiteId): QueuedProcedure =
    QueuedProcedure(player, ActionRef.Campaign,
      Vector(DecisionOptionRef.Site(site)), Some(PowerSourceRef.Card(card)),
      QueueKind.Run)

  /** The site to campaign from, shown unavailable with the reason
    * `refusal` gives. The answer names the site either way, so a reader
    * passes no reason. */
  private def origin(refusal: SiteId => Option[String] = _ => None) =
    AskOne[SiteId](siteDecisionId, site =>
      val shown = DecisionOption.Site(DecisionOptionRef.Site(site))
      refusal(site).fold[DecisionOption](shown)(reason =>
        DecisionOption.Unavailable(shown, OptionReason.Written(reason))))

  /** Every site in play: a superset of `sites`, for reading the answer. */
  private def inPlay(ready: ReadyGame): Vector[SiteId] =
    ready.game.current.map.inPlay

object CampaignFromSite:
  /** Why a site's Campaign would not start, in the player's words, about
    * that site. */
  def reason(violation: OathViolation): String = violation match
    case OathViolation.CampaignUnavailable(detail)
        if detail == CampaignProcedure.NothingToAttack =>
      "Nothing to conquer and no enemy pawn to raid"
    case OathViolation.CampaignUnavailable(detail) => detail
    case OathViolation.StartUnavailable(text) => text
    case _ => "Cannot start now"
