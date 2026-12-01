package distantlands.protocol.projection

import scala.util.control.NonFatal

import distantlands.protocol.{ChronicleEntryCodec, ChronicleFoundation,
  ProtocolDecodeFailure}
import distantlands.protocol.ProtocolDecodeFailure.MalformedJson
import ProjectionCodecSupport._
import WorldProjectionCodec._
import ActionProjectionCodec._

object GameProjectionCodec:
  private val Fields = Set(
    "gameId", "nextSequence", "phase", "activeParticipantId", "players", "world",
    "pawnLocations", "ready",
    "worldDeckCount", "worldDeckTopCardKind", "playerBoards",
    "oathkeeper", "banners",
    "favorBanks", "tracks",
    "relicDeckCount", "temporaryHandPreview",
    "walkerDecision", "walkerWaiting", "viewerPlayerId",
    "supplyMaximum", "supplyBands", "undo", "redo", "logRevision",
    "consentWaiting", "consentPrompt", "consentPreferences", "chronicle",
    "planAidPrompt", "foundations", "publicLegacies", "reliquary",
    "publicPreview", "chronicleDetails")

  def encode(value: GameProjection): String = ujson.write(encodeValue(value))
  def decode(json: String): Either[ProtocolDecodeFailure, GameProjection] =
    try decodeValue(ujson.read(json), "$")
    catch { case NonFatal(error) => Left(MalformedJson.of(error)) }

  private[projection] def encodeValue(value: GameProjection): ujson.Value =
    val result = ujson.Obj(
    "gameId" -> value.gameId, "nextSequence" -> ujson.Num(value.nextSequence.toDouble),
    "phase" -> value.phase, "activeParticipantId" -> stringOption(value.activeParticipantId),
    "players" -> encoded(value.players)(encodePlayer),
    "world" -> encoded(value.world)(encodeRegion),
    "pawnLocations" -> encoded(value.pawnLocations)(p => ujson.Obj(
      "playerId" -> p.playerId, "siteId" -> p.siteId)),
    "ready" -> value.ready,
    "worldDeckCount" -> value.worldDeckCount,
    "worldDeckTopCardKind" -> stringOption(value.worldDeckTopCardKind),
    "playerBoards" -> encoded(value.playerBoards)(encodeBoard),
    "oathkeeper" -> option(value.oathkeeper)(o => ujson.Obj(
      "goal" -> o.goal, "holderPlayerId" -> stringOption(o.holderPlayerId),
      "side" -> o.side,
      "winnerPlayerId" -> stringOption(o.winnerPlayerId),
      "winnerVictoryKind" -> stringOption(o.winnerVictoryKind))),
    "banners" -> encoded(value.banners)(b => ujson.Obj(
      "banner" -> b.key, "face" -> b.face,
      "holderPlayerId" -> stringOption(b.holderPlayerId), "resources" -> b.resources)),
    "favorBanks" -> encoded(value.favorBanks)(b => ujson.Obj(
      "suit" -> b.suit, "count" -> b.count)),
    "tracks" -> option(value.tracks)(t => ujson.Obj(
      "round" -> t.round, "visionsDrawn" -> t.visionsDrawn,
      "usurperLimited" -> t.usurperLimited, "limiterRound" -> t.limiterRound,
      "firstPlayerId" -> t.firstPlayerId)),
    "relicDeckCount" -> value.relicDeckCount,
    "temporaryHandPreview" -> encoded(value.temporaryHandPreview)(encodeCard),
    "walkerDecision" -> option(value.walkerDecision)(encodeWalkerDecision),
    "walkerWaiting" -> option(value.walkerWaiting)(encodeWalkerWaiting),
    "supplyMaximum" -> value.supplyMaximum,
    "supplyBands" -> encoded(value.supplyBands)(encodeBand),
    "undo" -> option(value.undo)(offer => ujson.Obj("note" -> offer.note)),
    "redo" -> option(value.redo)(offer => ujson.Obj("note" -> offer.note)),
    "logRevision" -> option(value.logRevision)(revision =>
      ujson.Num(revision.toDouble)),
    "consentWaiting" -> option(value.consentWaiting)(
      ConsentProjectionCodec.encodeWaiting),
    "consentPrompt" -> option(value.consentPrompt)(
      ConsentProjectionCodec.encodePrompt),
    "consentPreferences" -> encoded(value.consentPreferences)(
      ConsentProjectionCodec.encodePreferences),
    "chronicle" -> option(value.chronicle)(encodeChronicle),
    "foundations" -> encoded(value.foundations)(f => ujson.Obj(
      "number" -> f.number, "face" -> f.face, "name" -> f.name,
      "rulesText" -> f.rulesText)),
    "publicLegacies" -> encoded(value.publicLegacies)(
      WorldProjectionCodec.encodeCard),
    "reliquary" -> encoded(value.reliquary)(WorldProjectionCodec.encodeCard),
    "publicPreview" -> option(value.publicPreview)(encodePublicPreview),
    "chronicleDetails" -> option(value.chronicleDetails)(
      ChronicleDetailsCodec.encode),
    "viewerPlayerId" -> stringOption(value.viewerPlayerId),
    "planAidPrompt" -> option(value.planAidPrompt)(
      PlanAidProjectionCodec.encodePrompt))
    result

  private[projection] def decodeValue(raw: ujson.Value, path: String): Result[GameProjection] = for
    value <- obj(raw, path); _ <- exact(value, Fields, path)
    game <- string(value, "gameId", path); sequence <- long(value, "nextSequence", path)
    phase <- string(value, "phase", path); active <- optionalString(value, "activeParticipantId", path)
    playerRaws <- array(value, "players", path); players <- traverse(playerRaws, s"$path.players")(decodePlayer)
    regionRaws <- array(value, "world", path); world <- traverse(regionRaws, s"$path.world")(decodeRegion)
    pawnRaws <- array(value, "pawnLocations", path)
    pawns <- traverse(pawnRaws, s"$path.pawnLocations") { (raw, child) => for
      row <- obj(raw, child); _ <- exact(row, Set("playerId", "siteId"), child)
      player <- string(row, "playerId", child); site <- string(row, "siteId", child)
    yield PawnLocationProjection(player, site) }
    ready <- bool(value, "ready", path)
    deckCount <- int(value, "worldDeckCount", path)
    deckTop <- optional(value, "worldDeckTopCardKind", path)(string)
    boardRaws <- array(value, "playerBoards", path)
    boards <- traverse(boardRaws, s"$path.playerBoards")(decodeBoard)
    oathkeeper <- optional(value, "oathkeeper", path)(decodeOathkeeper)
    bannerRaws <- array(value, "banners", path)
    banners <- traverse(bannerRaws, s"$path.banners")(decodeBanner)
    bankRaws <- array(value, "favorBanks", path)
    banks <- traverse(bankRaws, s"$path.favorBanks") { (raw, child) => for
      row <- obj(raw, child); _ <- exact(row, Set("suit", "count"), child)
      suit <- string(row, "suit", child); count <- int(row, "count", child)
    yield FavorBankProjection(suit, count) }
    tracks <- optional(value, "tracks", path) { (raw, child) => for
      row <- obj(raw, child); _ <- exact(row, Set("round", "visionsDrawn",
        "usurperLimited", "limiterRound", "firstPlayerId"), child)
      round <- int(row, "round", child); visions <- int(row, "visionsDrawn", child)
      limited <- bool(row, "usurperLimited", child); limiter <- int(row, "limiterRound", child)
      first <- string(row, "firstPlayerId", child)
    yield GameTracksProjection(round, visions, limited, limiter, first) }
    relicDeck <- int(value, "relicDeckCount", path)
    previewRaws <- array(value, "temporaryHandPreview", path)
    preview <- traverse(previewRaws, s"$path.temporaryHandPreview")(decodeCard)
    walkerDecision <- optional(value, "walkerDecision", path)(decodeWalkerDecision)
    walkerWaiting <- optional(value, "walkerWaiting", path)(decodeWalkerWaiting)
    viewer <- optional(value, "viewerPlayerId", path)(string)
    supplyMaximum <- int(value, "supplyMaximum", path)
    bandRaws <- array(value, "supplyBands", path)
    bands <- traverse(bandRaws, s"$path.supplyBands")(decodeBand)
    undo <- optional(value, "undo", path)(decodeStepOffer)
    redo <- optional(value, "redo", path)(decodeStepOffer)
    logRevision <- field(value, "logRevision", path).flatMap:
      case ujson.Null => Right(None)
      case _ => long(value, "logRevision", path).map(Some(_))
    consentWaiting <- optional(value, "consentWaiting", path)(
      ConsentProjectionCodec.decodeWaiting)
    consentPrompt <- optional(value, "consentPrompt", path)(
      ConsentProjectionCodec.decodePrompt)
    preferenceRaws <- array(value, "consentPreferences", path)
    consentPreferences <- traverse(preferenceRaws,
      s"$path.consentPreferences")(ConsentProjectionCodec.decodePreferences)
    chronicle <- optional(value, "chronicle", path)(decodeChronicle)
    planAidPrompt <- optional(value, "planAidPrompt", path)(
      PlanAidProjectionCodec.decodePrompt)
    foundationRaws <- array(value, "foundations", path)
    foundations <- traverse(foundationRaws, s"$path.foundations")(
      decodeFoundation)
    publicRaws <- array(value, "publicLegacies", path)
    publicLegacies <- traverse(publicRaws, s"$path.publicLegacies")(
      WorldProjectionCodec.decodeCard)
    reliquaryRaws <- array(value, "reliquary", path)
    reliquary <- traverse(reliquaryRaws, s"$path.reliquary")(
      WorldProjectionCodec.decodeCard)
    publicPreview <- optional(value, "publicPreview", path)(
      decodePublicPreview)
    // Required: a snapshot without it is refused (Chronicle Details
    // design, slice 1).
    chronicleDetails <- optional(value, "chronicleDetails", path)(
      ChronicleDetailsCodec.decode)
  yield GameProjection(game, sequence, phase, active, players, world, pawns,
    ready,
    deckCount, deckTop, boards, oathkeeper, banners,
    banks, tracks, relicDeck, preview,
    walkerDecision, walkerWaiting, viewer,
    supplyMaximum, bands, undo, redo, logRevision,
    consentWaiting, consentPrompt, consentPreferences, chronicle,
    planAidPrompt, foundations, publicLegacies, reliquary, publicPreview,
    chronicleDetails)

  private def encodePublicPreview(value: PublicPreviewProjection): ujson.Value =
    ujson.Obj("sections" -> encoded(value.sections)(section =>
      ujson.Obj("title" -> section.title, "cards" ->
        encoded(section.cards)(WorldProjectionCodec.encodeCard))))

  private def decodePublicPreview(raw: ujson.Value, path: String)
      : Result[PublicPreviewProjection] = for
    row <- obj(raw, path)
    _ <- exact(row, Set("sections"), path)
    sectionRaws <- array(row, "sections", path)
    sections <- traverse(sectionRaws, s"$path.sections")(decodeSection)
  yield PublicPreviewProjection(sections)

  private def decodeSection(raw: ujson.Value, path: String)
      : Result[PublicPreviewSection] = for
    row <- obj(raw, path)
    _ <- exact(row, Set("title", "cards"), path)
    title <- string(row, "title", path)
    cardRaws <- array(row, "cards", path)
    cards <- traverse(cardRaws, s"$path.cards")(WorldProjectionCodec.decodeCard)
  yield PublicPreviewSection(title, cards)

  private def decodeFoundation(raw: ujson.Value, path: String)
      : Result[FoundationProjection] = for
    row <- obj(raw, path)
    _ <- exact(row, Set("number", "face", "name", "rulesText"), path)
    number <- int(row, "number", path)
    // A face is spelled as a Chronicle's summary spells it.
    face <- string(row, "face", path).filterOrElse(ChronicleFoundation.faces,
      ProtocolDecodeFailure.InvalidValue(s"$path.face", "unknown face"))
    name <- string(row, "name", path)
    rulesText <- string(row, "rulesText", path)
  yield FoundationProjection(number, face, name, rulesText)

  private def encodeChronicle(value: ChronicleProjection): ujson.Value =
    ujson.Obj("name" -> value.name, "startingDigest" -> value.startingDigest,
      "evolved" -> option(value.evolved)(ChronicleEntryCodec.encodeValue))

  private def decodeChronicle(raw: ujson.Value, path: String)
      : Result[ChronicleProjection] = for
    row <- obj(raw, path)
    _ <- exact(row, Set("name", "startingDigest", "evolved"), path)
    name <- string(row, "name", path)
    digest <- string(row, "startingDigest", path)
    evolved <- optional(row, "evolved", path)(
      ChronicleEntryCodec.decodeValue)
  yield ChronicleProjection(name, digest, evolved)

  private def decodeStepOffer(raw: ujson.Value, path: String)
      : Result[StepOfferProjection] = for
    row <- obj(raw, path); _ <- exact(row, Set("note"), path)
    note <- string(row, "note", path)
  yield StepOfferProjection(note)

  private def decodeOathkeeper(raw: ujson.Value, path: String): Result[OathkeeperProjection] = for
    v <- obj(raw, path); _ <- exact(v, Set("goal", "holderPlayerId", "side",
      "winnerPlayerId", "winnerVictoryKind"), path)
    goal <- string(v, "goal", path); holder <- optionalString(v, "holderPlayerId", path)
    side <- string(v, "side", path)
    winner <- optionalString(v, "winnerPlayerId", path); kind <- optionalString(v, "winnerVictoryKind", path)
  yield OathkeeperProjection(goal, holder, side, winner, kind)
  private def decodeBanner(raw: ujson.Value, path: String): Result[BannerProjection] = for
    v <- obj(raw, path); _ <- exact(v, Set("banner", "face", "holderPlayerId", "resources"), path)
    key <- string(v, "banner", path); face <- string(v, "face", path)
    holder <- optionalString(v, "holderPlayerId", path); resources <- int(v, "resources", path)
  yield BannerProjection(key, face, holder, resources)
