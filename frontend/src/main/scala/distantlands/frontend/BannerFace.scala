package distantlands.frontend

import distantlands.protocol.art.ArtCatalog
import org.scalajs.dom
import ServerUiSupport._
import CardInspection.Request

/** A banner drawn as its component: a square face, as the printed banner
  * is, with its side across the top, its name in the middle and what it
  * holds below. It is a card face, so it takes the card's option marks and
  * the map's compact name: the whole title at rest, the short name or its
  * initials once the map is too small for it.
  *
  * The projection carries a banner's key, side, holder and count but no
  * text, so the rules each side prints are kept here.
  */
private[frontend] object BannerFace:

  /** "Banner of the People's Favor". */
  def title(banner: BannerState): String =
    s"Banner of the ${bannerLabel(banner.key)}"

  /** The side as printed across its top: "grand-council" reads Grand
    * Council. */
  def side(face: String): String =
    face.split('-').filter(_.nonEmpty).map(_.capitalize).mkString(" ")

  /** What a banner holds: The People's Favor holds favor, and Darkest Secret
    * holds secrets. */
  def holds(banner: BannerState): String = banner.key match
    case "darkest-secret" =>
      if banner.resources == 1 then "1 secret" else s"${banner.resources} secrets"
    case _ => s"${banner.resources} favor"

  /** The text each side prints, as the components read. */
  def rules(face: String): Vector[String] = face match
    case "mob" => Vector(
      "When playing a card to a site, you may discard a denizen there first.",
      "**Action:** Place [favor] on the banner.")
    case "grand-council" => Vector(
      "When playing a card, you may play it to any Imperial site on the " +
        "map, and you may discard a denizen from that site first.",
      "**Action:** Place [favor] on the banner.")
    case "wandering-flame" => Vector(
      "**Action:** Place your pawn at a site with [secret] on it. " +
        "_You may do this multiple times per turn._",
      "**Action:** Place [secret] on the banner or on your site.")
    case "festival" => Vector(
      "**Rest:** You must place the festival marker over the cards at your " +
        "site. _Enemies cannot place resources on these cards or use their " +
        "powers, unless they're persistent powers._",
      "**Action:** Place [secret] on the banner.")
    case _ => Vector.empty

  private def token(banner: BannerState): String = banner.key match
    case "darkest-secret" => "secret"
    case _ => "favor"

  /** The site the festival marker lies at, by its label: `None` while it
    * lies beside the map, before the holder's first Rest or after a ribbon
    * removed it. */
  def festivalSite(value: GameProjection): Option[String] =
    value.world.flatMap(_.sites).find(_.festival).map(_.label)

  /** The banner's rules in the inspector. The Festival face adds a copy of
    * the festival marker and `festivalAt`, where it lies. Below them, the
    * viewer's consent preferences for the power the banner prints, when
    * they rule it (ruling 16): the Festival's holder. */
  private def inspect(banner: BannerState, festivalAt: Option[String],
      links: SitePowerLinks): Option[(String, dom.html.Element => Unit)] =
    val lines = rules(banner.face)
    val heading = s"${title(banner)} · ${side(banner.face)}"
    val grid = links.bannerGrid(banner.key)
    Option.when(lines.nonEmpty)(title(banner) -> (origin =>
      if banner.face == "festival" then
        CardInspection.open(Request.Festival(heading, lines, festivalAt, grid, origin,
          Some(banner)))
      else grid.fold(CardInspection.open(Request.Text(heading, lines, origin,
          banner = Some(banner))))(
        ruled => CardInspection.open(Request.Power(heading, lines, Some(ruled),
          origin, Some(banner))))))

  /** The face; `festivalAt` is [[festivalSite]], which only the Festival
    * face reads. `links` finds the viewer's consent grid for it. */
  def render(banner: BannerState, festivalAt: Option[String],
      links: SitePowerLinks = SitePowerLinks.none): dom.html.Button =
    val node = drawn(banner, "button").asInstanceOf[dom.html.Button]
    node.`type` = "button"
    HoverTip.set(node, title(banner))
    inspect(banner, festivalAt, links).foreach((_, open) =>
      node.onclick = _ => open(node))
    node

  /** The banner as a picture, for its own overlay: the same face, which
    * nothing presses and no keyboard stops on (game art ruling R43). */
  def picture(banner: BannerState): dom.html.Element =
    val node = drawn(banner, "span")
    node.setAttribute("role", "img")
    node

  /** The face's box and what it shows, in an element of `tag`. */
  private def drawn(banner: BannerState, tag: String): dom.html.Element =
    val name = bannerLabel(banner.key)
    val node = dom.document.createElement(tag).asInstanceOf[dom.html.Element]
    node.className =
      s"card-face card-face-relic banner-face banner-${banner.key}"
    // The compact face fits the short name, since the prefix is hidden there.
    node.style.setProperty("--name-em",
      (math.round(CardFace.nameWidthEm(name) * 100) / 100.0).toString)
    node.setAttribute("aria-label",
      s"${title(banner)}, ${side(banner.face)}, ${holds(banner)}")
    node.appendChild(text("span", "banner-side printed", side(banner.face)))
    val header = element("span", "card-header printed")
    val full = element("span", "card-name")
    full.appendChild(text("span", "banner-name-prefix", "Banner of the "))
    full.appendChild(dom.document.createTextNode(name))
    header.appendChild(full)
    val short = text("span", "card-name-short", CardFace.initials(name))
    short.setAttribute("aria-hidden", "true")
    header.appendChild(short)
    node.appendChild(header)
    val tokens = element("span", "card-tokens")
    tokens.appendChild(RulesTextRenderer.piece(token(banner)))
    tokens.appendChild(text("span", "card-token-count",
      banner.resources.toString))
    node.appendChild(tokens)
    ArtLayer.attach(node, ArtCatalog.banner(banner.face))
    node

  /** The face, marked when it is an option: then the face picks it and an
    * inspect button beside it reads its rules. */
  def place(banner: BannerState, options: BoardOptions,
      festivalAt: Option[String],
      links: SitePowerLinks = SitePowerLinks.none): dom.Element =
    options.control(render(banner, festivalAt, links),
      Vector(BoardOptionViews.key("banner", banner.key)),
      inspect(banner, festivalAt, links))
