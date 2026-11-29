package distantlands.frontend

import distantlands.protocol.art.ArtCatalog
import distantlands.protocol.projection.GameTracksProjection
import org.scalajs.dom
import MatPlacement.place
import ServerUiSupport._

/** The round wheel the mat prints at the Cradle's foot, with the pieces in
  * play on it: the round marker, the Usurper's token on the limiter's round
  * and, in a game with an Empire, the end die after rounds 5, 6 and 7. The
  * track's words stand in the clear band above it. */
private[frontend] object RoundWheel:
  /** A Stable Regime check the mat prints on the round wheel: after
    * `round`, the end die's `pips` face or better ends the game for the
    * Chancellor, read as `words`. */
  private final case class EndDieTarget(round: Int, pips: Int,
      words: String)

  private val EndDieTargets = Vector(EndDieTarget(5, 6, "6"),
    EndDieTarget(6, 5, "5 or 6"), EndDieTarget(7, 3, "3 or more"))

  /** Each face's pips, from the die's centre, laid out as the mat's. */
  private val EndDiePips: Map[Int, Vector[(Double, Double)]] =
    val d = 5.5
    Map(6 -> Vector((-d, -d), (-d, 0.0), (-d, d), (d, -d), (d, 0.0), (d, d)),
      5 -> Vector((-d, -d), (d, -d), (0.0, 0.0), (-d, d), (d, d)),
      3 -> Vector((-d, -d), (0.0, 0.0), (d, d)))

  /** The purple die the mat prints on the line after the target's round,
    * tilted along that line as the mat tilts it. It is dimmed while
    * `rolls` is false: no roll is made unless the Chancellor or a Citizen
    * is the Oathkeeper. */
  private def endDie(target: EndDieTarget, rolls: Boolean): dom.Element =
    val angle = -90.0 + target.round * 45.0
    val radians = Math.toRadians(angle)
    val (x, y) = (100.0 + 60.0 * Math.cos(radians),
      100.0 + 60.0 * Math.sin(radians))
    val die = svgElement("g")
    die.setAttribute("class",
      if rolls then "end-die printed" else "end-die end-die-idle printed")
    die.setAttribute("data-after-round", target.round.toString)
    die.setAttribute("transform",
      f"translate($x%.2f $y%.2f) rotate(${(angle - 180.0) / 2}%.1f)")
    die.setAttribute("role", "img")
    die.setAttribute("aria-label",
      s"End die after round ${target.round}: ${target.words}")
    val wins = target.pips match
      case 6 => "a 6"
      case 5 => "a 5 or 6"
      case _ => "a 3 or more"
    HoverTip.set(die, s"End of round ${target.round}: if the Chancellor or " +
      s"a Citizen is the Oathkeeper, roll the end die. The Chancellor wins " +
      s"on $wins." + (if rolls then "" else " No roll now: the Oathkeeper " +
        "is not the Chancellor or a Citizen."))
    val face = svgElement("rect")
    face.setAttribute("class", "end-die-face")
    Vector("x" -> "-10", "y" -> "-10", "width" -> "20", "height" -> "20",
      "rx" -> "3").foreach(face.setAttribute)
    die.appendChild(face)
    EndDiePips(target.pips).foreach { (px, py) =>
      val pip = svgElement("circle")
      pip.setAttribute("class", "end-die-pip")
      pip.setAttribute("cx", px.toString)
      pip.setAttribute("cy", py.toString)
      pip.setAttribute("r", "1.9")
      die.appendChild(pip)
    }
    die

  /** One wedge of the round wheel, in the wheel's 200 by 200 units: its
    * outline; its centre, where its number, the round marker and the
    * Usurper's token stand (game art ruling R57); a point in its rim,
    * where the limiter's drawn diamond stands clear of the number; and
    * its middle angle in degrees, clockwise from the right. */
  private[frontend] final case class Segment(path: String,
      centreX: Double, centreY: Double, rimX: Double, rimY: Double,
      middle: Double)

  private[frontend] def segment(round: Int): Segment =
    val center = 100.0; val outer = 88.0; val inner = 49.0
    val start = Math.toRadians(-90.0 + (round - 1) * 45.0 + 2.0)
    val end = Math.toRadians(-90.0 + round * 45.0 - 2.0)
    def point(radius: Double, angle: Double) =
      (center + radius * Math.cos(angle), center + radius * Math.sin(angle))
    val (outerStartX, outerStartY) = point(outer, start)
    val (outerEndX, outerEndY) = point(outer, end)
    val (innerEndX, innerEndY) = point(inner, end)
    val (innerStartX, innerStartY) = point(inner, start)
    val middle = (start + end) / 2.0
    val (rimX, rimY) = point(82.0, middle)
    val (centreX, centreY) = point((outer + inner) / 2, middle)
    def n(value: Double) = f"$value%.2f"
    Segment(s"M ${n(outerStartX)} ${n(outerStartY)} " +
      s"A ${n(outer)} ${n(outer)} 0 0 1 ${n(outerEndX)} ${n(outerEndY)} " +
      s"L ${n(innerEndX)} ${n(innerEndY)} " +
      s"A ${n(inner)} ${n(inner)} 0 0 0 ${n(innerStartX)} ${n(innerStartY)} Z",
      centreX, centreY, rimX, rimY,
      Math.toDegrees(middle))

  /** The wheel for `track`, with its line of words: the whole tracker,
    * placed on the mat. `value` gives the players, for the first player's
    * name, the Empire's end die and whether the Oathkeeper rolls it. */
  def render(value: GameProjection, track: GameTracksProjection)
      : dom.Element =
    val section = element("section", "round-tracker")
    val first = playerReference(value, track.firstPlayerId)
    // The lock is in the tracker's name as well as in its words, which the
    // far zoomed-out map takes out of sight.
    val lock = Option.when(track.usurperLimited)(
      s"Usurper locked until round ${track.limiterRound}")
    val empire = value.players.exists(_.role.toLowerCase == "chancellor")
    // The dice's targets are in the tracker's name too, for the far
    // zoomed-out map that takes the dice out of sight.
    val endDieWords = Option.when(empire)("end die after rounds 5, 6 and 7: " +
      EndDieTargets.map(_.words).mkString(", "))
    section.setAttribute("aria-label", s"Round ${track.round} of 8; " +
      s"Visions Drawn ${track.visionsDrawn}; " +
      lock.fold("")(words => s"$words; ") +
      endDieWords.fold("")(words => s"$words; ") +
      s"first player ${first.textContent}")
    val svg = svgElement("svg").asInstanceOf[dom.svg.SVG]
    svg.setAttribute("viewBox", "0 0 200 200")
    svg.setAttribute("role", "img")
    svg.setAttribute("aria-label",
      s"Eight-segment round tracker, current round ${track.round}")
    (1 to 8).foreach { round =>
      val wedge = segment(round)
      val group = svgElement("g")
      group.setAttribute("data-round", round.toString)
      val path = svgElement("path")
      path.setAttribute("d", wedge.path)
      // The wheel as printed, every segment in one fill (ruling R8); the
      // current round is a wedge of its own laid over its segment.
      path.setAttribute("class", "round-segment printed")
      val label = svgElement("text")
      label.setAttribute("x", wedge.centreX.toString)
      label.setAttribute("y", wedge.centreY.toString)
      label.setAttribute("text-anchor", "middle")
      label.setAttribute("dominant-baseline", "middle")
      // The current round's number stands on the round marker, in Base.
      // The marker covers the number the mat prints, so this one is play
      // and shows over the mat too (R57); the others are printed.
      label.setAttribute("class",
        if round == track.round then "round-number round-number-current"
        else "round-number printed")
      label.textContent = round.toString
      group.appendChild(path)
      // The Usurper's token lies on the limiter's round and fills its
      // wedge (R33, R39): drawn, the wedge's own shape with a diamond in
      // its rim, clear of the number; with art, the token's picture,
      // turned so its point faces the hub. It lies under the current
      // round's border and marker.
      if track.usurperLimited && round == track.limiterRound then
        val marker = svgElement("path")
        marker.setAttribute("d", wedge.path)
        marker.setAttribute("class", "limiter-marker")
        // The lock's words are the whole wedge's (R58): its note shows
        // wherever the pointer is over the round, token or drawn. The
        // group has no name of its own, which nothing would announce
        // inside the wheel's picture (R67): the tracker's name and its
        // line of words carry the lock.
        lock.foreach(words => HoverTip.set(group, words))
        group.appendChild(marker)
        val diamond = svgElement("text")
        diamond.setAttribute("x", wedge.rimX.toString)
        diamond.setAttribute("y", wedge.rimY.toString)
        diamond.setAttribute("text-anchor", "middle")
        diamond.setAttribute("dominant-baseline", "middle")
        diamond.setAttribute("class", "limiter-diamond")
        diamond.textContent = "◆"
        group.appendChild(diamond)
        // The file stands point up: turned by the wedge's angle less a
        // quarter, the point faces the hub.
        ArtLayer.attachMark(group, marker, Some(ArtCatalog.usurperMarker),
          wedge.centreX, wedge.centreY, 54, 55, wedge.middle - 90)
      if round == track.round then
        val current = svgElement("path")
        current.setAttribute("d", wedge.path)
        current.setAttribute("class", "round-current")
        group.appendChild(current)
        // The game's silver round marker, at the centre of the current
        // round's wedge (R40, R57).
        val disc = svgElement("circle")
        disc.setAttribute("cx", wedge.centreX.toString)
        disc.setAttribute("cy", wedge.centreY.toString)
        disc.setAttribute("r", "16")
        disc.setAttribute("class", "round-marker")
        group.appendChild(disc)
      group.appendChild(label)
      svg.appendChild(group)
    }
    // Over every segment, so the current round's wedge never hides one.
    if empire then
      val rolls = value.oathkeeper.flatMap(_.holderPlayerId)
        .flatMap(id => value.players.find(_.playerId == id))
        .exists(holder => RoleText.imperial(holder.role))
      EndDieTargets.foreach(target => svg.appendChild(endDie(target, rolls)))
    section.appendChild(place(svg, MatLayout.roundWheel))
    // The tracker's words, in the clear band the mat leaves over the
    // Cradle's foot.
    val note = place(element("div", "track-note"), MatLayout.trackNote)
    val summary = text("p", "track-summary",
      s"Visions Drawn ${track.visionsDrawn} · First player ")
    summary.appendChild(first)
    note.appendChild(summary)
    // Beside the marker the tracker already draws on that round, rather than
    // in the action panel, which is about this turn rather than the game.
    lock.foreach(words => note.appendChild(text("p", "usurper-notice", words)))
    section.appendChild(note)
    section
