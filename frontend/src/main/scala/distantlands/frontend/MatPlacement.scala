package distantlands.frontend

import org.scalajs.dom

/** Puts DOM elements where `MatLayout` says, so `MatLayout` itself stays
  * free of the DOM (real proportions design). */
private[frontend] object MatPlacement:
  /** Places `node` at `rect`, each length a percentage of `parent`, which
    * is the rectangle of the element it is positioned in. */
  def place[E <: dom.Element](node: E, rect: MatRect,
      parent: MatRect = MatLayout.Mat): E =
    node.classList.add("mat-slot")
    val style = node.asInstanceOf[dom.html.Element].style
    rect.percentOf(parent).foreach((property, value) =>
      style.setProperty(property, value))
    node
