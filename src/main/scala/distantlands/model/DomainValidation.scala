package distantlands.model

sealed trait DomainProblem extends Product with Serializable
object DomainProblem:
  /** `region` holds more sites than its `expected` slots. Fewer is no
    * problem: a slot may be empty. */
  final case class WrongRegionSize(
      region: Region,
      expected: Int,
      actual: Int
  ) extends DomainProblem

  final case class DuplicateMapSite(site: SiteId) extends DomainProblem
  final case class MissingSiteState(site: SiteId) extends DomainProblem
  final case class ExtraSiteState(site: SiteId) extends DomainProblem
  final case class DuplicatePlayer(player: PlayerId) extends DomainProblem
  final case class DuplicateLineage(lineage: LineageId) extends DomainProblem
  final case class LineageKeyMismatch(key: LineageId, stateId: LineageId)
      extends DomainProblem
  final case class MissingFoundation(number: FoundationNumber)
      extends DomainProblem
  final case class DuplicateAtlasSite(site: SiteId) extends DomainProblem
  final case class SiteInMapAndAtlas(site: SiteId) extends DomainProblem
  final case class UnknownPlayerLineage(
      player: PlayerId,
      lineage: LineageId
  ) extends DomainProblem
  final case class PawnOutsideMap(player: PlayerId, site: SiteId)
      extends DomainProblem
  final case class UnknownForceLineage(site: SiteId, lineage: LineageId)
      extends DomainProblem
  final case class UnknownActivePlayer(player: PlayerId) extends DomainProblem
  final case class UnknownRoundStarter(player: PlayerId) extends DomainProblem
  final case class UnknownPeoplesFavorHolder(player: PlayerId)
      extends DomainProblem
  final case class UnknownDarkestSecretHolder(player: PlayerId)
      extends DomainProblem
  final case class UnknownTitleHolder(player: PlayerId) extends DomainProblem
  final case class UnknownTemporaryHandOwner(player: PlayerId)
      extends DomainProblem
  final case class MultipleChancellors(lineages: Vector[LineageId])
      extends DomainProblem
  /** The Usurper side is an Exile's only (CR p. 16): a player who becomes
    * Imperial flips it back to Oathkeeper at once (CR p. 34). The Chronicle
    * Phase is exempt: it crowns the Usurper winner after the game has ended,
    * and the title resets for the next game. */
  final case class ImperialUsurper(player: PlayerId) extends DomainProblem
  final case class CardProblem(problem: CardIndexProblem) extends DomainProblem

object DomainValidation:
  /** The first value `values` holds a second time, at its second place:
    * the one a uniqueness check names. */
  def firstDuplicate[A](values: Vector[A]): Option[A] =
    val seen = scala.collection.mutable.HashSet.empty[A]
    values.find(value => !seen.add(value))

  import DomainProblem._

  def validate(
      game: OathGame,
      expectedCards: Set[CardId] = Set.empty
  ): Vector[DomainProblem] =
    val problems = Vector.newBuilder[DomainProblem]
    val map = game.current.map

    Region.all.foreach { region =>
      val actual = map.sitesIn(region).size
      if actual > region.slots then
        problems += WrongRegionSize(region, region.slots, actual)
    }

    map.inPlay
      .groupBy(identity)
      .toVector
      .collect { case (site, occurrences) if occurrences.size > 1 => site }
      .sortBy(_.value)
      .foreach(site => problems += DuplicateMapSite(site))

    val inPlay = map.inPlay.toSet
    (inPlay -- map.sites.keySet).toVector.sortBy(_.value).foreach { site =>
      problems += MissingSiteState(site)
    }
    (map.sites.keySet -- inPlay).toVector.sortBy(_.value).foreach { site =>
      problems += ExtraSiteState(site)
    }

    val atlasSites = game.campaign.atlas.entries.collect:
      case stored: AtlasEntry.StoredSite => stored.id
    atlasSites
      .groupBy(identity)
      .toVector
      .collect { case (site, occurrences) if occurrences.size > 1 => site }
      .sortBy(_.value)
      .foreach(site => problems += DuplicateAtlasSite(site))
    (inPlay intersect atlasSites.toSet).toVector.sortBy(_.value).foreach:
      site =>
        problems += SiteInMapAndAtlas(site)

    FoundationNumber.all.foreach { number =>
      if !game.campaign.foundations.contains(number) then
        problems += MissingFoundation(number)
    }

    game.campaign.lineages.toVector
      .sortBy(_._1.value)
      .foreach { case (key, lineage) =>
        if key != lineage.id then
          problems += LineageKeyMismatch(key, lineage.id)
      }

    game.current.players
      .groupBy(_.player)
      .toVector
      .collect { case (player, occurrences) if occurrences.size > 1 => player }
      .sortBy(_.value)
      .foreach(player => problems += DuplicatePlayer(player))
    game.current.players
      .groupBy(_.lineage)
      .toVector
      .collect:
        case (lineage, occurrences) if occurrences.size > 1 => lineage
      .sortBy(_.value)
      .foreach(lineage => problems += DuplicateLineage(lineage))

    game.current.players.foreach { player =>
      if !game.campaign.lineages.contains(player.lineage) then
        problems += UnknownPlayerLineage(player.player, player.lineage)
      player.pawnSite.foreach { site =>
        if !inPlay.contains(site) then
          problems += PawnOutsideMap(player.player, site)
      }
    }

    val playerIds = game.current.players.iterator.map(_.player).toSet
    (game.current.temporaryHands.keySet ++ game.current.legacyHands.keySet
      -- playerIds).toVector
      .sortBy(_.value).foreach(player => problems += UnknownTemporaryHandOwner(player))
    if !playerIds.contains(game.current.turn.activePlayer) then
      problems += UnknownActivePlayer(game.current.turn.activePlayer)
    if !playerIds.contains(game.current.tracks.roundStarter) then
      problems += UnknownRoundStarter(game.current.tracks.roundStarter)

    map.sites.toVector.sortBy(_._1.value).foreach:
      case (site, SiteState(SiteForces.Occupied(ForceKind.Exile(lineage), _), _, _, _))
          if !game.campaign.lineages.contains(lineage) =>
        problems += UnknownForceLineage(site, lineage)
      case _ => ()

    game.current.banners.peoplesFavor.holder.foreach { holder =>
      if !playerIds.contains(holder) then
        problems += UnknownPeoplesFavorHolder(holder)
    }
    game.current.banners.darkestSecret.holder.foreach { holder =>
      if !playerIds.contains(holder) then
        problems += UnknownDarkestSecretHolder(holder)
    }
    game.current.title.holder.foreach { holder =>
      if !playerIds.contains(holder) then
        problems += UnknownTitleHolder(holder)
    }

    val chancellors = game.campaign.lineages.valuesIterator
      .filter(_.role == Role.Chancellor)
      .map(_.id)
      .toVector
      .sortBy(_.value)
    if chancellors.size > 1 then
      problems += MultipleChancellors(chancellors)

    game.current.title match
      case OathkeeperState(Some(holder), TitleSide.Usurper)
          if game.current.turn.phase != Phase.Chronicle =>
        game.current.player(holder)
          .flatMap(player => game.campaign.lineages.get(player.lineage))
          .filter(_.role.isImperial)
          .foreach(_ => problems += ImperialUsurper(holder))
      case _ => ()

    CardIndex.from(game, expectedCards) match
      case Left(cardProblems) =>
        cardProblems.foreach(problem => problems += CardProblem(problem))
      case Right(_) => ()

    problems.result()
