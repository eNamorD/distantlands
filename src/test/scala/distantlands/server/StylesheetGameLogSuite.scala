package distantlands.server

/** Which game log headlines stick (game log design, "Pane" and "Overlay"). */
class StylesheetGameLogSuite extends StylesheetText:
  private def sticky(selector: String): Boolean =
    val rules = uncommented.split("}").toVector
    rules.exists(rule => rule.contains("position: sticky") &&
      rule.takeWhile(_ != '{').split(",").map(_.trim).contains(selector))

  test("the pane sticks its turn and round headlines, so the Chronicle Phase covers the last turn"):
    assert(sticky(".pane-log .game-log .log-turn"))
    assert(sticky(".pane-log .game-log .log-round"))

  test("the overlay sticks its round headlines"):
    assert(sticky(".log-overlay .game-log .log-round"))
