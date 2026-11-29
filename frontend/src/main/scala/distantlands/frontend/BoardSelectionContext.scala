package distantlands.frontend

/** The game, seat and position a draft was staged at; a draft is dropped when
  * a snapshot arrives for any other. */
private[frontend] final case class BoardSelectionContext(
    gameId: String, playerId: String, sequence: Long)

/** A draft of the answer to one parked question: the decision and the query
  * it was opened on, in the context it was staged at. */
private[frontend] trait ParkedDraft:
  def context: BoardSelectionContext
  def decisionId: String
  def query: DecisionQueryState

  /** Whether the draft answers `query` of decision `decisionId` in
    * `context`; a new position, decision or option set is a different
    * question, and the draft is dropped. */
  def asks(context: BoardSelectionContext, decisionId: String,
      query: DecisionQueryState): Boolean =
    this.context == context && this.decisionId == decisionId &&
      this.query == query
