package distantlands.frontend

import org.scalajs.dom
import ServerUiSupport._

/** Stable player-facing layout; renderer refreshes replace only panel contents. */
private[frontend] final class GameTableShell(mount: dom.Element,
    developmentTools: Boolean = true,
    logStore: Option[LogStore] = LogStore.browser):
  private val table = element("div", "game-table")
  while mount.firstChild != null do mount.removeChild(mount.firstChild)
  mount.appendChild(table)

  private class Pane(id: String, title: String):
    val node = element("section", s"game-pane pane-$id")
    node.setAttribute("aria-labelledby", s"$id-heading")
    val header = element("div", "pane-header")
    val heading = text("h2", "pane-heading", title).asInstanceOf[dom.html.Element]
    heading.id = s"$id-heading"
    heading.tabIndex = -1
    val content = element("div", "pane-content").asInstanceOf[dom.html.Div]
    content.tabIndex = 0
    content.setAttribute("aria-label", s"$title contents")
    header.appendChild(heading)
    node.appendChild(header)
    node.appendChild(content)
    table.appendChild(node)

  // Actions first: the parked decision is what a viewer reads first, so it
  // leads the document as it leads the table, and the log comes last.
  private val actions = new Pane("actions", "Action Selection")
  private val players = new Pane("players", "Players")
  private val world = new Pane("world", "World Map")
  private val log = new Pane("log", "Game Log")
  private val sidebar = new SidebarDivider(table.asInstanceOf[dom.html.Element],
    actions.node.asInstanceOf[dom.html.Element], logStore)
  private val marker = new LogMarker(logStore)
  private val detachWheel = SidewaysWheel.attach(players.content)
  private val logPane = new GameLogPane(log.content, scrolled = () => watchLog())
  private val logOverlay = new GameLogOverlay(mount, () => watchLog(), () => {
    inertBehind(false)
    log.heading.setAttribute("aria-expanded", "false")
    watchLog()
  })
  /** The log overlay and Chronicle Details are modal: while either is open
    * the table and the developer panel behind it are inert, so Tab cannot
    * leave it and no second dialog opens under it. */
  private def inertBehind(open: Boolean): Unit =
    Vector(table, dev, settings.node, reference.node).foreach(node =>
      if open then node.setAttribute("inert", "") else node.removeAttribute("inert"))
  // The heading opens the whole log (spec, "Overlay").
  log.heading.tabIndex = 0
  log.heading.setAttribute("role", "button")
  log.heading.setAttribute("aria-expanded", "false")
  log.heading.setAttribute("aria-controls", "log-overlay")
  private def openLog(): Unit =
    if inspector.isOpen then inspector.hide()
    inertBehind(true)
    log.heading.setAttribute("aria-expanded", "true")
    logOverlay.open(logPane.position, log.heading)
    watchLog()
  log.heading.onclick = _ => openLog()
  log.heading.onkeydown = event =>
    if event.key == "Enter" || event.key == " " then
      event.preventDefault()
      openLog()
  private var logSeat = Option.empty[String]
  private var logSince = Option.empty[Long]

  /** On a phone the Actions and Log panes share the bottom of the table, and
    * a switch in each one's header picks which shows; the stylesheet hides
    * the switch, and the full-log button, everywhere else. The Log's count
    * is the events the viewer has not had in front of them: those after the
    * stored marker, then those since the switch last showed the log. A new
    * decision while the log shows marks Actions. */
  private final class PaneSwitch(pane: Pane):
    val strip = element("div", "pane-switch")
    strip.setAttribute("role", "tablist")
    strip.setAttribute("aria-label", "Bottom pane")
    val toActions = tab("Actions", "actions")
    val toLog = tab("Log", "log")
    val count = text("span", "pane-switch-count", "")
    toLog.appendChild(count)
    strip.appendChild(toActions)
    strip.appendChild(toLog)
    pane.header.insertBefore(strip, pane.header.firstChild)

    private def tab(label: String, id: String): dom.html.Button =
      val node = button(label, "pane-switch-option")
      node.setAttribute("role", "tab")
      node.setAttribute("aria-controls", s"$id-pane")
      node.onclick = _ => showPhonePane(id)
      node

  actions.node.id = "actions-pane"
  log.node.id = "log-pane"
  private val switches = Vector(new PaneSwitch(actions), new PaneSwitch(log))
  private val fullLog = button("Full log", "map-control log-expand")
  fullLog.setAttribute("aria-controls", "log-overlay")
  fullLog.onclick = _ => openLog()
  log.header.appendChild(fullLog)
  private var phonePane = "actions"
  private var logShown = Vector.empty[distantlands.protocol.projection.LogEntry]
  private var logSeenThrough = Option.empty[Long]

  private def showPhonePane(id: String): Unit =
    phonePane = id
    table.setAttribute("data-phone-pane", id)
    if id == "actions" then table.removeAttribute("data-actions-fresh")
    else logPane.cameIntoView()
    switches.foreach { switch =>
      switch.toActions.setAttribute("aria-selected", (id == "actions").toString)
      switch.toLog.setAttribute("aria-selected", (id == "log").toString)
    }
    countUnseen()

  private def countUnseen(): Unit =
    // A seat with no stored marker has missed nothing: the first log it is
    // shown, which may come after an empty one, counts as seen.
    if phonePane == "log" || logSeenThrough.isEmpty then
      logSeenThrough = logShown.lastOption.map(_.sequence).orElse(logSeenThrough)
    val unseen = logShown.map(_.sequence).distinct
      .count(sequence => logSeenThrough.forall(sequence > _))
    switches.foreach { switch =>
      switch.count.textContent = if unseen > 0 then unseen.toString else ""
      switch.toLog.setAttribute("aria-label",
        if unseen > 0 then s"Log, $unseen new" else "Log")
    }
  showPhonePane("actions")
  /** Either list at its end for a second marks the log seen (spec,
    * "Divider"). */
  private def watchLog(): Unit =
    marker.observe(logPane.atEnd || logOverlay.atEnd, logPane.last)
  private val leaving: dom.Event => Unit = _ => marker.flush()
  dom.window.addEventListener("pagehide", leaving)
  private val mapContent = element("div", "map-content").asInstanceOf[dom.html.Div]
  private val zoomLabel = text("span", "zoom-label", "100%")
  private val mapView = new MapViewport(world.content, mapContent, scale => {
    zoomLabel.textContent = s"${math.round(scale * 100)}%"
    // The stylesheet reads the scale to hold the glance layer (names, pawns,
    // tokens) near one screen size while the board shrinks under it.
    mapContent.style.setProperty("--map-scale", scale.toString)
    mapContent.classList.toggle("map-tiny", GameTableShell.tinyAtScale(scale))
    // A class and a property, no re-render: the face keeps every element and
    // CSS decides what is visible, so a degraded face-up card can never
    // adopt the face-down letter treatment.
    GameTableShell.nameBoxEm(scale) match
      case Some(box) =>
        mapContent.classList.add("map-compact")
        mapContent.style.setProperty("--box-em",
          (math.round(box * 100) / 100.0).toString)
      case None =>
        mapContent.classList.remove("map-compact")
        mapContent.style.removeProperty("--box-em")
  })
  private val zoomControls = element("div", "map-controls")
  private val out = button("−", "map-control")
  out.setAttribute("aria-label", "Zoom out on world map")
  out.onclick = _ => mapView.zoomBy(1 / MapViewState.Step)
  private val in = button("+", "map-control")
  in.setAttribute("aria-label", "Zoom in on world map")
  in.onclick = _ => mapView.zoomBy(MapViewState.Step)
  private val fit = button("Fit", "map-control")
  fit.setAttribute("aria-label", "Fit world map")
  fit.onclick = _ => mapView.reset()
  Vector(out, zoomLabel, in, fit).foreach(zoomControls.appendChild)
  world.header.appendChild(zoomControls)
  world.content.setAttribute("aria-label", "World Map contents. Drag to pan; wheel, plus and minus to zoom; zero to fit.")

  private val devToggle = button("Dev tools", "dev-toggle")
  devToggle.setAttribute("aria-controls", "development-panel")
  devToggle.setAttribute("aria-expanded", "false")
  private val dev = element("aside", "development-panel").asInstanceOf[dom.html.Element]
  dev.id = "development-panel"
  dev.setAttribute("hidden", "")
  dev.setAttribute("role", "dialog")
  dev.setAttribute("aria-labelledby", "development-heading")
  private val devHeader = element("div", "pane-header")
  private val devHeading = text("h2", "pane-heading", "Development tools").asInstanceOf[dom.html.Element]
  devHeading.id = "development-heading"
  devHeading.tabIndex = -1
  private val close = button("Close", "dev-close")
  private val devContent = element("div", "pane-content")
  devHeader.appendChild(devHeading)
  devHeader.appendChild(close)
  dev.appendChild(devHeader)
  dev.appendChild(devContent)
  mount.appendChild(dev)
  /** Hides the development panel without moving focus: Settings is
    * opening in its place. */
  private def hideDev(): Unit =
    dev.setAttribute("hidden", "")
    devToggle.setAttribute("aria-expanded", "false")
  // Reference and Settings for every player; Dev tools beside them where
  // they are shown. The three open in one place, so each closes the others.
  private val settings: SettingsDialog = new SettingsDialog(mount, () => {
    hideDev(); reference.close(returnFocus = false) })
  private val reference: ReferencePanel = new ReferencePanel(mount, () => {
    hideDev(); settings.close(returnFocus = false) })
  private val headerControls = element("span", "header-controls")
  players.header.appendChild(headerControls)
  headerControls.appendChild(reference.toggle)
  headerControls.appendChild(settings.toggle)
  if developmentTools then headerControls.appendChild(devToggle)
  // A `?` beside an action or a role opens the Reference panel at its
  // rules (player aid design, "The `?` buttons").
  PlayerAid.onOpen((anchor, origin) => reference.open(Some(anchor), origin))
  private def setDev(open: Boolean): Unit =
    if open then
      settings.close(returnFocus = false)
      reference.close(returnFocus = false)
      dev.removeAttribute("hidden")
    else dev.setAttribute("hidden", "")
    devToggle.setAttribute("aria-expanded", open.toString)
    if open then close.focus() else devToggle.focus()
  devToggle.onclick = _ => setDev(dev.hasAttribute("hidden"))
  close.onclick = _ => setDev(false)
  private val escape: dom.KeyboardEvent => Unit = e => {
    if e.key == "Escape" && !dev.hasAttribute("hidden") then { e.preventDefault(); setDev(false) }
  }
  dev.addEventListener("keydown", escape)
  private val inspector = new CardInspectionOverlay(mount)
  CardInspection.onOpen:
    case CardInspection.Request.Card(card, origin) => inspector.show(card, origin)
    case CardInspection.Request.Text(title, lines, origin, plate, art,
          banner) =>
      inspector.showText(title, lines, origin, plate, art, banner)
    case CardInspection.Request.Festival(title, lines, at, grid, origin,
          banner) =>
      inspector.showFestival(title, lines, at, grid, origin, banner)
    case CardInspection.Request.FestivalMarker(grid, origin) =>
      inspector.showFestivalMarker(grid, origin)
    case CardInspection.Request.Supply(panel, origin) =>
      inspector.showSupply(panel, origin)
    case CardInspection.Request.Cards(title, cards, origin) =>
      inspector.showCards(title, cards, origin)
    case CardInspection.Request.Confirm(question, confirm, origin) =>
      inspector.showConfirm(question, confirm, origin)
    case CardInspection.Request.Choices(question, choices, origin) =>
      inspector.showChoices(question, choices, origin)
    case CardInspection.Request.Power(title, lines, grid, origin, banner) =>
      inspector.showPower(title, lines, grid, origin, banner)
    case CardInspection.Request.RuledCard(card, grid, origin) =>
      inspector.showRuled(card, grid, origin)
  // Chronicle Details (Chronicle Details design, slice 4): modal as the
  // log overlay is, one layer under the card overlay, which closes first.
  private val chronicleDetails = new ChronicleDetailsOverlay(mount,
    () => inspector.isOpen, () => inspector.hide(), () => inertBehind(true),
    () => inertBehind(false))
  ChronicleDetails.onOpen { origin =>
    if inspector.isOpen then inspector.hide()
    chronicleDetails.open(origin)
  }

  /** Every snapshot reaches Chronicle Details, so an open one stays
    * current. */
  def showChronicleDetails(projection: Option[GameProjection]): Unit =
    chronicleDetails.show(projection)

  /** Every snapshot reaches the Reference panel, which shows Explore while
    * Foundation I is Wide Horizons. */
  def showReference(projection: Option[GameProjection]): Unit =
    reference.showWideHorizons(ReferencePanel.wideHorizons(
      projection.fold(Vector.empty)(_.foundations)))

  /** Every snapshot's consent requests reach the inspector, so an open
    * consent column's list stays current (reconsider design, "Live while
    * open"). */
  def showConsentRequests(links: SitePowerLinks, position: Long,
      failure: Option[AnyRef]): Unit =
    inspector.showConsentRequests(links, position, failure)

  /** Closes Chronicle Details, and an inspector over it, so a dialog drawn
    * under it can open (implementation ruling R21). */
  def closeChronicleDetails(): Unit = chronicleDetails.hide()
  private var previousGame = ""
  private var previousDecision = ""

  def update(gameId: String, decisionKey: String, playerContent: dom.Element,
      worldContent: dom.Element, actionContent: dom.Element, development: dom.Element): Unit =
    val changedGame = previousGame != gameId
    PanelContent.replace(players.content, playerContent, players.heading, changedGame)
    PanelContent.replace(mapContent, worldContent, world.heading)
    PanelContent.replace(actions.content, actionContent, actions.heading,
      changedGame || previousDecision != decisionKey)
    if previousDecision.nonEmpty && previousDecision != decisionKey &&
        phonePane == "log" then
      table.setAttribute("data-actions-fresh", "")
    PanelContent.replace(devContent, development, devHeading)
    mapView.refresh(changedGame)
    settings.refresh()
    previousGame = gameId
    previousDecision = decisionKey

  /** The log is not rebuilt with the other panes: it only grows. The marker
    * is read once per seat, so the pane and the overlay divide at the same
    * entry. */
  def showLog(gameId: String, seatId: String,
      entries: Vector[distantlands.protocol.projection.LogEntry],
      colors: Map[String, String]): Unit =
    val sessionKey = s"$gameId|$seatId"
    if !logSeat.contains(sessionKey) then
      logSince = marker.open(gameId, seatId)
      logSeat = Some(sessionKey)
      logSeenThrough = logSince
    logShown = entries
    countUnseen()
    logPane.show(sessionKey, entries, colors, logSince)
    logOverlay.show(sessionKey, entries, colors, logSince)
    watchLog()

  def dispose(): Unit =
    mapView.dispose()
    sidebar.dispose()
    detachWheel()
    dev.removeEventListener("keydown", escape)
    CardInspection.clear()
    ChronicleDetails.clear()
    PlayerAid.clear()
    chronicleDetails.dispose()
    inspector.dispose()
    dom.window.removeEventListener("pagehide", leaving)
    logPane.dispose()
    logOverlay.dispose()
    settings.dispose()
    reference.dispose()
    table.remove()
    dev.remove()

private[frontend] object GameTableShell:
  /** Functional text holds 11px on screen (the design detector's floor). */
  private val NameFloorPx = 11.0
  /** A map card's name at rest is 0.95em of the map's 16px, 15.2px, which
    * crosses the floor at 0.72. Below it the compact face takes over and the
    * glance layer is set against the scale instead.
    */
  private val CompactBelow = NameFloorPx / 15.2
  def compactAtScale(scale: Double): Boolean = scale < CompactBelow

  /** Below this a site's face holds its name, tokens and defense at the
    * glance size and its requirement leaves it. Its pawns and warbands
    * keep their share of the site, and a pawn's name is hidden from
    * sight (game art rulings R50, R52). */
  private val TinyBelow = 0.4
  def tinyAtScale(scale: Double): Boolean = scale < TinyBelow

  /** A card slot's width on the mat in the map's own pixels, the same for
    * every card on the board: the mat fixes it. The compact name spans the
    * face to its 1px border.
    */
  private val CardWidthPx =
    MatLayout.DesignWidthPx * MatLayout.CardW / MatLayout.Width
  private val CardBorderScreenPx = 1.0

  /** The width one line of floor-sized text has on a map card at this
    * scale, in em of that text: what a name's longest word must fit
    * (`CardFace.nameWidthEm`). `None` is a scale that is not compact at all.
    */
  def nameBoxEm(scale: Double): Option[Double] = Option.when(compactAtScale(scale)) {
    (CardWidthPx * scale - 2 * CardBorderScreenPx) / NameFloorPx
  }
