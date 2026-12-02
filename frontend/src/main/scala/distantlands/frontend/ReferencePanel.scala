package distantlands.frontend

import distantlands.protocol.projection.FoundationProjection
import distantlands.protocol.reference.{ReferenceBlock, ReferenceMark,
  ReferenceText}
import org.scalajs.dom
import scala.scalajs.js
import ServerUiSupport._

/** The Reference panel (player aid design): the printed reference cards,
  * Explore and the Laws and Restrictions of Citizenship on one scrolling
  * page, with a jump list to each section. It opens where Settings does,
  * built as that dialog is, and is not modal: the table stays live beside
  * it, so a player can read while choosing.
  *
  * `opening` runs before a closed panel opens, so the shell can close what
  * shares its place. `open` takes the anchor to show, or none for the top,
  * and the control to give focus back to on close. The content is drawn
  * once; only Explore's visibility changes, with Foundation I.
  */
private[frontend] final class ReferencePanel(mount: dom.Element,
    opening: () => Unit):
  val toggle: dom.html.Button = button("Reference", "reference-toggle")
  toggle.setAttribute("aria-controls", "reference-panel")
  toggle.setAttribute("aria-expanded", "false")

  val node: dom.html.Element =
    element("aside", "reference-panel").asInstanceOf[dom.html.Element]
  node.id = "reference-panel"
  node.setAttribute("hidden", "")
  node.setAttribute("role", "dialog")
  node.setAttribute("aria-labelledby", "reference-heading")
  private val header = element("div", "pane-header")
  private val heading =
    text("h2", "pane-heading", "Reference").asInstanceOf[dom.html.Element]
  heading.id = "reference-heading"
  heading.tabIndex = -1
  private val closeButton = button("Close", "reference-close")
  header.appendChild(heading)
  header.appendChild(closeButton)
  private val content = element("div", "pane-content reference-content")
  node.appendChild(header)
  node.appendChild(content)
  mount.appendChild(node)

  private var opener = Option.empty[dom.html.Element]

  private def idOf(anchor: String): String = s"reference-$anchor"

  private def focusable(tag: String, classes: String, words: String)
      : dom.html.Element =
    val made = text(tag, classes, words).asInstanceOf[dom.html.Element]
    made.tabIndex = -1
    made

  /** A heading holding only its name, so the accessible name stays the name,
    * beside its cost line, if any, in a row of their own. */
  private def named(tag: String, classes: String, name: String,
      cost: Option[String]): dom.Element =
    val head = element("div", "reference-entry-head")
    head.appendChild(focusable(tag, classes, name))
    cost.foreach { line =>
      val span = element("span", "reference-cost")
      RulesTextRenderer.inline(line, span)
      head.appendChild(span)
    }
    head

  private def block(value: ReferenceBlock): dom.Element = value match
    case ReferenceBlock.Entry(anchor, name, cost, paragraphs, foundation) =>
      val entry = element("div", "reference-entry")
      entry.id = idOf(anchor)
      entry.appendChild(named("h4", "reference-entry-name", name, cost))
      paragraphs.foreach(text => entry.appendChild(
        RulesTextRenderer.power(text)))
      foundation.foreach { face =>
        entry.setAttribute("data-foundation", face)
        entry.setAttribute("hidden", "")
      }
      entry
    case ReferenceBlock.Paragraph(text) => RulesTextRenderer.power(text)
    case ReferenceBlock.Subheading(anchor, words) =>
      val sub = focusable("h4", "reference-subheading", words)
      sub.id = idOf(anchor)
      sub
    case ReferenceBlock.Table(head, rows) =>
      val table = element("table", "reference-table")
      val thead = element("thead", "")
      val headRow = element("tr", "")
      head.foreach(words => headRow.appendChild(text("th", "", words)))
      thead.appendChild(headRow)
      table.appendChild(thead)
      val tbody = element("tbody", "")
      rows.foreach { row =>
        val tr = element("tr", "")
        row.zip(head).foreach { (cell, column) =>
          val td = element("td", "")
          // A narrow panel stacks each row and names each cell's column.
          td.setAttribute("data-label", column)
          RulesTextRenderer.rich(cell, td)
          tr.appendChild(td)
        }
        tbody.appendChild(tr)
      }
      table.appendChild(tbody)
      table
    case ReferenceBlock.Marked(mark, text) =>
      val row = element("div", "reference-marked")
      val holder = element("span", "reference-mark")
      mark match
        case ReferenceMark.Glyph(token) =>
          holder.appendChild(RulesTextRenderer.glyph(token))
        case ReferenceMark.Restriction(kind) =>
          PowerMarks.restrictionMark(kind).foreach(holder.appendChild)
      row.appendChild(holder)
      row.appendChild(RulesTextRenderer.power(text))
      row

  private val jump = element("nav", "reference-jump")
  jump.setAttribute("aria-label", "Reference sections")
  private val jumpList = element("ul", "")
  jump.appendChild(jumpList)
  content.appendChild(jump)
  ReferenceText.sections.foreach { section =>
    val item = element("li", "")
    val link = dom.document.createElement("a").asInstanceOf[dom.html.Anchor]
    link.href = s"#${idOf(section.anchor)}"
    link.textContent = section.heading
    // The table's address is its query; a fragment would only scroll the
    // page, so the link moves within the panel instead.
    link.onclick = event =>
      event.preventDefault()
      show(section.anchor)
    item.appendChild(link)
    jumpList.appendChild(item)
    val drawn = element("section", "reference-section")
    drawn.id = idOf(section.anchor)
    drawn.appendChild(named("h3", "reference-section-heading",
      section.heading, section.cost))
    section.blocks.foreach(value => drawn.appendChild(block(value)))
    content.appendChild(drawn)
  }

  def isOpen: Boolean = !node.hasAttribute("hidden")

  /** The element an anchor names, unless it is hidden. */
  private def target(anchor: String): Option[dom.html.Element] =
    Option(node.querySelector(s"#${idOf(anchor)}"))
      .map(_.asInstanceOf[dom.html.Element])
      .filterNot(_.hasAttribute("hidden"))

  /** Scrolls an anchor's element to the top of the panel and focuses its
    * heading: the element itself when it is one, else its first. */
  private def show(anchor: String): Unit =
    target(anchor).foreach { found =>
      val focus =
        if found.hasAttribute("tabindex") then found
        else Option(found.querySelector("[tabindex='-1']"))
          .map(_.asInstanceOf[dom.html.Element]).getOrElse(found)
      val scrolling = found.asInstanceOf[js.Dynamic]
      if !js.isUndefined(scrolling.scrollIntoView) then
        scrolling.scrollIntoView(js.Dynamic.literal(block = "start"))
      focus.asInstanceOf[js.Dynamic]
        .focus(js.Dynamic.literal(preventScroll = true))
    }

  def open(anchor: Option[String], origin: dom.html.Element): Unit =
    if !isOpen then
      opening()
      node.removeAttribute("hidden")
      toggle.setAttribute("aria-expanded", "true")
    opener = Some(origin)
    anchor.filter(target(_).nonEmpty) match
      case Some(found) => show(found)
      case None =>
        content.scrollTop = 0
        heading.focus()

  /** Hides the panel. Focus returns to the control that opened it unless
    * another dialog is taking it. */
  def close(returnFocus: Boolean = true): Unit =
    val wasOpen = isOpen
    node.setAttribute("hidden", "")
    toggle.setAttribute("aria-expanded", "false")
    if wasOpen && returnFocus then opener.filter(_.isConnected).getOrElse(toggle).focus()

  /** Shows Explore when Foundation I is Wide Horizons. */
  def showWideHorizons(on: Boolean): Unit =
    node.querySelectorAll("[data-foundation]").foreach { found =>
      if on then found.removeAttribute("hidden")
      else found.setAttribute("hidden", "")
    }

  toggle.onclick = _ => if isOpen then close() else open(None, toggle)
  closeButton.onclick = _ => close()
  private val escape: dom.KeyboardEvent => Unit = event =>
    if event.key == "Escape" && isOpen then
      event.preventDefault()
      close()
  node.addEventListener("keydown", escape)

  def dispose(): Unit =
    node.removeEventListener("keydown", escape)
    toggle.remove()
    node.remove()

private[frontend] object ReferencePanel:
  /** Whether Foundation I is Wide Horizons, the face that adds Explore. */
  def wideHorizons(foundations: Vector[FoundationProjection]): Boolean =
    foundations.exists(foundation => foundation.number == 1 &&
      foundation.name == ReferenceText.WideHorizons)
