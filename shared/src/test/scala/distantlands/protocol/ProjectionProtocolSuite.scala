package distantlands.protocol

import distantlands.model.PlayerColor

import distantlands.protocol.projection._
import distantlands.testkit.Unwrap

class ProjectionProtocolSuite extends munit.FunSuite:
  /** Fails unless `candidate` encodes and decodes back to itself. */
  private def assertRoundTrips(candidate: GameProjection)(
      using munit.Location): Unit =
    assertEquals(
      GameProjectionCodec.decode(GameProjectionCodec.encode(candidate)),
      Right(candidate))

  private val hidden = CardDetailsProjection("hidden", "denizen", "Unknown",
    hidden = true)
  private val known = CardDetailsProjection("known", "denizen", "Known",
    Some("beast"), Some("none"), Some("public rule"), Some("faceup"),
    None, favor = 1, secrets = 2, defense = Some(1))
  private val projection = GameProjection(
    gameId = "game-1", nextSequence = 7, phase = "act",
    activeParticipantId = Some("red"),
    players = Vector(SetupPlayerProjection("red", "Red Exile", "exile", PlayerColor.Red)),
    world = Vector(SetupRegionProjection("cradle", Vector(SetupSiteProjection(
      "site:a", "Site A", 1, 2, 3, 2,
      Vector(SiteCardProjection("hidden", "Unknown", Some(hidden))),
      SiteRelicsProjection(Vector(known)), defense = 2,
      recoverDifficulty = Some(3), forgeCost = Some(ForgeCostProjection(1, 1)),
      powers = Vector(SitePowerProjection("rest", "Rest", Some("public"))),
      forces = Some(SiteForcesProjection.Exile(2, "red", PlayerColor.Red,
        "Red warbands")))), 1, Some("denizen"))),
    pawnLocations = Vector(PawnLocationProjection("red", "site:a")),
    ready = true, completed = false,
    activePlayerResources = Some(ActivePlayerResourcesProjection(2, 1, 1, 2, 4, 4)),
    currentSiteResources = Some(CurrentSiteResourcesProjection("site:a", 1, 2)),
    worldDeckCount = 5,
    worldDeckTopCardKind = Some("denizen"),
    playerBoards = Vector(PlayerBoardProjection("red", 3, 2, 1, 1, 2, 4, 4,
      Some("site:a"), advisers = Vector(hidden), Vector(known), Vector.empty,
      supplyBands = Vector.empty)),
    // A decided game and an unheld banner: the optional fields the other
    // fixtures leave empty.
    oathkeeper = Some(OathkeeperProjection("supremacy", Some("red"), "oathkeeper",
      false, Some("red"), Some("oathkeeper"))),
    banners = Vector(BannerProjection("peoples-favor", "mob", Some("red"), 2),
      BannerProjection("darkest-secret", "wandering-flame", None, 0)),
    favorBanks = Vector(FavorBankProjection("beast", 4)),
    tracks = Some(GameTracksProjection(round = 4, 3, false, 4, "red")),
    relicDeckCount = 21,
    temporaryHandPreview = Vector(known),
    // A partition query, the form with the most to carry: two sections with
    // minima, options with both a plain label and card details, and both
    // pieces of panel copy. Every other form has its own round trip below,
    // because every other form is now its own type.
    walkerDecision = Some(WalkerDecisionProjection("forge", "forge.assignment",
      query = Some(DecisionQueryProjection.Partition(
        Vector(DecisionSectionProjection("pay-favor", "Pay Favor", 1),
          DecisionSectionProjection("pay-secret", "Pay Secret", 1)),
        Vector(DecisionOptionProjection("denizen", "known", "Known",
            Some(known)),
          DecisionOptionProjection("button", "skip", "Skip")),
        confirmLabel = Some("Complete Forge"),
        heading = Some("Forge a relic"))),
      rollOutcome = Some(WalkerRollOutcomeProjection("campaign.attack",
        Vector(DieFace.TwoSwordsSkull), 2, None, Vector("1 skull loss"))))),
    walkerWaiting = Some(WalkerWaitingProjection(Vector("blue"), Some("Choose the Oathkeeper"))),
    supplyMaximum = 7,
    foundations = Vector(
      FoundationProjection(1, "normal", "Imperial Maps", "First.\n\nSecond."),
      FoundationProjection(3, "altered", "Public Ambitions",
        "Deal 4 legacy cards.")))


  test("the projection round trips its Chronicle, with and without the " +
      "evolved one"):
    val entry = ChronicleEntry("{}", "ab12", ChronicleSummary("Ashen Crown",
      Some(2), 20, Vector(ChronicleScore("red-lineage", 3))))
    Vector(None, Some(entry)).foreach(evolved =>
      assertRoundTrips(projection.copy(chronicle = Some(ChronicleProjection(
        "Ashen Crown", "cd34", evolved)))))

  test("a fully populated projection round-trips exactly"):
    assertRoundTrips(projection)

  test("the populated projection holds a hidden adviser, round 4 and a " +
      "one-card hand preview"):
    assert(projection.playerBoards.head.advisers.head.hidden)
    assertEquals(projection.playerBoards.head.advisers.head.name, "Unknown")
    assertEquals(projection.tracks.map(_.round), Some(4))
    assertEquals(projection.temporaryHandPreview.map(_.cardId), Vector("known"))

  test("a public preview round-trips, and a payload without one decodes to " +
      "none"):
    assertRoundTrips(projection.copy(publicPreview = Some(
      PublicPreviewProjection(Vector(
        PublicPreviewSection("Stack 1", Vector(known)),
        PublicPreviewSection("Stack 2", Vector(known.copy(cardId = "other")))))
      )))
    val raw = ujson.read(GameProjectionCodec.encode(projection))
    raw.obj.remove("publicPreview")
    assertEquals(GameProjectionCodec.decode(ujson.write(raw)).map(
      _.publicPreview), Right(None))

  test("the undo offer and the log revision round-trip"):
    assertRoundTrips(projection.copy(
      undo = Some(StepOfferProjection("Undo: p1 travelled to Buried Giant")),
      logRevision = Some(42L)))

  test("a payload without an undo offer or a log revision decodes to none"):
    val raw = ujson.read(GameProjectionCodec.encode(projection))
    raw.obj.remove("undo")
    raw.obj.remove("logRevision")
    assertEquals(GameProjectionCodec.decode(ujson.write(raw))
      .map(decoded => (decoded.undo, decoded.logRevision)), Right((None, None)))

  test("the consent parts of a projection round-trip"):
    assertRoundTrips(projection.copy(
      consentWaiting = Some(ConsentWaitingProjection(Vector("p2"),
        use = Some("Tyrant"))),
      consentPrompt = Some(ConsentPromptProjection("p1",
        Vector("Narrow Pass"), "Dunes", use = Some("Tyrant"),
        adjust = "preferences")),
      consentPreferences = Vector(ConsentPreferencesProjection(
        "site.narrow-pass.pass", "Narrow Pass",
        Vector(ConsentPreferenceRowProjection("p1", "always")),
        requests = Vector(
          ConsentRequestRowProjection("p1", "travel.destination", "site",
            "site:dunes", "Dunes", "refused", Vector("Secret Police"), None,
            "open"),
          ConsentRequestRowProjection("p1", "power-use.tyrant", "button",
            "use", "Use", "allowed", Vector.empty, Some("Tyrant"),
            "automatic"))),
        ConsentPreferencesProjection("denizen.secret-police",
          "Secret Police", Vector(ConsentPreferenceRowProjection("p1",
            "never")), Some("113")),
        ConsentPreferencesProjection("banner.darkest-secret.festival",
          "Darkest Secret", Vector(ConsentPreferenceRowProjection("p1",
            "case-by-case")), bannerKey = Some("darkest-secret")))))

  test("a preferences entry requires its requests, and a row every key"):
    val whole = ujson.read(GameProjectionCodec.encode(projection.copy(
      consentPreferences = Vector(ConsentPreferencesProjection(
        "site.narrow-pass.pass", "Narrow Pass", Vector.empty,
        requests = Vector(ConsentRequestRowProjection("p1",
          "travel.destination", "site", "site:dunes", "Dunes", "refused",
          Vector.empty, None, "open")))))))
    def refused(edit: ujson.Value => Unit): Boolean =
      val raw = ujson.read(ujson.write(whole))
      edit(raw("consentPreferences")(0))
      GameProjectionCodec.decode(ujson.write(raw)).isLeft
    assert(refused(_.obj.remove("requests")))
    Vector("requesterPlayerId", "decisionId", "optionKind", "optionId",
      "label", "answer", "alsoPowers", "use", "change").foreach(key =>
      assert(refused(_("requests")(0).obj.remove(key)), key))
    assert(refused(_("requests")(0)("extra") = 1))

  test("a prompt requires what the granter may adjust later, one of " +
      "three values"):
    def decoded(edit: ujson.Value => Unit) =
      val raw = ujson.read(GameProjectionCodec.encode(projection.copy(
        consentPrompt = Some(ConsentPromptProjection("p1",
          Vector("Narrow Pass"), "Dunes", adjust = "answer")))))
      edit(raw("consentPrompt"))
      GameProjectionCodec.decode(ujson.write(raw)).map(
        _.consentPrompt.map(_.adjust))
    assertEquals(decoded(_ => ()), Right(Some("answer")))
    assert(decoded(_.obj.remove("adjust")).isLeft)
    assert(decoded(_("adjust") = "sometimes").isLeft)

  test("an askable option's consent ask and a site power's id round-trip"):
    assertRoundTrips(projection.copy(
      walkerDecision = Some(WalkerDecisionProjection("travel",
        "travel.destination", query = Some(
          DecisionQueryProjection.ChooseOne(Vector(DecisionOptionProjection(
            "site", "site:dunes", "Dunes", state = "askable",
            reason = Some("Narrow Pass: needs consent"),
            consent = Some(ConsentAskProjection(Vector("p2"),
              Vector("Narrow Pass"))))))))),
      world = projection.world.map(region => region.copy(sites =
        region.sites.map(site => site.copy(powers = Vector(
          SitePowerProjection("pass", "Pass", Some("text"),
            "site.narrow-pass.pass"))))))))

  test("a bury option's mark round-trips"):
    assertRoundTrips(projection.copy(
      walkerDecision = Some(WalkerDecisionProjection("search",
        "cardplay.place.denizen.1", query = Some(
          DecisionQueryProjection.ChooseOne(Vector(DecisionOptionProjection(
            "site-slot", "site:a:0", "Bury Known at Site A",
            replaces = Vector(known), buries = true))))))))

  test("a preselected option round-trips, and is written only when set"):
    val plain = DecisionOptionProjection("site", "plains", "Plains")
    val kept = plain.copy(id = "hills", label = "Hills", preselected = true)
    val decision = projection.copy(walkerDecision = Some(
      WalkerDecisionProjection("chronicle", "chronicle.shape-empire.remove",
        query = Some(DecisionQueryProjection.ChooseMany(Vector(plain, kept),
          1, 2)))))
    assertRoundTrips(decision)
    assertEquals(GameProjectionCodec.encode(decision).split("preselected")
      .length - 1, 1)

  test("the Imperial Tactics offer panel round-trips, and is absent when unset"):
    val row = DecisionOptionProjection("denizen", "108", "Shield Wall", None,
      Vector("Defense"), Some("Defense"))
    assertRoundTrips(projection.copy(planAidPrompt = Some(
      PlanAidPromptProjection("p3", "defender", Vector(row),
        Vector(row.copy(kind = "banner", id = "darkest-secret",
          label = "Darkest Secret")),
        PlanAidOfferProjection(Vector("denizen:108"), Vector.empty, 2),
        PlanAidOfferProjection(favor = 1), favorHeld = 3, secretsHeld = 1))))
    assert(!GameProjectionCodec.encode(projection).contains("planAidPrompt"))

  test("a payload without consent parts decodes to none"):
    val raw = ujson.read(GameProjectionCodec.encode(projection))
    Vector("consentWaiting", "consentPrompt", "consentPreferences")
      .foreach(raw.obj.remove)
    assertEquals(GameProjectionCodec.decode(ujson.write(raw)).map(decoded =>
      (decoded.consentWaiting, decoded.consentPrompt,
        decoded.consentPreferences)), Right((None, None, Vector.empty)))

  test("the redo offer round-trips"):
    assertRoundTrips(projection.copy(
      redo = Some(StepOfferProjection("Redo: p1 travelled to Buried Giant"))))

  test("a payload without a redo offer decodes to none"):
    val raw = ujson.read(GameProjectionCodec.encode(projection))
    raw.obj.remove("redo")
    assertEquals(GameProjectionCodec.decode(ujson.write(raw)).map(_.redo),
      Right(None))

  test("a region's discard cards round-trip, hidden and known alike"):
    val withPile = projection.copy(world = projection.world.map(region =>
      region.copy(discardCards = Vector(known, hidden), discardCount = 2,
        discardTopCardKind = Some("denizen"))))
    assertRoundTrips(withPile)

  test("warbands caged on a held relic round-trip, one entry per force"):
    val cage = known.copy(cardId = "R18", cardKind = "relic", warbands = Vector(
      SiteForcesProjection.Exile(2, "p2", PlayerColor.Blue,
        "Blue Warbands"),
      SiteForcesProjection.Imperial(1, "Imperial Warbands")))
    assertRoundTrips(projection.copy(playerBoards = projection.playerBoards
      .map(_.copy(relics = Vector(cage)))))

  test("a Tracker's chosen pawn on a held adviser round-trips"):
    val tracker = known.copy(tracking = Some(TrackedPawnProjection("p2",
      PlayerColor.Red, "Tracking Red")))
    assertRoundTrips(projection.copy(playerBoards = projection.playerBoards
      .map(_.copy(advisers = Vector(tracker)))))

  test("a legacy's goal round-trips, and a card without one writes none"):
    val seer = known.copy(cardId = "L22", cardKind = "legacy",
      legacyGoal = Some(LegacyGoalProjection("darkest-secret",
        "Hold the Darkest Secret.")))
    val held = projection.copy(playerBoards = projection.playerBoards
      .map(_.copy(advisers = Vector(seer))))
    assertRoundTrips(held)
    val raw = ujson.read(GameProjectionCodec.encode(projection))
    assert(!raw("playerBoards")(0)("advisers").arr.exists(
      _.obj.contains("legacyGoal")), raw)

  test("a board's legacies and the public row round-trip, and a payload " +
      "without them decodes to none"):
    val seer = known.copy(cardId = "L22", cardKind = "legacy")
    val held = projection.copy(playerBoards = projection.playerBoards
      .map(_.copy(legacies = Vector(seer, hidden.copy(cardKind = "legacy")))),
      publicLegacies = Vector(seer.copy(cardId = "L17")))
    assertRoundTrips(held)
    val raw = ujson.read(GameProjectionCodec.encode(held))
    raw.obj.remove("publicLegacies")
    raw("playerBoards").arr.foreach(_.obj.remove("legacies"))
    assertEquals(GameProjectionCodec.decode(ujson.write(raw)).map(value =>
      (value.publicLegacies, value.playerBoards.map(_.legacies))),
      Right((Vector.empty, projection.playerBoards.map(_ => Vector.empty))))

  test("the Reliquary round-trips, and a payload without it decodes to " +
      "none"):
    val relic = known.copy(cardId = "R19", cardKind = "relic")
    val held = projection.copy(reliquary =
      Vector(relic, hidden.copy(cardKind = "relic")))
    assertRoundTrips(held)
    val raw = ujson.read(GameProjectionCodec.encode(held))
    raw.obj.remove("reliquary")
    assertEquals(GameProjectionCodec.decode(ujson.write(raw))
      .map(_.reliquary), Right(Vector.empty))

  test("a board's bag figures and the Supply bands round-trip"):
    val withBag = projection.copy(
      playerBoards = projection.playerBoards.map(_.copy(bankedWarbands = 5,
        printedWarbands = 14, siteWarbands = 3, restSupplyBase = 5)),
      supplyBands = Vector(SupplyBandProjection(9, None, 6),
        SupplyBandProjection(4, Some(8), 5), SupplyBandProjection(0, Some(3), 4)))
    assertRoundTrips(withBag)

  test("a payload without bag figures or bands decodes to zero and none"):
    val raw = ujson.read(GameProjectionCodec.encode(projection))
    raw.obj.remove("supplyBands")
    raw("playerBoards").arr.foreach { board =>
      Vector("bankedWarbands", "printedWarbands", "siteWarbands", "restSupplyBase")
        .foreach(board.obj.remove) }
    val decoded = GameProjectionCodec.decode(ujson.write(raw))
    assertEquals(decoded.map(_.supplyBands), Right(Vector.empty))
    assertEquals(decoded.map(_.playerBoards.map(_.bankedWarbands)),
      Right(projection.playerBoards.map(_ => 0)))

  test("a board's own Supply bands round-trip"):
    val withBands = projection.copy(
      playerBoards = projection.playerBoards.map(_.copy(supplyBands = Vector(
        SupplyBandProjection(18, None, 6), SupplyBandProjection(0, Some(17), 4)))))
    assertRoundTrips(withBands)

  test("a board with two revealed Visions round-trips, in reveal order"):
    val faith = CardDetailsProjection("vision:vision-of-faith", "vision",
      "Vision of Faith", orientation = Some("faceup"))
    val conquest = faith.copy(cardId = "vision:vision-of-conquest",
      name = "Vision of Conquest")
    assertRoundTrips(projection.copy(playerBoards = projection.playerBoards
      .map(_.copy(revealedVisions = Vector(faith, conquest)))))

  test("a payload without its foundations is refused, and so is a " +
      "foundation with a field it does not declare"):
    val missing = ujson.read(GameProjectionCodec.encode(projection))
    missing.obj.remove("foundations")
    assertEquals(
      Unwrap.rejected(GameProjectionCodec.decode(ujson.write(missing))).path,
      "$.foundations")
    val extra = ujson.read(GameProjectionCodec.encode(projection))
    extra("foundations")(1)("sources") = ujson.Arr()
    assertEquals(
      Unwrap.rejected(GameProjectionCodec.decode(ujson.write(extra))).path,
      "$.foundations[1].sources")

  test("a foundation whose face is neither normal nor altered is refused"):
    // The wire spells a face in lower case.
    val miscased = ujson.read(GameProjectionCodec.encode(projection))
    miscased("foundations")(1)("face") = "Altered"
    assertEquals(
      Unwrap.rejected(GameProjectionCodec.decode(ujson.write(miscased))).path,
      "$.foundations[1].face")

  test("a board payload without its revealed Visions is refused"):
    val raw = ujson.read(GameProjectionCodec.encode(projection))
    raw("playerBoards").arr.foreach(board => board.obj.remove("revealedVisions"))
    assert(GameProjectionCodec.decode(ujson.write(raw)).isLeft)

  test("a board payload without its Supply bands is refused"):
    val raw = ujson.read(GameProjectionCodec.encode(projection))
    raw("playerBoards").arr.foreach(board => board.obj.remove("supplyBands"))
    assert(GameProjectionCodec.decode(ujson.write(raw)).isLeft)

  test("a payload without discard cards decodes to an empty pile"):
    val raw = ujson.read(GameProjectionCodec.encode(projection))
    raw("world").arr.foreach(region => region.obj.remove("discardCards"))
    val decoded = GameProjectionCodec.decode(ujson.write(raw))
    assertEquals(decoded.map(_.world.map(_.discardCards)),
      Right(projection.world.map(_ => Vector.empty)))

  test("a region's empty site slots round-trip, and a region payload " +
      "without them is refused"):
    val short = projection.copy(world = projection.world.map(
      _.copy(emptySlots = 2)))
    assertRoundTrips(short)
    val raw = ujson.read(GameProjectionCodec.encode(short))
    raw("world").arr.foreach(region => region.obj.remove("emptySlots"))
    assert(GameProjectionCodec.decode(ujson.write(raw)).isLeft)

  test("a site's festival marker round-trips, and a site payload without " +
      "it is refused"):
    val marked = projection.copy(world = projection.world.map(region =>
      region.copy(sites = region.sites.map(_.copy(festival = true)))))
    assertRoundTrips(marked)
    val raw = ujson.read(GameProjectionCodec.encode(marked))
    raw("world").arr.foreach(region =>
      region("sites").arr.foreach(site => site.obj.remove("festival")))
    assert(GameProjectionCodec.decode(ujson.write(raw)).isLeft)

  test("a site's printed starting resources flag round-trips, and a site " +
      "payload without it is refused"):
    val printing = projection.copy(world = projection.world.map(region =>
      region.copy(sites = region.sites.map(
        _.copy(printsStartingResources = true)))))
    assertRoundTrips(printing)
    val raw = ujson.read(GameProjectionCodec.encode(printing))
    raw("world").arr.foreach(region => region("sites").arr.foreach(site =>
      site.obj.remove("printsStartingResources")))
    assert(GameProjectionCodec.decode(ujson.write(raw)).isLeft)

  /** Task 5b: a decision's panel copy is two OPTIONAL strings, so the
    * absent case has to round-trip as faithfully as the present one. The
    * populated projection above covers the present case; this covers a
    * query that declares neither, which is what every choose-one park
    * that has nothing to title itself sends.
    */
  test("a decision query declaring no panel copy round-trips as absent"):
    val bare = DecisionQueryProjection.ChooseOne(
      Vector(DecisionOptionProjection("button", "stop", "Stop")))
    assertEquals(bare.heading, None)
    val without = projection.copy(walkerDecision =
      projection.walkerDecision.map(_.copy(query = Some(bare))))
    assertRoundTrips(without)

  /** Task 8: the answers already recorded at a repeated decision, described
    * as options -- the plan window's own "what has already been applied"
    * strip. `ActionProjectionCodec` is `private[projection]`, so this reaches
    * it the same way every other walker-decision test in this suite does: a
    * full `GameProjection` round-trip through `GameProjectionCodec`.
    */
  test("a walker decision round-trips the options already answered at it"):
    val played = DecisionOptionProjection("relic", "relic:sticky-fire",
      "Sticky Fire", badge = Some("Attack Plan"))
    val repeated = projection.copy(walkerDecision = Some(
      WalkerDecisionProjection("campaign", "campaign.attacker-plan",
        answeredOptions = Vector(played))))
    assertRoundTrips(repeated)

  test("a walker decision round-trips the facts shown beside it"):
    val shown = projection.copy(walkerDecision = Some(
      WalkerDecisionProjection("campaign", "campaign.defender-plan",
        status = Vector(WalkerStatusProjection("Attack dice", "9"),
          WalkerStatusProjection("Paid so far", "1 favor")))))
    assertRoundTrips(shown)

  test("a choose-one option round-trips its details and defaults them to none"):
    val annotated = DecisionQueryProjection.ChooseOne(Vector(
      DecisionOptionProjection("denizen", "d1", "Old Oak", None,
        Vector("1 Supply", "+2 warbands")),
      DecisionOptionProjection("denizen", "d2", "Rowdy Pub")))
    assertEquals(annotated.options.last.details, Vector.empty)
    val carrying = projection.copy(walkerDecision =
      projection.walkerDecision.map(_.copy(query = Some(annotated))))
    assertRoundTrips(carrying)

  test("a negotiate query and a waiting deal round trip with and without editing"):
    val card = CardDetailsProjection("r1", "relic", "Relic One",
      orientation = Some("face-down"))
    val adviser = CardDetailsProjection("d1", "denizen", "Denizen One",
      orientation = Some("face-up"))
    val dunes = NegotiationSiteProjection("site:dunes", "Dunes")
    val editing = NegotiationEditingProjection(5, Vector(card), Vector.empty,
      Vector(NegotiationSiteRelicProjection("s1", card)), canAccept = true,
      editableCitizenship = Vector("blue"),
      citizenshipRefused = Some("Citizenship is ignored due to setup option"),
      bindingPromisesOpen = true, giftableAdvisers = Vector(adviser),
      adviserRecipients = Vector("blue"), overAdviserLimit = Vector("blue"),
      giftableSites = Vector(dunes), siteRecipients = Vector("blue"),
      shortOfWarbands = Vector("blue"), editableSecrets = 2,
      secretRecipients = Vector("p2"))
    val deal = NegotiationDealProjection(Vector("red", "blue"), Vector("blue"),
      Vector(NegotiationTransferProjection("red", "blue", 3, 1, Vector(card),
        adviserCount = 1, advisers = Vector(adviser), sites = Vector(dunes),
        secrets = 1)),
      Vector(NegotiationDisclosureProjection("red", "blue", "held-relic", None)),
      Some(editing), Vector(NegotiationCitizenshipProjection("red", "blue")),
      Vector(NegotiationPromiseProjection("red", "I will not attack you.",
        binding = false), NegotiationPromiseProjection("blue",
        "I will give you 1 favor.", binding = true)), privateDeal = true)
    val query = DecisionQueryProjection.Negotiate(deal,
      heading = Some("Negotiation"))
    val waiting = WalkerWaitingProjection(Vector("red", "blue"),
      Some("Negotiation"), Some(deal.copy(editing = None)))
    val carrying = projection.copy(
      walkerDecision = projection.walkerDecision.map(_.copy(query = Some(query))),
      walkerWaiting = Some(waiting))
    assertRoundTrips(carrying)

  test("choose-many and choose-amount queries round-trip their counts and bounds"):
    def site(id: String) = DecisionOptionProjection("site", id, id)
    val many = DecisionQueryProjection.ChooseMany(
      Vector(site("a"), site("b"), site("c")), minOptions = 2, maxOptions = 2,
      heading = Some("Choose sites"))
    val amount = DecisionQueryProjection.ChooseAmount(minAmount = 3,
      maxAmount = 6, suggested = Some(4), confirmLabel = "Take banner",
      heading = Some("Place more than 2 favor"))
    Vector[DecisionQueryProjection](many, amount).foreach { query =>
      val carrying = projection.copy(walkerDecision =
        projection.walkerDecision.map(_.copy(query = Some(query))))
      assertRoundTrips(carrying)
    }

  test("a board decision's states, reasons, tallies, summary, confirm and " +
      "presentation round-trip"):
    val origin = DecisionOptionProjection("site", "plains", "Plains",
      state = "locked")
    val longbows = DecisionOptionProjection("denizen", "longbows", "Longbows")
    val wolves = DecisionOptionProjection("site", "wolves", "Wolves",
      state = "unavailable", reason = Some("Not ruled by the defender"))
    val many = DecisionQueryProjection.ChooseMany(
      Vector(origin, longbows, wolves), 0, 1, Some("Targets"),
      tallies = Vector(DecisionTallyProjection("Defending force", "warbands",
        Vector(DecisionTallyValueProjection("site", "plains", 2)), Some(4))),
      summary = Some(DecisionSummaryProjection("Target", "site", "sites")),
      confirm = Some(CountedConfirmProjection("Conquer", "target", "targets",
        countsLocked = true)))
    assertRoundTrips(projection.copy(walkerDecision =
      projection.walkerDecision.map(_.copy(query = Some(many),
        presentation = "board"))))

  test("a decision encoded before board decisions decodes with the old " +
      "defaults"):
    val many = DecisionQueryProjection.ChooseMany(
      Vector(DecisionOptionProjection("site", "plains", "Plains")), 0, 1)
    val carrying = projection.copy(walkerDecision =
      projection.walkerDecision.map(_.copy(query = Some(many))))
    val json = ujson.read(GameProjectionCodec.encode(carrying))
    val decision = json("walkerDecision")
    decision.obj.remove("presentation")
    decision("query").obj.remove("tallies")
    decision("query").obj.remove("summary")
    decision("query").obj.remove("confirm")
    decision("query")("options").arr.foreach { row =>
      row.obj.remove("state"); row.obj.remove("reason") }
    assertEquals(GameProjectionCodec.decode(ujson.write(json)),
      Right(carrying))

  test("a counted confirm label round-trips its zero form, and decodes " +
      "without one"):
    val reveal = DecisionQueryProjection.ChooseMany(
      Vector(DecisionOptionProjection("relic", "r1", "Relic")), 0, 1,
      confirm = Some(CountedConfirmProjection("Reveal", "card", "cards",
        Some("Reveal nothing"))))
    val carrying = projection.copy(walkerDecision =
      projection.walkerDecision.map(_.copy(query = Some(reveal))))
    assertRoundTrips(carrying)
    val json = ujson.read(GameProjectionCodec.encode(carrying))
    json("walkerDecision")("query")("confirm").obj.remove("none")
    json("walkerDecision")("query")("confirm").obj.remove("countsLocked")
    assertEquals(GameProjectionCodec.decode(ujson.write(json)),
      Right(projection.copy(walkerDecision = projection.walkerDecision.map(
        _.copy(query = Some(reveal.copy(confirm = Some(
          CountedConfirmProjection("Reveal", "card", "cards")))))))))

  test("a choose-one's confirm verb round-trips, and decodes without one"):
    val travel = DecisionQueryProjection.ChooseOne(
      Vector(DecisionOptionProjection("site", "woods", "Deep Woods")),
      Some("Choose a Travel destination"), Some("Travel to"))
    val carrying = projection.copy(walkerDecision =
      projection.walkerDecision.map(_.copy(query = Some(travel))))
    assertRoundTrips(carrying)
    val json = ujson.read(GameProjectionCodec.encode(carrying))
    json("walkerDecision")("query").obj.remove("confirmVerb")
    assertEquals(GameProjectionCodec.decode(ujson.write(json)),
      Right(projection.copy(walkerDecision = projection.walkerDecision.map(
        _.copy(query = Some(travel.copy(confirmVerb = None)))))))

  test("a distribute query round-trips its slots, suggestions and total"):
    def bank(id: String) = DecisionOptionProjection("favor-bank", id, id)
    val distribute = DecisionQueryProjection.Distribute(
      Vector(DecisionSlotProjection(bank("arcane"), 0, 2, Some(2)),
        DecisionSlotProjection(bank("nomad"), 0, 6, None)),
      minTotal = 6, maxTotal = 6, confirmLabel = "Move favor",
      heading = Some("League Treaty"))
    val carrying = projection.copy(walkerDecision =
      projection.walkerDecision.map(_.copy(query = Some(distribute))))
    assertRoundTrips(carrying)

  test("a ranged distribute query round-trips both totals"):
    def bank(id: String) = DecisionOptionProjection("favor-bank", id, id)
    val distribute = DecisionQueryProjection.Distribute(
      Vector(DecisionSlotProjection(bank("arcane"), 0, 3, None),
        DecisionSlotProjection(bank("nomad"), 0, 3, None)),
      minTotal = 0, maxTotal = 3, confirmLabel = "Place",
      heading = Some("Place force"))
    val carrying = projection.copy(walkerDecision =
      projection.walkerDecision.map(_.copy(query = Some(distribute))))
    assertRoundTrips(carrying)

  test("a choose-amounts query round-trips its slots and distinct flag"):
    def vision(id: String) = DecisionOptionProjection("vision", id, id)
    val amounts = DecisionQueryProjection.ChooseAmounts(
      Vector(DecisionSlotProjection(vision("vision:a"), 1, 7, Some(3)),
        DecisionSlotProjection(vision("vision:b"), 1, 7, Some(5))),
      distinct = true, confirmLabel = "Place the Visions",
      heading = Some("Seer"))
    val carrying = projection.copy(walkerDecision =
      projection.walkerDecision.map(_.copy(query = Some(amounts))))
    assertRoundTrips(carrying)

  test("a Gathering's open question round-trips who is there, who passed " +
      "and whom the viewer may name"):
    val gathering = DecisionQueryProjection.Gathering(Vector("p1", "p2", "p3"),
      Vector("p3"), Vector("p2", "p3"),
      heading = Some("The Gathering at Ancient City"))
    val carrying = projection.copy(walkerDecision =
      projection.walkerDecision.map(_.copy(query = Some(gathering))))
    assertRoundTrips(carrying)

  test("a deal round-trips its bystanders and their passes"):
    val watched = DecisionQueryProjection.Negotiate(NegotiationDealProjection(
      Vector("p1", "p2"), Vector.empty, Vector.empty, Vector.empty,
      bystanderPlayerIds = Vector("p3"), passedPlayerIds = Vector("p3")))
    val carrying = projection.copy(walkerDecision =
      projection.walkerDecision.map(_.copy(query = Some(watched))))
    assertRoundTrips(carrying)

  test("an inspect query round-trips its cards, its done button and its heading"):
    val inspect = DecisionQueryProjection.Inspect(Vector(known, hidden),
      DecisionOptionProjection("button", "done", "Done"),
      heading = Some("Scryer: the Cradle discard pile"))
    val carrying = projection.copy(walkerDecision =
      projection.walkerDecision.map(_.copy(query = Some(inspect))))
    assertRoundTrips(carrying)

  /** A partition is the one form whose confirm label is optional, so the
    * absent case needs a trip of its own -- the fixture above carries one.
    */
  test("a partition declaring no confirm label round-trips as absent"):
    val unlabelled = DecisionQueryProjection.Partition(
      Vector(DecisionSectionProjection("keep", "Keep", 1, Some(1)),
        DecisionSectionProjection("rest", "Rest", 0)),
      Vector(DecisionOptionProjection("button", "stop", "Stop")))
    assertEquals(unlabelled.confirmLabel, None)
    val without = projection.copy(walkerDecision =
      projection.walkerDecision.map(_.copy(query = Some(unlabelled))))
    assertRoundTrips(without)

  /** The types rule out a form outside the vocabulary and a field one form
    * lends another, so only JSON from outside can carry either. The fixture's
    * query is a partition, so `minTotal` is a distribute field it must refuse
    * and `sections` is one it must require.
    */
  test("the decoder refuses an unknown form and a field the form does not declare"):
    def rejected(edit: ujson.Value => Unit): Option[ProtocolDecodeFailure] =
      val json = ujson.read(GameProjectionCodec.encode(projection))
      edit(json)
      GameProjectionCodec.decode(ujson.write(json)).left.toOption
    val unknown = rejected(_("walkerDecision")("query")("form") = "choose-two")
    assertEquals(unknown, Some(ProtocolDecodeFailure.UnknownVariant(
      "$.walkerDecision.query.form", "unknown decision form 'choose-two'")))
    assertEquals(rejected(_("walkerDecision")("query")("minTotal") = 3).map(_.path),
      Some("$.walkerDecision.query.minTotal"))
    assertEquals(
      rejected(_("walkerDecision")("query").obj.remove("sections")).map(_.path),
      Some("$.walkerDecision.query.sections"))

  /** `WalkerWaitingProjection.heading` is `None` for a Roll park (see its
    * doc): the populated projection above only covers the Decide case
    * (`Some("Choose the Oathkeeper")`), so this pins the Roll case's absent
    * heading round-tripping as faithfully as the present one.
    */
  test("walkerWaiting round-trips with an absent heading, for a Roll park"):
    val rolling = projection.copy(walkerWaiting =
      Some(WalkerWaitingProjection(Vector("blue"), heading = None)))
    assertRoundTrips(rolling)

  test("walkerWaiting round-trips every awaited player in order"):
    val several = projection.copy(walkerWaiting = Some(
      WalkerWaitingProjection(Vector("red", "blue"),
        Some("The new Chancellor offers you Citizenship"))))
    assertRoundTrips(several)

  test("walkerWaiting round-trips the facts shown beside the question"):
    val following = projection.copy(walkerWaiting = Some(
      WalkerWaitingProjection(Vector("blue"), Some("Sacrifice"),
        status = Vector(WalkerStatusProjection("Attack total", "3")))))
    assertRoundTrips(following)

  test("warbands of every player colour round-trip"):
    PlayerColor.all.foreach { color =>
      val carrying = projection.copy(world = projection.world.map(region =>
        region.copy(sites = region.sites.map(_.copy(forces = Some(
          SiteForcesProjection.Exile(2, "red", color, s"${color.key} warbands")))))))
      assertRoundTrips(carrying)
    }

  /** The types rule out an unknown colour or a force whose parts disagree, so
    * only JSON from outside can carry one. The decoder refuses it at the
    * field that is wrong.
    */
  test("the decoder refuses an unknown colour and a force that disagrees"):
    def rejected(edit: ujson.Value => Unit): Option[String] =
      val json = ujson.read(GameProjectionCodec.encode(projection))
      edit(json)
      GameProjectionCodec.decode(ujson.write(json)).left.toOption.map(_.path)
    assertEquals(rejected(_("players")(0)("colorToken") = "green"),
      Some("$.players[0].colorToken"))
    assertEquals(rejected(_("world")(0)("sites")(0)("forces")("colorToken") = "green"),
      Some("$.world[0].sites[0].forces.colorToken"))
    assertEquals(rejected(_("world")(0)("sites")(0)("forces")("forceKind") = "bandit"),
      Some("$.world[0].sites[0].forces"))

  test("projection decoder reports exact nested paths and unexpected fields"):
    val wrong = ujson.read(GameProjectionCodec.encode(projection))
    wrong("world")(0)("sites")(0)("relics")("relics") = ujson.Obj()
    assertEquals(
      Unwrap.rejected(GameProjectionCodec.decode(ujson.write(wrong))).path,
      "$.world[0].sites[0].relics.relics")
    val extra = ujson.read(GameProjectionCodec.encode(projection))
    extra("playerBoards")(0)("privateCardId") = "injected"
    assertEquals(
      Unwrap.rejected(GameProjectionCodec.decode(ujson.write(extra))).path,
      "$.playerBoards[0].privateCardId")

  test("bootstrap requests round-trip and reject malformed exact fields"):
    val request = FirstGameBootstrapRequest(0, Vector(
      BootstrapParticipantRequest("red", PlayerColor.Red),
      BootstrapParticipantRequest("blue", PlayerColor.Blue)), "red")
    assertEquals(FirstGameBootstrapCodec.decode(FirstGameBootstrapCodec.encode(request)),
      Right(request))
    val unexpected = ujson.read(FirstGameBootstrapCodec.encode(request))
    unexpected("participants")(0)("actorPlayerId") = "red"
    assertEquals(Unwrap.rejected(
      FirstGameBootstrapCodec.decode(ujson.write(unexpected))).path,
      "$.participants[0].actorPlayerId")
    // The server derives the lineage from the color, so a request naming one is refused.
    val lineage = ujson.read(FirstGameBootstrapCodec.encode(request))
    lineage("participants")(0)("lineageId") = "red-lineage"
    assertEquals(Unwrap.rejected(
      FirstGameBootstrapCodec.decode(ujson.write(lineage))).path,
      "$.participants[0].lineageId")

  test("an option's replaced card round-trips beside an option with none"):
    val replacing = DecisionOptionProjection("site-slot", "site:a:0",
      "Replace Known at A", replaces = Vector(known))
    val pile = DecisionOptionProjection("discard-pile", "cradle",
      "Discard to the Cradle discard")
    assertRoundTrips(projection.copy(walkerDecision = Some(
      WalkerDecisionProjection("search", "cardplay.place.denizen.known",
        query = Some(DecisionQueryProjection.ChooseOne(
          Vector(replacing, pile)))))))

  test("a board's adviser limit round-trips"):
    assertRoundTrips(projection.copy(playerBoards =
      projection.playerBoards.map(_.copy(adviserLimit = 2))))

  test("a payload without an adviser limit or a replaced card decodes to the " +
      "defaults"):
    val replacing = DecisionOptionProjection("site-slot", "site:a:0",
      "Replace Known at A", replaces = Vector(known))
    val written = projection.copy(
      playerBoards = projection.playerBoards.map(_.copy(adviserLimit = 2)),
      walkerDecision = Some(WalkerDecisionProjection("search",
        "cardplay.place.denizen.known", query = Some(
          DecisionQueryProjection.ChooseOne(Vector(replacing))))))
    def strip(value: ujson.Value, key: String): Unit = value match
      case obj: ujson.Obj =>
        obj.value.remove(key)
        obj.value.values.foreach(strip(_, key))
      case arr: ujson.Arr => arr.value.foreach(strip(_, key))
      case _ => ()
    val json = ujson.read(GameProjectionCodec.encode(written))
    strip(json, "adviserLimit")
    strip(json, "replaces")
    assertEquals(GameProjectionCodec.decode(ujson.write(json)), Right(
      written.copy(
        playerBoards = projection.playerBoards.map(_.copy(adviserLimit = 3)),
        walkerDecision = Some(WalkerDecisionProjection("search",
          "cardplay.place.denizen.known", query = Some(
            DecisionQueryProjection.ChooseOne(Vector(
              replacing.copy(replaces = Vector.empty)))))))))

  test("an option's band round-trips, and a payload without it decodes to " +
      "none"):
    val major = DecisionOptionProjection("button", "travel", "Travel",
      group = Some("major"))
    def parked(option: DecisionOptionProjection) = projection.copy(
      walkerDecision = Some(WalkerDecisionProjection("act-menu",
        "phase.menu", query = Some(
          DecisionQueryProjection.ChooseOne(Vector(option))))))
    val written = parked(major)
    assertRoundTrips(written)
    def strip(value: ujson.Value): Unit = value match
      case obj: ujson.Obj =>
        obj.value.remove("group")
        obj.value.values.foreach(strip)
      case arr: ujson.Arr => arr.value.foreach(strip)
      case _ => ()
    val json = ujson.read(GameProjectionCodec.encode(written))
    strip(json)
    assertEquals(GameProjectionCodec.decode(ujson.write(json)),
      Right(parked(major.copy(group = None))))

  test("an option's variant round-trips, and a payload without it decodes " +
      "to none"):
    val faceup = DecisionOptionProjection("adviser-play", "red:2:faceup",
      "Adviser slot 3, faceup", variant = Some("Faceup"))
    def parked(option: DecisionOptionProjection) = projection.copy(
      walkerDecision = Some(WalkerDecisionProjection("search",
        "cardplay.place.denizen.known", query = Some(
          DecisionQueryProjection.ChooseOne(Vector(option))))))
    val written = parked(faceup)
    assertRoundTrips(written)
    def strip(value: ujson.Value): Unit = value match
      case obj: ujson.Obj =>
        obj.value.remove("variant")
        obj.value.values.foreach(strip)
      case arr: ujson.Arr => arr.value.foreach(strip)
      case _ => ()
    val json = ujson.read(GameProjectionCodec.encode(written))
    strip(json)
    assertEquals(GameProjectionCodec.decode(ujson.write(json)),
      Right(parked(faceup.copy(variant = None))))
