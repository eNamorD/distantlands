package distantlands.protocol.projection

import ProjectionCodecSupport._

private[projection] object ConsentProjectionCodec:
  def encodeAsk(value: ConsentAskProjection): ujson.Value = ujson.Obj(
    "granterPlayerIds" -> encoded(value.granterPlayerIds)(ujson.Str(_)),
    "powers" -> encoded(value.powers)(ujson.Str(_)),
    "alternatives" -> encoded(value.alternatives)(encodeOne),
    "payers" -> encoded(value.payers)(encodeOne))

  private def encodeOne(ask: ConsentAlternativeProjection): ujson.Value =
    ujson.Obj("granterPlayerId" -> ask.granterPlayerId,
      "powers" -> encoded(ask.powers)(ujson.Str(_)), "paying" -> ask.paying)

  private def decodeOnes(row: ujson.Obj, name: String, path: String)
      : Result[Vector[ConsentAlternativeProjection]] = for
    raws <- array(row, name, path)
    ones <- traverse(raws, s"$path.$name") { (entryRaw, child) => for
      entry <- obj(entryRaw, child)
      _ <- exact(entry, Set("granterPlayerId", "powers", "paying"), child)
      granter <- string(entry, "granterPlayerId", child)
      powers <- strings(entry, "powers", child)
      paying <- bool(entry, "paying", child)
    yield ConsentAlternativeProjection(granter, powers, paying) }
  yield ones

  def decodeAsk(raw: ujson.Value, path: String)
      : Result[ConsentAskProjection] = for
    row <- obj(raw, path)
    _ <- exact(row, Set("granterPlayerIds", "powers", "alternatives",
      "payers"), path)
    granters <- strings(row, "granterPlayerIds", path)
    powers <- strings(row, "powers", path)
    alternatives <- decodeOnes(row, "alternatives", path)
    payers <- decodeOnes(row, "payers", path)
  yield ConsentAskProjection(granters, powers, alternatives, payers)

  def encodeWaiting(value: ConsentWaitingProjection): ujson.Value = ujson.Obj(
    "granterPlayerIds" -> encoded(value.granterPlayerIds)(ujson.Str(_)),
    "either" -> value.either, "use" -> stringOption(value.use))

  def decodeWaiting(raw: ujson.Value, path: String)
      : Result[ConsentWaitingProjection] = for
    row <- obj(raw, path)
    _ <- exact(row, Set("granterPlayerIds", "either", "use"), path)
    granters <- strings(row, "granterPlayerIds", path)
    either <- bool(row, "either", path)
    use <- optional(row, "use", path)(string)
  yield ConsentWaitingProjection(granters, either, use)

  def encodePrompt(value: ConsentPromptProjection): ujson.Value = ujson.Obj(
    "requesterPlayerId" -> value.requesterPlayerId,
    "powers" -> encoded(value.powers)(ujson.Str(_)),
    "target" -> value.target, "adjust" -> value.adjust,
    "paying" -> value.paying, "use" -> stringOption(value.use))

  def decodePrompt(raw: ujson.Value, path: String)
      : Result[ConsentPromptProjection] = for
    row <- obj(raw, path)
    _ <- exact(row, Set("requesterPlayerId", "powers", "target", "paying",
      "use", "adjust"), path)
    requester <- string(row, "requesterPlayerId", path)
    powers <- strings(row, "powers", path)
    target <- string(row, "target", path)
    paying <- bool(row, "paying", path)
    use <- optional(row, "use", path)(string)
    adjust <- string(row, "adjust", path).flatMap(value => Either.cond(
      ConsentPromptProjection.adjustments(value), value,
      distantlands.protocol.ProtocolDecodeFailure.InvalidValue(
        s"$path.adjust",
        s"unknown adjustment '$value'")))
  yield ConsentPromptProjection(requester, powers, target, paying, use,
    adjust)

  def encodePreferences(value: ConsentPreferencesProjection): ujson.Value =
    ujson.Obj("powerId" -> value.powerId, "power" -> value.power,
      "rows" -> encoded(value.rows)(row => ujson.Obj(
        "playerId" -> row.playerId, "setting" -> row.setting)),
      "cardId" -> stringOption(value.cardId),
      "bannerKey" -> stringOption(value.bannerKey),
      "requests" -> encoded(value.requests)(row => ujson.Obj(
        "requesterPlayerId" -> row.requesterPlayerId,
        "decisionId" -> row.decisionId, "optionKind" -> row.optionKind,
        "optionId" -> row.optionId, "label" -> row.label,
        "answer" -> row.answer,
        "alsoPowers" -> encoded(row.alsoPowers)(ujson.Str(_)),
        "use" -> stringOption(row.use), "change" -> row.change)))

  def decodePreferences(raw: ujson.Value, path: String)
      : Result[ConsentPreferencesProjection] = for
    row <- obj(raw, path)
    _ <- exact(row, Set("powerId", "power", "rows", "cardId", "bannerKey",
      "requests"), path)
    powerId <- string(row, "powerId", path)
    power <- string(row, "power", path)
    rowRaws <- array(row, "rows", path)
    rows <- traverse(rowRaws, s"$path.rows") { (entryRaw, child) => for
      entry <- obj(entryRaw, child)
      _ <- exact(entry, Set("playerId", "setting"), child)
      player <- string(entry, "playerId", child)
      setting <- string(entry, "setting", child)
    yield ConsentPreferenceRowProjection(player, setting) }
    cardId <- optional(row, "cardId", path)(string)
    bannerKey <- optional(row, "bannerKey", path)(string)
    requestRaws <- array(row, "requests", path)
    requests <- traverse(requestRaws, s"$path.requests")(decodeRequest)
  yield ConsentPreferencesProjection(powerId, power, rows, cardId, bannerKey,
    requests)

  /** Every key is required; `use` is null when the request was about no
    * automatic power. */
  private def decodeRequest(raw: ujson.Value, path: String)
      : Result[ConsentRequestRowProjection] = for
    row <- obj(raw, path)
    _ <- exact(row, Set("requesterPlayerId", "decisionId", "optionKind",
      "optionId", "label", "answer", "alsoPowers", "use", "change"), path)
    requester <- string(row, "requesterPlayerId", path)
    decisionId <- string(row, "decisionId", path)
    kind <- string(row, "optionKind", path)
    id <- string(row, "optionId", path)
    label <- string(row, "label", path)
    answer <- string(row, "answer", path)
    also <- strings(row, "alsoPowers", path)
    use <- optional(row, "use", path)(string)
    change <- string(row, "change", path)
  yield ConsentRequestRowProjection(requester, decisionId, kind, id, label,
    answer, also, use, change)
