package distantlands.gameplay

import distantlands.gameplay.powers.economy.HallowedSpringCard
import distantlands.model._
import distantlands.testkit.Table.{p1, p2, p3}

class AskSuite extends munit.FunSuite:
  private val decline = DecisionOptionRef.Button("decline")

  /** A player to name, or `None` to decline, as Royal Line asks. */
  private val naming =
    AskOne("name", OptionKind.player.orButton(decline, "Decline"))

  private def chose(decision: String, ref: DecisionOptionRef): Answered =
    Answered(decision, DecisionAnswer.ChooseOneAnswer(ref), p1)

  test("ask offers each choice as its option, in order"):
    val asked = naming.ask(p1, Vector(None, Some(p2), Some(p3)))(
      DecisionQuery.ChooseOne(_))
    assertEquals(asked, Decide("name", p1, DecisionQuery.ChooseOne(Vector(
      DecisionOption.Button(decline, "Decline"),
      DecisionOption.Player(DecisionOptionRef.Player(p2)),
      DecisionOption.Player(DecisionOptionRef.Player(p3))))))

  test("the answer decodes to its value with no choices to look it up " +
      "in, a Decline button as None"):
    assertEquals(naming.chosen(
      Vector(chose("name", DecisionOptionRef.Player(p3)))), Some(Some(p3)))
    assertEquals(naming.chosen(Vector(chose("name", decline))), Some(None))

  test("an unanswered decision reads as nothing, and a required read " +
      "refuses the walk naming the decision; Continue reads as no answer"):
    val other = Vector(chose("other", DecisionOptionRef.Player(p2)))
    assertEquals(naming.chosen(other), None)
    assertEquals(naming.required(other), Left(AskOne.missing("name")))
    assertEquals(naming.chosen(Vector(chose("name", Decide.Pass))), None)

  test("an answer of another kind fails, naming the decision"):
    val thrown = intercept[IllegalStateException](naming.chosen(
      Vector(chose("name", DecisionOptionRef.Site(SiteId("a"))))))
    assert(thrown.getMessage.contains("site:a to name"), thrown.getMessage)

  test("latest reads a loop's latest answer, where chosen reads its first"):
    val looped = Vector(chose("name", DecisionOptionRef.Player(p2)),
      chose("name", DecisionOptionRef.Player(p3)))
    assertEquals(naming.chosen(looped), Some(Some(p2)))
    assertEquals(naming.latest(looped), Some(Some(p3)))

  test("buttons stand for their values, and yes/no for a Boolean"):
    val accept = DecisionOptionRef.Button("accept")
    val answer = AskOne("answer",
      OptionKind.yesNo(accept, "Accept", decline, "Decline"))
    assertEquals(answer.ask(p1, Vector(false, true))(
      DecisionQuery.ChooseOne(_)).query, DecisionQuery.ChooseOne(Vector(
        DecisionOption.Button(decline, "Decline"),
        DecisionOption.Button(accept, "Accept"))))
    assertEquals(answer.chosen(Vector(chose("answer", accept))), Some(true))

  test("a site card reads as a denizen or an edifice, and shownAs keeps " +
      "the reading of an option shown unavailable"):
    val card = AskOne("card", OptionKind.denizen.or(OptionKind.edifice)
      .shownAs((_, shown) => DecisionOption.Unavailable(shown,
        OptionReason.Written("not now"))))
    val spring = HallowedSpringCard.id
    assertEquals(card.chosen(Vector(chose("card",
      DecisionOptionRef.Edifice(spring)))), Some(Right(spring)))

  test("a choose-many answer decodes in answer order"):
    val keeping = AskMany("keep", OptionKind.site)
    val answered = Vector(Answered("keep", DecisionAnswer.ChooseManyAnswer(
      Vector(DecisionOptionRef.Site(SiteId("c")),
        DecisionOptionRef.Site(SiteId("a")))), p1))
    assertEquals(keeping.chosen(answered),
      Some(Vector(SiteId("c"), SiteId("a"))))
    assertEquals(keeping.required(Vector.empty),
      Left(AskOne.missing("keep")))
