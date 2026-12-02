package distantlands.frontend

import Dom.{all, click, one, press}
import distantlands.protocol.projection.FoundationProjection
import distantlands.protocol.reference.{ReferenceBlock, ReferenceMark,
  ReferenceText}
import org.scalajs.dom

/** The Reference panel (player aid design, "ReferencePanel"): the whole
  * reference on one page, opened at an anchor, closed by Close or Escape.
  * Runs under jsdom, which cannot scroll, so these check focus. */
class ReferencePanelSuite extends munit.FunSuite:
  private def mount: dom.Element = dom.document.querySelector("main")

  private def withPanel(check: (TestBrowser, ReferencePanel, () => Int)
      => Unit): Unit =
    val browser = new TestBrowser()
    var openings = 0
    val panel = new ReferencePanel(mount, () => openings += 1)
    mount.appendChild(panel.toggle)
    try check(browser, panel, () => openings)
    finally
      panel.dispose()
      browser.close()

  private def focused: dom.Element = dom.document.activeElement

  test("the jump list links every section by its heading, in order"):
    withPanel { (_, panel, _) =>
      assertEquals(all(panel.node, ".reference-jump a").map(_.textContent),
        ReferenceText.sections.map(_.heading))
      assertEquals(all(panel.node, ".reference-section").map(_.id),
        ReferenceText.sections.map(section => s"reference-${section.anchor}"))
    }

  test("every bracketed word in the reference is a glyph the table draws"):
    val tokens = ReferenceText.texts.flatMap(text =>
      """\[([a-z0-9-]+)\]""".r.findAllMatchIn(text).map(_.group(1)))
    val marked = ReferenceText.sections.flatMap(_.blocks).collect {
      case ReferenceBlock.Marked(ReferenceMark.Glyph(token), _) => token
    }
    assert(marked.nonEmpty)
    assertEquals(marked.filterNot(TokenSprite.isToken), Vector.empty[String])
    assert(tokens.nonEmpty)
    assertEquals(tokens.filterNot(TokenSprite.isToken).distinct,
      Vector.empty[String])

  test("the toggle opens the panel at its heading, and Close returns " +
      "focus to the toggle"):
    withPanel { (_, panel, openings) =>
      assert(!panel.isOpen)
      assertEquals(panel.node.getAttribute("role"), "dialog")
      panel.toggle.click()
      assert(panel.isOpen)
      assertEquals(openings(), 1)
      assertEquals(panel.toggle.getAttribute("aria-expanded"), "true")
      assertEquals(focused, one(panel.node, ".pane-heading"))
      one(panel.node, ".reference-close").asInstanceOf[dom.html.Button]
        .click()
      assert(!panel.isOpen)
      assertEquals(panel.toggle.getAttribute("aria-expanded"), "false")
      assertEquals(focused, panel.toggle)
    }

  test("opening at an anchor focuses that section's or entry's heading; " +
      "opening again while open does not call `opening` twice"):
    withPanel { (browser, panel, openings) =>
      val origin = ServerUiSupport.button("?", "")
      mount.appendChild(origin)
      panel.open(Some("recover"), origin)
      assertEquals(focused, one(panel.node, "#reference-recover h3"))
      panel.open(Some("action-muster"), origin)
      assertEquals(focused, one(panel.node, "#reference-action-muster h4"))
      panel.open(Some("card-powers"), origin)
      assertEquals(focused, one(panel.node, "#reference-card-powers"))
      assertEquals(openings(), 1)
      press(panel.node, "Escape")
      assert(!panel.isOpen)
      assertEquals(focused, origin)
    }

  test("closing after the opener left the page returns focus to the toggle"):
    withPanel { (_, panel, _) =>
      val origin = ServerUiSupport.button("?", "")
      mount.appendChild(origin)
      panel.open(None, origin)
      origin.remove()
      panel.close()
      assertEquals(focused, panel.toggle)
    }

  test("a jump link moves focus to its section heading"):
    withPanel { (_, panel, _) =>
      panel.toggle.click()
      click(one(panel.node, ".reference-jump a[href='#reference-sites']"))
      assertEquals(focused, one(panel.node, "#reference-sites h3"))
    }

  test("Explore shows only when Foundation I is Wide Horizons"):
    withPanel { (_, panel, _) =>
      val explore = one(panel.node, "#reference-action-explore")
      assert(explore.hasAttribute("hidden"))
      panel.showWideHorizons(true)
      assert(!explore.hasAttribute("hidden"))
      panel.showWideHorizons(false)
      assert(explore.hasAttribute("hidden"))
    }
    assert(ReferencePanel.wideHorizons(Vector(
      FoundationProjection(1, "normal", "Wide Horizons", ""))))
    assert(!ReferencePanel.wideHorizons(Vector(
      FoundationProjection(1, "normal", "Imperial Maps", ""))))
    assert(!ReferencePanel.wideHorizons(Vector.empty))

  test("an entry shows its name, its cost line and its text"):
    withPanel { (_, panel, _) =>
      val search = one(panel.node, "#reference-action-search")
      assertEquals(one(search, ".reference-entry-name").textContent, "Search")
      val head = one(search, ".reference-entry-head")
      assertEquals(one(head, ".reference-cost").textContent, "2–4 Supply")
      assertEquals(head.firstElementChild.tagName, "H4")
      assert(one(search, ".rules-power").textContent
        .startsWith("Draw 3 cards"))
    }

  test("a section heading's name excludes its cost, drawn beside it"):
    withPanel { (_, panel, _) =>
      val minor = one(panel.node, "#reference-minor-actions")
      assertEquals(one(minor, "h3").textContent, "Minor actions")
      assertEquals(one(minor, ".reference-entry-head > .reference-cost")
        .textContent, "0 Supply")
    }

  test("the Campaign summary is a table whose cells carry their column " +
      "for a narrow panel"):
    withPanel { (_, panel, _) =>
      val table = one(panel.node, "#reference-campaign table")
      assertEquals(all(table, "th").map(_.textContent), Vector("Type",
        "Defense force", "Targets / Defense dice"))
      assertEquals(all(table, "tbody tr").size, 2)
      assertEquals(all(table, "tbody td").map(_.getAttribute("data-label"))
        .take(3), Vector("Type", "Defense force", "Targets / Defense dice"))
    }

  test("the card restrictions are drawn as the cards' own banners"):
    withPanel { (_, panel, _) =>
      assertEquals(all(panel.node, ".reference-marked .restriction-mark")
        .map(_.getAttribute("aria-label")),
        Vector("Site only", "Adviser only", "Locked"))
    }
