package distantlands.model

/** Where a runtime rule source sits: a site, a card at a site or with a
  * player, a banner, a foundation or a legacy. PowerUseRef remains the
  * narrower, wire-compatible identity for use-limited powers.
  */
sealed trait RuleSourceRef extends Product with Serializable
object RuleSourceRef:
  final case class Site(id: SiteId) extends RuleSourceRef
  final case class SiteCard(siteId: SiteId, id: CardId) extends RuleSourceRef
  final case class Adviser(playerId: PlayerId, id: CardId) extends RuleSourceRef
  final case class Relic(playerId: PlayerId, id: RelicId) extends RuleSourceRef
  final case class SiteRelic(siteId: SiteId, id: RelicId) extends RuleSourceRef
  final case class Edifice(siteId: SiteId, id: EdificeId) extends RuleSourceRef
  final case class Banner(id: String) extends RuleSourceRef
  final case class Foundation(number: FoundationNumber) extends RuleSourceRef
  final case class Legacy(lineageId: LineageId, id: LegacyId)
      extends RuleSourceRef
