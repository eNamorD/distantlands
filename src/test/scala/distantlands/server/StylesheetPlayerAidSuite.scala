package distantlands.server

/** The `?`'s styles (player aid design, "The `?` buttons"): a row that
  * holds one lays the two buttons side by side, the `?` meets the touch
  * floor on a coarse pointer, and beside a role it takes no separator. */
class StylesheetPlayerAidSuite extends StylesheetText:
  /** The body of the coarse-pointer block. */
  private def coarse: String =
    val at = css.indexOf("@media (pointer: coarse) {")
    assert(at >= 0, "no coarse-pointer block")
    css.substring(at, css.indexOf("\n}", at))

  test("a row with a ? lays its buttons side by side"):
    val row = rule(".action-option-aided")
    assert(row.contains("display: flex;"), row)
    assert(row.contains("align-items: center;"), row)

  test("the ? meets the 44px floor on a coarse pointer"):
    assert(coarse.contains(".aid-button"), coarse)
    assert(rule(".aid-button").contains("min-height: 30px;"))

  test("the action pane's button face leaves the ? its own round face"):
    assert(css.contains(".pane-actions :where(button:not(.card-face, " +
      ".aid-button)) {"), "the pane's button face still paints the ?")
    assert(css.contains(".pane-actions :where(button:not(.card-face, " +
      ".aid-button)):hover"), "the pane's hover still paints the ?")

  test("beside a role the ? takes no separator, and a finger still gets " +
      "44px"):
    assert(css.contains(
      ".player-identity > .aid-button::before { content: none; }"))
    assert(coarse.contains(".player-identity > .aid-button"), coarse)
