package distantlands.protocol.reference

/** What each `?` gives (player aid design, "The `?` buttons"): the card's
  * wording less its cost line, and where the Reference panel opens. */
class ReferenceAidSuite extends munit.FunSuite:
  private val pointing = Set("campaign", "recover", "challenge")

  test("a body is an entry's paragraphs, or a section's own paragraphs, " +
      "joined by a space"):
    assertEquals(ReferenceText.body("action-recover"),
      Some("Try to take a relic from your site by rolling [defense-die]."))
    assert(ReferenceText.body("action-trade").exists(
      _.contains("matching adviser. **or** Burn")))
    assert(ReferenceText.body("minor-actions").exists(
      _.startsWith("**Play** or discard facedown adviser.")))
    assertEquals(ReferenceText.body("no-such-anchor"), None)

  test("every aid opens at an anchor the reference has, and quotes one"):
    (ReferenceAid.actions.values.toVector :+ ReferenceAid.citizenship)
      .foreach { aid =>
        assert(ReferenceText.anchors.contains(aid.anchor), aid)
        assert(ReferenceText.anchors.contains(aid.source), aid)
      }

  test("every aid has a non-empty note"):
    (ReferenceAid.actions.values.toVector :+ ReferenceAid.citizenship)
      .foreach(aid => assert(aid.text.nonEmpty, aid))

  test("every action's note, less the closing pointer, appears word for " +
      "word in the text it quotes"):
    ReferenceAid.actions.foreach { (id, aid) =>
      val quoted = aid.text.stripSuffix(s" ${ReferenceAid.FullRules}")
      assert(ReferenceText.body(aid.source).exists(_.contains(quoted)),
        s"$id: $quoted")
    }

  test("Campaign, Recover and Challenge point to the full rules and open " +
      "at their sections; no other note does"):
    ReferenceAid.actions.foreach { (id, aid) =>
      assertEquals(aid.text.endsWith(ReferenceAid.FullRules),
        pointing(id), id)
    }
    pointing.foreach(id =>
      assertEquals(ReferenceAid.actions(id).anchor, id))
    assertEquals(ReferenceAid.FullRules, "Click ? for the full rules.")
    assert(!ReferenceAid.actions.values.exists(
      _.text.contains("(See next page.)")))

  test("both Trade buttons give the one Trade entry"):
    assertEquals(ReferenceAid.actions("trade.favor"),
      ReferenceAid.actions("trade.secret"))
    assertEquals(ReferenceAid.actions("trade.favor").anchor, "action-trade")

  test("each minor action gives its own clause and opens at Minor actions"):
    assertEquals(ReferenceAid.actions("peek-site-relics"),
      ReferenceAid("**Peek** at relics at your site.", "minor-actions",
        "minor-actions"))
    Vector("play-facedown-adviser", "reveal-owned-relic", "move-warbands",
      "negotiation").foreach(id =>
      assertEquals(ReferenceAid.actions(id).anchor, "minor-actions", id))

  test("Transfer warbands and Exile yourself open at their laws"):
    assertEquals(ReferenceAid.actions("transfer-warbands").anchor,
      "warband-transfers")
    assertEquals(ReferenceAid.actions("self-exile").anchor, "self-exile")
    assert(ReferenceAid.actions("self-exile").text
      .startsWith("As a minor action, you may give [favor]"))

  test("Explore opens at its entry with its whole text"):
    assertEquals(ReferenceAid.actions("explore").anchor, "action-explore")
    assert(ReferenceAid.actions("explore").text
      .contains("Explore works like a Recover action"))

  test("the role's aid is the Citizenship section, named as it is headed"):
    assertEquals(ReferenceAid.citizenship, ReferenceAid(
      "Laws and Restrictions of Citizenship", "citizenship", "citizenship"))
    assertEquals(ReferenceText.sections.find(_.anchor == "citizenship")
      .map(_.heading), Some(ReferenceAid.citizenship.text))
