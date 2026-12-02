package distantlands.protocol.projection

import distantlands.protocol.ProtocolDecodeFailure.InvalidValue
import ProjectionCodecSupport._

private[protocol] object WorldProjectionCodec:
  def encodePlayer(value: SetupPlayerProjection): ujson.Value = ujson.Obj(
    "playerId" -> value.playerId, "displayName" -> value.displayName,
    "role" -> value.role, "colorToken" -> value.color.key)
  def decodePlayer(raw: ujson.Value, path: String): Result[SetupPlayerProjection] = for
    value <- obj(raw, path)
    _ <- exact(value, Set("playerId", "displayName", "role", "colorToken"), path)
    playerId <- string(value, "playerId", path)
    displayName <- string(value, "displayName", path)
    role <- string(value, "role", path)
    color <- playerColor(value, "colorToken", path)
  yield SetupPlayerProjection(playerId, displayName, role, color)

  def encodeCard(value: CardDetailsProjection): ujson.Value = ujson.Obj(
    "cardId" -> value.cardId, "cardKind" -> value.cardKind, "name" -> value.name,
    "suit" -> stringOption(value.suit), "restrictions" -> stringOption(value.restrictions),
    "rulesText" -> stringOption(value.rulesText), "orientation" -> stringOption(value.orientation),
    "side" -> stringOption(value.side), "favor" -> value.favor, "secrets" -> value.secrets,
    "relicValue" -> intOption(value.relicValue), "defense" -> intOption(value.defense),
    "hidden" -> value.hidden,
    "powers" -> encoded(value.powers)(encodePowerFace),
    "warbands" -> encoded(value.warbands)(encodeForces),
    "tracking" -> option(value.tracking)(encodeTracked),
    "legacyGoal" -> option(value.legacyGoal)(goal => ujson.Obj(
      "key" -> goal.key, "text" -> goal.text)))
  def decodeCard(raw: ujson.Value, path: String): Result[CardDetailsProjection] = for
    value <- obj(raw, path)
    _ <- exact(value, Set("cardId", "cardKind", "name", "suit", "restrictions",
      "rulesText", "orientation", "side", "favor", "secrets", "relicValue",
      "defense", "hidden", "powers", "warbands", "tracking",
      "legacyGoal"), path)
    cardId <- string(value, "cardId", path)
    kind <- string(value, "cardKind", path)
    name <- string(value, "name", path)
    suit <- optional(value, "suit", path)(string)
    restrictions <- optional(value, "restrictions", path)(string)
    rulesText <- optional(value, "rulesText", path)(string)
    orientation <- optional(value, "orientation", path)(string)
    side <- optional(value, "side", path)(string)
    favor <- int(value, "favor", path)
    secrets <- int(value, "secrets", path)
    relicValue <- optional(value, "relicValue", path)(int)
    defense <- optional(value, "defense", path)(int)
    hidden <- bool(value, "hidden", path)
    powerRaws <- array(value, "powers", path)
    powers <- traverse(powerRaws, s"$path.powers")(decodePowerFace)
    warbandRaws <- array(value, "warbands", path)
    warbands <- traverse(warbandRaws, s"$path.warbands")(decodeForces)
    tracking <- optional(value, "tracking", path)(decodeTracked)
    goal <- optional(value, "legacyGoal", path)(decodeGoal)
  yield CardDetailsProjection(cardId, kind, name, suit, restrictions, rulesText,
    orientation, side, favor, secrets, relicValue, defense, hidden, powers,
    warbands, tracking, goal)

  private def decodeGoal(raw: ujson.Value, path: String)
      : Result[LegacyGoalProjection] = for
    value <- obj(raw, path)
    _ <- exact(value, Set("key", "text"), path)
    key <- string(value, "key", path)
    text <- string(value, "text", path)
  yield LegacyGoalProjection(key, text)

  private def encodeTracked(value: TrackedPawnProjection): ujson.Value =
    ujson.Obj("playerId" -> value.playerId, "colorToken" -> value.color.key,
      "label" -> value.label)
  private def decodeTracked(raw: ujson.Value, path: String)
      : Result[TrackedPawnProjection] = for
    value <- obj(raw, path)
    _ <- exact(value, Set("playerId", "colorToken", "label"), path)
    playerId <- string(value, "playerId", path)
    color <- playerColor(value, "colorToken", path)
    label <- string(value, "label", path)
  yield TrackedPawnProjection(playerId, color, label)

  private def encodePowerFace(value: PowerFaceProjection): ujson.Value =
    ujson.Obj("text" -> value.text, "cost" -> encoded(value.cost)(ujson.Str(_)),
      "persistent" -> value.persistent,
      "modifier" -> option(value.modifier)(encodeModifier))
  private def decodePowerFace(raw: ujson.Value, path: String)
      : Result[PowerFaceProjection] = for
    value <- obj(raw, path)
    _ <- exact(value, Set("text", "cost", "persistent", "modifier"), path)
    text <- string(value, "text", path)
    cost <- strings(value, "cost", path)
    persistent <- bool(value, "persistent", path)
    modifier <- optional(value, "modifier", path)(decodeModifier)
  yield PowerFaceProjection(text, cost, persistent, modifier)

  private def encodeModifier(value: ModifierMarkProjection): ujson.Value =
    value match
      case ModifierMarkProjection.Action(actions) => ujson.Obj(
        "kind" -> "action", "actions" -> encoded(actions)(ujson.Str(_)))
      case ModifierMarkProjection.BattlePlan(sides) => ujson.Obj(
        "kind" -> "battle-plan", "sides" -> encoded(sides)(ujson.Str(_)))
  private def decodeModifier(raw: ujson.Value, path: String)
      : Result[ModifierMarkProjection] = for
    value <- obj(raw, path)
    kind <- string(value, "kind", path)
    mark <- kind match
      case "action" => exact(value, Set("kind", "actions"), path).flatMap(_ =>
        strings(value, "actions", path).map(ModifierMarkProjection.Action(_)))
      case "battle-plan" => exact(value, Set("kind", "sides"), path).flatMap(_ =>
        strings(value, "sides", path).map(ModifierMarkProjection.BattlePlan(_)))
      case other => Left(InvalidValue(s"$path.kind",
        s"unknown modifier kind $other"))
  yield mark

  private def encodePower(value: SitePowerProjection): ujson.Value = ujson.Obj(
    "kind" -> value.kind, "label" -> value.label,
    "description" -> stringOption(value.description), "id" -> value.id)
  private def decodePower(raw: ujson.Value, path: String): Result[SitePowerProjection] = for
    value <- obj(raw, path)
    _ <- exact(value, Set("kind", "label", "description", "id"), path)
    kind <- string(value, "kind", path); label <- string(value, "label", path)
    description <- optionalString(value, "description", path)
    id <- string(value, "id", path)
  yield SitePowerProjection(kind, label, description, id)

  private def encodeSiteCard(value: SiteCardProjection): ujson.Value = ujson.Obj(
    "denizenId" -> value.cardId, "label" -> value.label,
    "details" -> option(value.details)(encodeCard))
  private def decodeSiteCard(raw: ujson.Value, path: String): Result[SiteCardProjection] = for
    value <- obj(raw, path); _ <- exact(value, Set("denizenId", "label", "details"), path)
    id <- string(value, "denizenId", path); label <- string(value, "label", path)
    details <- optional(value, "details", path)(decodeCard)
  yield SiteCardProjection(id, label, details)

  private def encodeRelics(value: SiteRelicsProjection): ujson.Value = ujson.Obj(
    "relics" -> encoded(value.relics)(encodeCard))
  private def decodeRelics(raw: ujson.Value, path: String): Result[SiteRelicsProjection] = for
    value <- obj(raw, path); _ <- exact(value, Set("relics"), path)
    raws <- array(value, "relics", path)
    cards <- traverse(raws, s"$path.relics")(decodeCard)
  yield SiteRelicsProjection(cards)

  /** Kind and colour are both spelled out, and the decoder checks they name
    * the same force: an Exile's own colour, or "empire" or "bandit".
    */
  private def encodeForces(value: SiteForcesProjection): ujson.Value =
    val (kind, player, color) = value match
      case SiteForcesProjection.Exile(_, playerId, color, _) =>
        ("exile", Some(playerId), color.key)
      case _: SiteForcesProjection.Imperial => ("imperial", None, "empire")
      case _: SiteForcesProjection.Bandit => ("bandit", None, "bandit")
    ujson.Obj("forceKind" -> kind, "count" -> value.count,
      "rulerPlayerId" -> stringOption(player), "label" -> value.label,
      "colorToken" -> color)
  private def decodeForces(raw: ujson.Value, path: String): Result[SiteForcesProjection] = for
    value <- obj(raw, path)
    _ <- exact(value, Set("forceKind", "count", "rulerPlayerId", "label",
      "colorToken"), path)
    kind <- string(value, "forceKind", path); count <- int(value, "count", path)
    player <- optionalString(value, "rulerPlayerId", path)
    label <- string(value, "label", path); color <- string(value, "colorToken", path)
    _ <- Either.cond(count > 0, (), distantlands.protocol.ProtocolDecodeFailure.InvalidValue(
      s"$path.count", "expected positive integer"))
    forces <- ((kind, player, color) match {
      case ("exile", Some(playerId), _) =>
        playerColor(value, "colorToken", path).map(
          SiteForcesProjection.Exile(count, playerId, _, label))
      case ("imperial", None, "empire") =>
        Right(SiteForcesProjection.Imperial(count, label))
      case ("bandit", None, "bandit") =>
        Right(SiteForcesProjection.Bandit(count, label))
      case _ => Left(distantlands.protocol.ProtocolDecodeFailure.InvalidValue(path,
        "force and color tokens do not agree"))
    }): Result[SiteForcesProjection]
  yield forces

  def encodeSite(value: SetupSiteProjection): ujson.Value = ujson.Obj(
    "siteId" -> value.siteId, "label" -> value.label,
    "looseFavor" -> value.looseFavor, "looseSecrets" -> value.looseSecrets,
    "denizenCapacity" -> value.denizenCapacity, "relicCapacity" -> value.relicCapacity,
    "defense" -> value.defense, "recoverDifficulty" -> intOption(value.recoverDifficulty),
    "forgeCost" -> option(value.forgeCost)(cost => ujson.Obj(
      "favor" -> cost.favor, "secrets" -> cost.secrets)),
    "powers" -> encoded(value.powers)(encodePower),
    "forces" -> option(value.forces)(encodeForces),
    "festival" -> value.festival,
    "printsStartingResources" -> value.printsStartingResources,
    "denizens" -> encoded(value.denizens)(encodeSiteCard), "relics" -> encodeRelics(value.relics))
  def decodeSite(raw: ujson.Value, path: String): Result[SetupSiteProjection] = for
    value <- obj(raw, path)
    _ <- exact(value, Set("siteId", "label", "looseFavor", "looseSecrets",
      "denizenCapacity", "relicCapacity", "defense", "recoverDifficulty", "forgeCost",
      "powers", "forces", "festival", "printsStartingResources", "denizens",
      "relics"), path)
    siteId <- string(value, "siteId", path); label <- string(value, "label", path)
    favor <- int(value, "looseFavor", path); secrets <- int(value, "looseSecrets", path)
    denizenCapacity <- int(value, "denizenCapacity", path)
    relicCapacity <- int(value, "relicCapacity", path); defense <- int(value, "defense", path)
    recover <- optional(value, "recoverDifficulty", path)(int)
    forge <- optional(value, "forgeCost", path) { (raw, child) => for
      cost <- obj(raw, child); _ <- exact(cost, Set("favor", "secrets"), child)
      favor <- int(cost, "favor", child); secrets <- int(cost, "secrets", child)
    yield ForgeCostProjection(favor, secrets) }
    powerRaws <- array(value, "powers", path)
    powers <- traverse(powerRaws, s"$path.powers")(decodePower)
    forces <- optional(value, "forces", path)(decodeForces)
    festival <- bool(value, "festival", path)
    prints <- bool(value, "printsStartingResources", path)
    denizenRaws <- array(value, "denizens", path)
    denizens <- traverse(denizenRaws, s"$path.denizens")(decodeSiteCard)
    relicRaw <- field(value, "relics", path); relics <- decodeRelics(relicRaw, s"$path.relics")
  yield SetupSiteProjection(siteId, label, favor, secrets, denizenCapacity,
    relicCapacity, denizens, relics, defense, recover, forge, powers, forces,
    festival, prints)

  def encodeRegion(value: SetupRegionProjection): ujson.Value = ujson.Obj(
    "regionId" -> value.regionId, "discardCount" -> value.discardCount,
    "discardTopCardKind" -> stringOption(value.discardTopCardKind),
    "discardCards" -> encoded(value.discardCards)(encodeCard),
    "sites" -> encoded(value.sites)(encodeSite),
    "emptySlots" -> value.emptySlots)
  def decodeRegion(raw: ujson.Value, path: String): Result[SetupRegionProjection] = for
    value <- obj(raw, path)
    _ <- exact(value, Set("regionId", "discardCount", "discardTopCardKind",
      "discardCards", "sites", "emptySlots"), path)
    region <- string(value, "regionId", path); count <- int(value, "discardCount", path)
    top <- optional(value, "discardTopCardKind", path)(string)
    cardRaws <- array(value, "discardCards", path)
    cards <- traverse(cardRaws, s"$path.discardCards")(decodeCard)
    raws <- array(value, "sites", path); sites <- traverse(raws, s"$path.sites")(decodeSite)
    emptySlots <- int(value, "emptySlots", path)
  yield SetupRegionProjection(region, sites, count, top, cards, emptySlots)

  def encodeBoard(value: PlayerBoardProjection): ujson.Value = ujson.Obj(
    "playerId" -> value.playerId, "warbands" -> value.warbands, "favor" -> value.favor,
    "faceUpSecrets" -> value.faceUpSecrets, "faceDownSecrets" -> value.faceDownSecrets,
    "committedSecrets" -> value.committedSecrets, "totalSecrets" -> value.totalSecrets,
    "supply" -> value.supply,
    "advisers" -> encoded(value.advisers)(encodeCard),
    "relics" -> encoded(value.relics)(encodeCard),
    "revealedVisions" -> encoded(value.revealedVisions)(encodeCard),
    "banners" -> encoded(value.banners)(b => ujson.Obj(
      "banner" -> b.key, "face" -> b.face,
      "holderPlayerId" -> stringOption(b.holderPlayerId),
      "resources" -> b.resources)),
    "bankedWarbands" -> value.bankedWarbands,
    "siteWarbands" -> value.siteWarbands,
    "restSupplyBase" -> value.restSupplyBase,
    "supplyBands" -> encoded(value.supplyBands)(encodeBand),
    "adviserLimit" -> value.adviserLimit,
    "legacies" -> encoded(value.legacies)(encodeCard))
  def decodeBoard(raw: ujson.Value, path: String): Result[PlayerBoardProjection] = for
    value <- obj(raw, path)
    _ <- exact(value, Set("playerId", "warbands", "favor", "faceUpSecrets",
      "faceDownSecrets", "committedSecrets", "totalSecrets", "supply", "advisers", "relics",
      "revealedVisions", "banners", "bankedWarbands",
      "siteWarbands", "restSupplyBase", "supplyBands", "adviserLimit",
      "legacies"), path)
    player <- string(value, "playerId", path); warbands <- int(value, "warbands", path)
    favor <- int(value, "favor", path); up <- int(value, "faceUpSecrets", path)
    down <- int(value, "faceDownSecrets", path)
    committed <- int(value, "committedSecrets", path)
    total <- int(value, "totalSecrets", path); supply <- int(value, "supply", path)
    adviserRaws <- array(value, "advisers", path)
    advisers <- traverse(adviserRaws, s"$path.advisers")(decodeCard)
    relicRaws <- array(value, "relics", path); relics <- traverse(relicRaws, s"$path.relics")(decodeCard)
    visionRaws <- array(value, "revealedVisions", path)
    visions <- traverse(visionRaws, s"$path.revealedVisions")(decodeCard)
    bannerRaws <- array(value, "banners", path)
    banners <- traverse(bannerRaws, s"$path.banners") { (raw, child) => for
      row <- obj(raw, child); _ <- exact(row,
        Set("banner", "face", "holderPlayerId", "resources"), child)
      key <- string(row, "banner", child); face <- string(row, "face", child)
      holder <- optionalString(row, "holderPlayerId", child)
      resources <- int(row, "resources", child)
    yield BannerProjection(key, face, holder, resources) }
    banked <- int(value, "bankedWarbands", path)
    atSites <- int(value, "siteWarbands", path)
    restBase <- int(value, "restSupplyBase", path)
    bandRaws <- array(value, "supplyBands", path)
    bands <- traverse(bandRaws, s"$path.supplyBands")(decodeBand)
    limit <- int(value, "adviserLimit", path)
    legacyRaws <- array(value, "legacies", path)
    legacies <- traverse(legacyRaws, s"$path.legacies")(decodeCard)
  yield PlayerBoardProjection(player, warbands, favor, up, down, committed, total, supply,
    advisers, relics, visions, banners, banked, atSites, restBase, bands, limit,
    legacies)
