package distantlands.gameplay.powers

import distantlands.model._
import distantlands.testkit.Table.{p1, p2, p3}

class AskSuite extends munit.FunSuite:
  private val decline = DecisionOptionRef.Button("decline")

  /** A player to name, or `None` to decline, as Royal Line asks. */
  private val naming = AskOne[Option[PlayerId]]("name", {
    case Some(player) => DecisionOption.Player(DecisionOptionRef.Player(player))
    case None => DecisionOption.Button(decline, "Decline")
  })
  private val choices = Vector(None, Some(p2), Some(p3))

  private def chose(decision: String, ref: DecisionOptionRef): Answered =
    Answered(decision, DecisionAnswer.ChooseOneAnswer(ref), p1)

  test("ask offers each choice as its option, in order"):
    val asked = naming.ask(p1, choices)(DecisionQuery.ChooseOne(_))
    assertEquals(asked, Decide("name", p1, DecisionQuery.ChooseOne(Vector(
      DecisionOption.Button(decline, "Decline"),
      DecisionOption.Player(DecisionOptionRef.Player(p2)),
      DecisionOption.Player(DecisionOptionRef.Player(p3))))))

  test("the answer reads back as the value whose option it names, a " +
      "Decline button as None"):
    assertEquals(naming.chosen(
      Vector(chose("name", DecisionOptionRef.Player(p3))), choices),
      Some(Some(p3)))
    assertEquals(naming.chosen(Vector(chose("name", decline)), choices),
      Some(None))

  test("an unanswered decision reads as nothing, and a required read " +
      "refuses the walk naming the decision"):
    val other = Vector(chose("other", DecisionOptionRef.Player(p2)))
    assertEquals(naming.chosen(other, choices), None)
    assertEquals(naming.required(other, choices),
      Left(PowerAnswers.missing("name")))

  test("latest reads a loop's latest answer, where chosen reads its first"):
    val looped = Vector(chose("name", DecisionOptionRef.Player(p2)),
      chose("name", DecisionOptionRef.Player(p3)))
    assertEquals(naming.chosen(looped, choices), Some(Some(p2)))
    assertEquals(naming.latest(looped, choices), Some(Some(p3)))

  test("a choose-many answer reads back in answer order"):
    val keeping = AskMany[SiteId]("keep", site =>
      DecisionOption.Site(DecisionOptionRef.Site(site)))
    val sites = Vector(SiteId("a"), SiteId("b"), SiteId("c"))
    val answered = Vector(Answered("keep", DecisionAnswer.ChooseManyAnswer(
      Vector(DecisionOptionRef.Site(SiteId("c")),
        DecisionOptionRef.Site(SiteId("a")))), p1))
    assertEquals(keeping.chosen(answered, sites),
      Some(Vector(SiteId("c"), SiteId("a"))))
    assertEquals(keeping.required(Vector.empty, sites),
      Left(PowerAnswers.missing("keep")))
