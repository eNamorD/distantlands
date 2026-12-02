package distantlands.gameplay

import distantlands.gameplay.actions.negotiation.{DealRules, NegotiationDeal,
  TravelingNegotiatorCard}
import distantlands.gameplay.cards.{BrokenPeaksSite, DunesSite}
import distantlands.gameplay.powers.AdviserLimit
import distantlands.gameplay.powers.action.BrassHorseCard
import distantlands.gameplay.powers.campaign.StickyFireCard
import distantlands.gameplay.powers.search.TruthfulHarpCard
import distantlands.gameplay.setup.FirstGameSetupFixture.catalog
import distantlands.model._
import distantlands.model.DecisionAnswer.{AcceptDeal, ChooseManyAnswer, DeclineDeal, ProposeTerms}
import distantlands.model.OathViolation.InsufficientFavor
import distantlands.testkit.Table
import distantlands.testkit.Table.{p1, p2, p3}

/** The deal as a pure function of the answers recorded so far. */
class NegotiationDealSuite extends munit.FunSuite:
  private val site = BrokenPeaksSite.id
  private val p1Relic = BrassHorseCard.id
  private val p2Relic = TruthfulHarpCard.id
  private val siteRelic = StickyFireCard.id

  /** Every player stands at Broken Peaks with 5 favor and one facedown
    * relic: p1 holds Brass Horse with a secret on it, p2 Truthful Harp and
    * p3 Grand Mask. Broken Peaks also holds Sticky Fire, which p1 knows. */
  private def gathered: Table = Table.start
    .pawn(p1, at = site).pawn(p2, at = site).pawn(p3, at = site)
    .favor(p1, 5).favor(p2, 5).favor(p3, 5)
    .relic(p1, p1Relic, facedown = true).tokens(p1Relic, secrets = 1)
    .relic(p2, p2Relic, facedown = true)
    .relic(p3, GrandMaskCard, facedown = true)
    .relicAt(siteRelic, at = site)
    .knowsRelicAt(p1, siteRelic, at = site)

  private val ready: ReadyGame = gathered.ready
  private val dealId = NegotiationDeal.dealDecisionId

  private def said(by: PlayerId, answer: DecisionAnswer) =
    Answered(dealId, answer, by)
  private val gift = NegotiationTerms(Vector(NegotiationTransfer(p2, 2, Vector.empty)))
  private def fold(answers: Answered*) =
    NegotiationDeal.fold(NegotiationDeal.NegotiationPrefix,
      Vector(p1, p2), answers.toVector)

  test("a fresh deal is empty, open and not agreed"):
    val deal = fold()
    assertEquals(deal.terms, Map(p1 -> NegotiationTerms(), p2 -> NegotiationTerms()))
    assert(!deal.hasSubstance && !deal.closed && !deal.agreed)

  test("a proposal replaces its author's whole terms and clears every acceptance"):
    val deal = fold(said(p1, ProposeTerms(gift)), said(p2, AcceptDeal),
      said(p2, ProposeTerms(NegotiationTerms())))
    assertEquals(deal.terms(p1), gift)
    assertEquals(deal.terms(p2), NegotiationTerms())
    assertEquals(deal.accepted, Set.empty[PlayerId])
    assert(deal.hasSubstance)

  test("the deal is agreed only when every participant accepted terms with substance"):
    val once = fold(said(p1, ProposeTerms(gift)), said(p2, AcceptDeal))
    assert(!once.closed && !once.agreed)
    val all = fold(said(p1, ProposeTerms(gift)), said(p2, AcceptDeal),
      said(p1, AcceptDeal))
    assert(all.closed && all.agreed)

  test("an adviser alone is substance"):
    val deal = fold(said(p1, ProposeTerms(NegotiationTerms(Vector(
      NegotiationTransfer(p2, 0, Vector.empty, Vector(DenizenId("d1"))))))))
    assert(deal.hasSubstance)

  test("a site alone is substance"):
    val deal = fold(said(p1, ProposeTerms(NegotiationTerms(Vector(
      NegotiationTransfer(p2, 0, Vector.empty, Vector.empty,
        Vector(SiteId("site:dunes"))))))))
    assert(deal.hasSubstance)

  test("a secret alone is substance"):
    val deal = fold(said(p1, ProposeTerms(NegotiationTerms(Vector(
      NegotiationTransfer(p2, 0, Vector.empty, secrets = 1))))))
    assert(deal.hasSubstance)

  test("a transfer row refuses a negative number of secrets"):
    intercept[IllegalArgumentException](NegotiationTransfer(p2, 0,
      Vector.empty, secrets = -1))

  test("a promise alone is substance, and editing it clears every acceptance"):
    val promise = NegotiationTerms(promises = Vector("I will not attack you."))
    val agreed = fold(said(p1, ProposeTerms(promise)), said(p2, AcceptDeal),
      said(p1, AcceptDeal))
    assert(agreed.hasSubstance && agreed.agreed)
    val edited = fold(said(p1, ProposeTerms(promise)), said(p2, AcceptDeal),
      said(p1, ProposeTerms(NegotiationTerms(promises =
        Vector("I will not attack you this round.")))))
    assertEquals(edited.accepted, Set.empty[PlayerId])
    val binding = fold(said(p1, ProposeTerms(NegotiationTerms(
      bindingPromises = Vector("I will give you 1 favor next turn.")))))
    assert(binding.hasSubstance)

  test("a decline closes the deal without agreeing it"):
    val deal = fold(said(p1, ProposeTerms(gift)), said(p1, AcceptDeal),
      said(p2, DeclineDeal))
    assert(deal.closed && deal.declined && !deal.agreed)

  test("answers to other decisions are ignored"):
    val stray = Answered(NegotiationDeal.negotiatorsDecisionId,
      ChooseManyAnswer(Vector(DecisionOptionRef.Player(p2))), p1)
    assertEquals(fold(stray), fold())

  test("eligible lists the other players at the actor's site, in table order"):
    assertEquals(NegotiationDeal.eligible(catalog, ready, p1, Vector.empty),
      Vector(p2, p3))
    assertEquals(NegotiationDeal.eligible(catalog,
      gathered.pawn(p3, at = DunesSite).ready, p1, Vector.empty), Vector(p2))
    assertEquals(NegotiationDeal.eligible(catalog,
      gathered.pawn(p2, at = DunesSite).pawn(p3, at = DunesSite).ready, p1,
      Vector.empty),
      Vector.empty[PlayerId])

  test("eligible adds the players a power reaches, in table order"):
    val away = gathered.pawn(p2, at = DunesSite)
      .adviser(p2, TravelingNegotiatorCard.id)
    assertEquals(
      NegotiationDeal.eligible(catalog, away.ready, p1, Vector.empty),
      Vector(p2, p3))

  test("participants come from the negotiator answer, else the one candidate"):
    val chosen = PendingTree(Vector("1"), Vector(Answered(
      NegotiationDeal.negotiatorsDecisionId,
      ChooseManyAnswer(Vector(DecisionOptionRef.Player(p3))), p1)))
    assertEquals(NegotiationDeal.participants(ready, p1, Vector(p2, p3),
      chosen), Vector(p1, p3))
    assertEquals(NegotiationDeal.participants(ready, p1, Vector(p2),
      PendingTree(Vector.empty, Vector.empty)), Vector(p1, p2))

  test("the snapshot carries each author's own bounds and who may accept"):
    val deal = fold(said(p1, ProposeTerms(gift)), said(p1, AcceptDeal))
    val query = NegotiationDeal.snapshot(catalog, ready, deal, DealRules(),
      AdviserLimit)
    assertEquals(query.participants, Vector(p1, p2))
    assertEquals(query.terms(p1), gift)
    assertEquals(query.accepted, Set(p1))
    assertEquals(query.acceptors, Set(p2))
    val own = query.bounds(p1)
    assertEquals(own.recipients, Vector(p2))
    assertEquals(own.maxFavor, 5)
    assertEquals(own.relics, Vector(p1Relic))
    assert(own.disclosures.contains(
      NegotiationDisclosureRef.HeldRelic(p1, p1Relic)))
    assert(own.disclosures.contains(
      NegotiationDisclosureRef.SiteRelic(site, siteRelic)))
    assert(query.bounds(p2).disclosures.contains(
      NegotiationDisclosureRef.HeldRelic(p2, p2Relic)))
    assert(!query.bounds(p2).disclosures.exists {
      case NegotiationDisclosureRef.SiteRelic(_, _) => true
      case _ => false
    })

  test("an empty deal has no acceptors"):
    assertEquals(NegotiationDeal.snapshot(catalog, ready, fold(), DealRules(),
      AdviserLimit).acceptors,
      Set.empty[PlayerId])

  test("settlement records disclosures before transfers, in participant order"):
    val terms = NegotiationTerms(
      Vector(NegotiationTransfer(p2, 3, Vector(p1Relic))),
      Vector(NegotiationDisclosure(p2,
        NegotiationDisclosureRef.HeldRelic(p1, p1Relic))))
    val ops = NegotiationDeal.settle(ready,
      fold(said(p1, ProposeTerms(terms)))).toOption.get
    assertEquals(ops, Vector[CoreOperation](
      Peek(p2, p1Relic, Location.PlayArea(p1)),
      Give(Piece.Favor(3), p1, Location.PlayArea(p1), Location.PlayArea(p2)),
      Give(Piece.Card(p1Relic), p1, Location.PlayArea(p1),
        Location.PlayArea(p2))))

  test("settlement is refused when an author can no longer afford their terms"):
    val terms = NegotiationTerms(Vector(NegotiationTransfer(p2, 3, Vector.empty)))
    val broke = gathered.favor(p1, 1).ready
    assertEquals(NegotiationDeal.settle(broke,
      fold(said(p1, ProposeTerms(terms)))), Left(InsufficientFavor(3, 1)))
    val gone = terms.copy(transfers = Vector(NegotiationTransfer(p2, 0,
      Vector(p2Relic))))
    assertEquals(NegotiationDeal.settle(ready,
      fold(said(p1, ProposeTerms(gone)))), Left(OathViolation.NegotiationUnavailable(
      "an offered relic is no longer held by its author")))
