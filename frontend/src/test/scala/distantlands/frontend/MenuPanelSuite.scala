package distantlands.frontend

import distantlands.frontend.Dom.{all, click}
import distantlands.model.PlayerColor
import distantlands.protocol.{GameIntent => Intent, WalkerStartArgWire}
import distantlands.protocol.reference.ReferenceAid
import distantlands.testkit.Unwrap.as
import ParkedDecision.Surface
import org.scalajs.dom

/** A phase menu drawn as grouped buttons (walker-driven game loop design,
  * slice 4, plan-time rulings 6 and 12). Runs under jsdom. */
class MenuPanelSuite extends munit.FunSuite:
  override def afterEach(context: AfterEach): Unit = PlayerAid.reset()

  /** One menu button, in the band the engine says it is read in. */
  private def button(id: String, label: String, band: String,
      badge: Option[String] = None) =
    DecisionOptionState("button", id, label, None, Vector.empty, badge,
      group = Some(band))

  private val search = button("search", "Search", "major", Some("2 Supply"))
  private val recover = button("recover", "Recover", "major").copy(
    state = "unavailable", reason = Some("Needs 1 Supply; you have 0"))
  private val peek = button("peek-site-relics",
    "Peek at relics at your site", "minor")
  private val power = DecisionOptionState("denizen", "97", "Insomnia",
    Some(CardDetails("97", "denizen", "Insomnia",
      rulesText = Some("**ACT:** Gain [secret]."))), group = Some("power"))
  private val flame = button("use-power:flame.move",
    "Wandering Flame: move", "power")
  private val ending = button("end-act", "End Act and Rest (+5 Supply)",
    "ending")

  private def draw(options: Vector[DecisionOptionState],
      ui: RecordingControls = new RecordingControls(),
      canControl: Boolean = true): dom.Element =
    val query = DecisionQueryState.ChooseOne(options,
      heading = Some("Act: take an action, use a power or rest"))
    val panel = dom.document.createElement("div")
    MenuPanel.render(Surface.Menu(WalkerDecisionState("act-menu",
      "phase.menu", query = Some(query)), query),
      TestProjections.actingProjection(
        players = Vector(GamePlayer("red", "Red", "Citizen", PlayerColor.Red)),
        activePlayer = Some("red")), canControl = canControl, panel, ui)
    panel

  private def aidButtonLabels(panel: dom.Element): Vector[String] =
    all(panel, ".aid-button").map(_.getAttribute("aria-label"))

  test("major and minor actions get a ?, after their own button"):
    val panel = draw(Vector(search, recover, peek, power, flame, ending))
    assertEquals(aidButtonLabels(panel), Vector("Rules for Search",
      "Rules for Recover", "Rules for Peek at relics at your site"))
    val row = all(panel, ".action-option").head
    assert(row.classList.contains("action-option-aided"))
    assert(row.firstElementChild.classList.contains("menu-option"))
    assert(row.lastElementChild.classList.contains("aid-button"))

  test("powers, the unheaded band and the ending get no ?, whatever " +
      "their ids"):
    val unheaded = button("search", "Search", "other")
    val closing = button("recover", "End Act and Rest", "ending")
    assertEquals(aidButtonLabels(draw(Vector(unheaded, power, flame, closing))),
      Vector.empty)
    assert(!all(draw(Vector(power, ending)), ".action-option")
      .exists(_.classList.contains("action-option-aided")))

  test("Place on banner, and an option the reference does not know, get " +
      "no ?"):
    val banner = button("place-banner-resource",
      "Place favor or secrets on a banner", "minor")
    val unknown = button("take-wealth", "Take wealth", "major")
    assertEquals(aidButtonLabels(draw(Vector(banner, unknown, ending))),
      Vector.empty)

  test("the ? note is the card's text drawn as markup; Campaign's points " +
      "to the full rules"):
    val campaign = button("campaign", "Campaign", "major", Some("2 Supply"))
    val aid = Dom.one(draw(Vector(campaign, ending)), ".aid-button")
    assertEquals(aid.getAttribute(HoverTip.Attribute),
      ReferenceAid.actions("campaign").text)
    assert(aid.hasAttribute(HoverTip.MarkupAttribute))
    assert(aid.getAttribute(HoverTip.Attribute)
      .endsWith("Click ? for the full rules."))

  test("both Trade buttons give the Trade note"):
    val favor = button("trade.favor", "Trade for favor", "major")
    val secret = button("trade.secret", "Trade for secrets", "major")
    val notes = all(draw(Vector(favor, secret, ending)), ".aid-button")
      .map(_.getAttribute(HoverTip.Attribute))
    assertEquals(notes, Vector.fill(2)(ReferenceAid.actions("trade.favor")
      .text))

  test("a withheld option keeps its reason, and its ? still opens the " +
      "panel"):
    var opened = Vector.empty[(String, String)]
    PlayerAid.onOpen((anchor, origin) =>
      opened :+= (anchor, origin.getAttribute("aria-label")))
    val panel = draw(Vector(recover, ending))
    val choose = all(panel, ".menu-option").head
    assertEquals(choose.getAttribute(HoverTip.Attribute),
      "Needs 1 Supply; you have 0")
    assertEquals(choose.getAttribute("aria-disabled"), "true")
    click(Dom.one(panel, ".aid-button"))
    assertEquals(opened, Vector(("recover", "Rules for Recover")))

  test("a ? still opens the panel when the player cannot act"):
    var opened = Vector.empty[String]
    PlayerAid.onOpen((anchor, _) => opened :+= anchor)
    val panel = draw(Vector(search, ending), canControl = false)
    assert(all(panel, ".menu-option").head
      .asInstanceOf[dom.html.Button].disabled)
    val aid = Dom.one(panel, ".aid-button").asInstanceOf[dom.html.Button]
    assert(!aid.disabled)
    click(aid)
    assertEquals(opened, Vector("action-search"))

  test("with Player aid off, no ? is drawn"):
    PlayerAid.setEnabled(false)
    val panel = draw(Vector(search, recover, peek, ending))
    assertEquals(aidButtonLabels(panel), Vector.empty)
    assert(!all(panel, ".action-option")
      .exists(_.classList.contains("action-option-aided")))

  test("a start with two ways to pay names both, the or set apart"):
    val travel = button("travel", "Travel", "major",
      Some("1+ Supply or 1 [favor]"))
    val cost = Dom.one(draw(Vector(travel)), ".menu-option-cost")
    assertEquals(cost.textContent, " (1+ Supply or 1 )")
    assertEquals(all(cost, ".cost-or").map(_.textContent), Vector("or"))
    assertEquals(all(cost, ".token-glyph").map(_.getAttribute("aria-label")),
      Vector("favor"))
    assertEquals(Dom.one(draw(Vector(travel)), ".menu-option")
      .getAttribute("aria-label"), "Travel (1+ Supply or 1 favor)")

  test("the options are grouped, and the ending comes last"):
    val panel = draw(Vector(search, recover, peek, power, ending))
    assertEquals(all(panel, "h2").map(_.textContent),
      Vector("Act: take an action, use a power or rest"))
    assertEquals(all(panel, ".action-group-heading").map(_.textContent),
      Vector("Major actions", "Minor actions", "Powers"))
    assertEquals(all(panel, ".menu-option").map(_.textContent), Vector(
      "Search (2 Supply)", "Recover", "Peek at relics at your site",
      "Insomnia", "End Act and Rest (+5 Supply)"))
    assertEquals(all(panel, ".menu-ending").map(_.textContent),
      Vector("End Act and Rest (+5 Supply)"))

  test("a cost's favor is drawn as glyphs and named in words"):
    val trade = button("trade.secret", "Trade for secrets", "major",
      Some("1 Supply · 1 [favor] · 1 [favor-burnt]"))
    val shown = all(draw(Vector(trade, ending)), ".menu-option").head
    assertEquals(all(shown, ".menu-option-cost .token-glyph")
      .map(_.getAttribute("aria-label")), Vector("favor", "burnt favor"))
    assert(!shown.textContent.contains("["), shown.textContent)
    assertEquals(shown.getAttribute("aria-label"),
      "Trade for secrets (1 Supply · 1 favor · 1 burnt favor)")

  test("an askable power asks its granter before it sends"):
    val ask = ConsentAskState(Vector("red"), Vector("Darkest Secret"))
    val fountains = DecisionOptionState("edifice", "E15", "Marble Fountains",
      state = "askable", reason = Some("Darkest Secret: needs consent"),
      consent = Some(ask), group = Some("power"))
    val ui = new RecordingControls()
    var opened = Vector.empty[CardInspection.Request]
    CardInspection.onOpen(request => opened :+= request)
    try
      val shown = all(draw(Vector(fountains, ending), ui), ".menu-option")
        .head
      assert(shown.classList.contains("walker-choice-askable"))
      click(shown)
      assertEquals(ui.submitted, Vector.empty)
      opened match
        case Vector(confirm: CardInspection.Request.Confirm) =>
          assertEquals(confirm.question,
            "Ask Red for consent to ignore Darkest Secret?")
          confirm.confirm()
        case other => fail(s"expected one confirmation, got $other")
      assertEquals(ui.submitted, Vector(Intent.RequestConsent("phase.menu",
        WalkerStartArgWire("edifice", "E15"))))
    finally CardInspection.clear()

  test("an unavailable option is withheld and says why only in its note"):
    val panel = draw(Vector(recover, ending))
    val shown = as[dom.html.Button](all(panel, ".menu-option").head)
    assertEquals(shown.getAttribute("aria-disabled"), "true")
    assertEquals(shown.getAttribute("data-tip"), "Needs 1 Supply; you have 0")
    assert(!panel.textContent.contains("Needs 1 Supply"))

  test("a power shows its rules text on hover"):
    val panel = draw(Vector(power, ending))
    assertEquals(as[dom.html.Button](all(panel, ".menu-option").head)
      .getAttribute("data-tip"), "**ACT:** Gain [secret].")

  test("a power's own button sits under the Powers heading"):
    val panel = draw(Vector(search, flame, ending))
    assertEquals(all(panel, ".action-group-heading").map(_.textContent),
      Vector("Major actions", "Powers"))
    assertEquals(all(panel, ".action-group-power .menu-option")
      .map(_.textContent), Vector("Wandering Flame: move"))

  test("a Wake menu's Take Wealth buttons have no heading"):
    val panel = draw(Vector(button("take-wealth.favor",
      "Take Wealth: 1 favor", "other"), button("end-wake", "End Wake",
      "ending")))
    assertEquals(all(panel, ".action-group-heading").size, 0)
    assertEquals(all(panel, ".menu-option").map(_.textContent),
      Vector("Take Wealth: 1 favor", "End Wake"))

  test("an option whose band this client does not know is still drawn"):
    // The engine may grow a band before the client learns to head it. Such
    // an option reads in the first, unheaded band rather than vanishing.
    val invented = button("plant-seed", "Plant a seed", "husbandry")
    val absent = DecisionOptionState("button", "ponder", "Ponder")
    val panel = draw(Vector(search, invented, absent, ending))
    assertEquals(all(panel, ".action-group-other .menu-option")
      .map(_.textContent), Vector("Plant a seed", "Ponder"))
    assertEquals(all(panel, ".menu-option").map(_.textContent), Vector(
      "Plant a seed", "Ponder", "Search (2 Supply)",
      "End Act and Rest (+5 Supply)"))

  test("a pick submits the menu's answer"):
    val ui = new RecordingControls()
    as[dom.html.Button](all(draw(Vector(search, ending), ui),
      ".menu-option").head).click()
    assertEquals(ui.submitted, Vector(
      distantlands.protocol.GameIntent.ResolveWalker("phase.menu",
        distantlands.protocol.DecisionAnswerWire.ChooseOneWire("button",
          "search"))))
