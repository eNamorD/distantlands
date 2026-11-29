package distantlands.frontend

import distantlands.protocol.art.{ArtCatalog, ArtKey}
import org.scalajs.dom

/** Renders catalog `rulesText` markup instead of printing it.
  *
  * `PrintsPowers.rulesText` joins a card's powers with a blank line before the
  * projection is built, so splitting on that boundary is what recovers the
  * per-power blocks. Six cards in the catalog have more than one power.
  */
private[frontend] object RulesTextRenderer:
  private val Token = """\[([a-z0-9-]+)\]""".r
  // Lookbehind needs ES2018, which this build's JS target does not enable, so
  // the left word-boundary check for `_italic_` is done by hand below instead
  // of `(?<![A-Za-z0-9_])`.
  private val Emphasis = """\*\*(.+?)\*\*|_(.+?)_(?![A-Za-z0-9_])""".r

  private def isWordChar(value: Char): Boolean = value.isLetterOrDigit || value == '_'

  /** A token as a card prints it: the sprite's glyph, holding the
    * printed symbol when the host's art has one. */
  def glyph(token: String): dom.Element =
    drawn(token, ArtCatalog.symbol(token))

  /** A token as it lies in play (implementation ruling R23): the same
    * glyph, holding the token's own picture when it has one and its
    * printed symbol otherwise. */
  def piece(token: String): dom.Element =
    drawn(token, ArtCatalog.token(token).orElse(ArtCatalog.symbol(token)))

  /** A force's warband: the warband glyph, holding the piece of the
    * force's colour (implementation ruling R26). */
  def warband(force: String): dom.Element =
    drawn("warband", ArtCatalog.warband(force))

  private def drawn(token: String, art: Option[ArtKey]): dom.Element =
    val node = ServerUiSupport.svgElement("svg")
    node.setAttribute("class", s"token-glyph token-$token")
    node.setAttribute("role", "img")
    node.setAttribute("aria-label", TokenSprite.label(token))
    val use = ServerUiSupport.svgElement("use")
    use.setAttribute("href", s"#token-$token")
    node.appendChild(use)
    ArtLayer.attachGlyph(node, art)
    node

  /** A short line that may hold tokens, such as a cost badge ("1 Supply · 1
    * [favor]"), appended to `into` with each token drawn as its glyph.
    * Kept apart from `tokenise`: `inline` is a soft keyword, so the file's
    * own calls cannot start a statement with it. */
  def inline(value: String, into: dom.Element): Unit = tokenise(value, into)

  /** The same line in words, each token named ("1 Supply · 1 favor"), for a
    * reader who cannot see the glyphs. */
  def spoken(value: String): String = Token.replaceAllIn(value, found =>
    scala.util.matching.Regex.quoteReplacement(
      if TokenSprite.isToken(found.group(1)) then
        TokenSprite.label(found.group(1))
      else found.matched))

  def powers(rulesText: String): Vector[dom.Element] =
    rulesText.split("\n\\s*\n").toVector.map(_.trim).filter(_.nonEmpty)
      .map(power)

  /** One power's text as a paragraph. */
  def power(text: String): dom.Element =
    val node = ServerUiSupport.element("p", "rules-power")
    rich(text, node)
    node

  /** A cost badge ("1+ Supply or 1 [favor]"): its tokens drawn as glyphs,
    * and each " or " between two ways to pay set apart as its own word, so
    * the ways read as a choice rather than one sum. */
  def cost(value: String, into: dom.Element): Unit =
    value.split(" or ", -1).toVector.zipWithIndex.foreach { (way, index) =>
      if index > 0 then
        into.appendChild(dom.document.createTextNode(" "))
        into.appendChild(ServerUiSupport.text("span", "cost-or", "or"))
        into.appendChild(dom.document.createTextNode(" "))
      tokenise(way, into)
    }

  /** A line of card markup (`**bold**`, `_italic_`, `[token]`) appended to
    * `into`, for a place that is not a paragraph, such as a table cell.
    * `**bold**` and `_italic_` wrap runs that may themselves hold tokens. */
  def rich(value: String, into: dom.Element): Unit =
    var cursor = 0
    Emphasis.findAllMatchIn(value).foreach { found =>
      val isBold = found.group(1) != null
      val validBoundary = isBold || found.start == 0 ||
        !isWordChar(value.charAt(found.start - 1))
      if validBoundary then
        tokenise(value.substring(cursor, found.start), into)
        val inner = if isBold then found.group(1) else found.group(2)
        val wrapper = ServerUiSupport.element(if isBold then "strong" else "em", "")
        tokenise(inner, wrapper)
        into.appendChild(wrapper)
        cursor = found.end
    }
    tokenise(value.substring(cursor), into)

  /** A bracketed word that is not one of the seventeen stays literal text --
    * silently dropping it would hide a catalog typo instead of showing it.
    */
  private def tokenise(value: String, into: dom.Element): Unit =
    var cursor = 0
    Token.findAllMatchIn(value).foreach { found =>
      if TokenSprite.isToken(found.group(1)) then
        append(value.substring(cursor, found.start), into)
        into.appendChild(glyph(found.group(1)))
        cursor = found.end
    }
    append(value.substring(cursor), into)

  private def append(value: String, into: dom.Element): Unit =
    if value.nonEmpty then into.appendChild(dom.document.createTextNode(value))
