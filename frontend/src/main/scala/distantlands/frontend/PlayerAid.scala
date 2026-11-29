package distantlands.frontend

import distantlands.protocol.reference.ReferenceAid
import org.scalajs.dom

/** The table's player aid (player aid design, "The Player aid setting"
  * and "The `?` buttons"): whether the `?` buttons are drawn, the slot
  * they open the Reference panel through, and the `?` itself.
  *
  * One object, as `GameArt` is: the `?` buttons are drawn by renderers
  * that carry no session. The preference lives in `localStorage`, and
  * `onChange`'s listener redraws the table when it flips. The action panel
  * and the player areas are rebuilt on every snapshot and cannot own the
  * panel, so a `?` asks whatever `GameTableShell` registered, as the
  * Chronicle Details button asks `ChronicleDetails`.
  */
private[frontend] object PlayerAid:
  /** The preference's `localStorage` key; "off" turns the aid off, and
    * anything else, or nothing, leaves it on. */
  val PreferenceKey = "distantlands.player-aid"

  private var storage: ChronicleStorage = new MemoryChronicleStorage()
  private var on = true
  private var listener: () => Unit = () => ()
  private var handler = Option.empty[(String, dom.html.Element) => Unit]

  /** Reads the preference from `browser`, or keeps it for the page alone
    * when the browser stores nothing. */
  def start(browser: Option[ChronicleStorage]): Unit =
    storage = browser.getOrElse(new MemoryChronicleStorage())
    on = !storage.read(PreferenceKey).contains("off")

  def enabled: Boolean = on

  /** Saves the preference and tells the listener, which redraws the table.
    * The switch holds for the page even when the browser refuses to store
    * it. */
  def setEnabled(value: Boolean): Unit =
    on = value
    storage.write(PreferenceKey, if value then "on" else "off")
    listener()

  def onChange(value: () => Unit): Unit = listener = value

  def onOpen(value: (String, dom.html.Element) => Unit): Unit =
    handler = Some(value)

  def clear(): Unit = handler = None

  /** Opens the Reference panel at `anchor`; closing it returns focus to
    * `origin`. */
  def open(anchor: String, origin: dom.html.Element): Unit =
    handler.foreach(_(anchor, origin))

  /** A `?` named `name` for `aid`: its hover note is the aid's text, drawn
    * with its glyphs, and a click opens the Reference panel at the aid's
    * anchor. It is never withheld, since reading the rules is never
    * refused, and its click stops here, so a player area that answers a
    * click does not take it too. */
  def button(name: String, aid: ReferenceAid): dom.html.Button =
    val control = ServerUiSupport.button("?", "aid-button")
    control.setAttribute("aria-label", name)
    HoverTip.setMarkup(control, aid.text)
    control.addEventListener("click", (event: dom.Event) => {
      event.stopPropagation()
      open(aid.anchor, control)
    })
    control

  /** Back to a page that has asked for nothing, for the suites. */
  def reset(): Unit =
    storage = new MemoryChronicleStorage()
    on = true
    listener = () => ()
    handler = None
