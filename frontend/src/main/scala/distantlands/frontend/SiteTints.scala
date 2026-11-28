package distantlands.frontend

/** Each site's tint for its drawn face (game art ruling R82): the hue of
  * the card's own colouring, averaged over its image and saturated so the
  * drawn sites part from each other. Over art the image covers it. */
object SiteTints:
  private val tints: Map[String, String] = Map(
    "Ancient City" -> "#c98d35",
    "Broken Peaks" -> "#92bd41",
    "Buried Giant" -> "#a4ba44",
    "Deep Woods" -> "#b99a45",
    "Desolate Shore" -> "#876896",
    "Dunes" -> "#dfdc1f",
    "Fair Isle" -> "#b8a546",
    "Golden Valley" -> "#dfc91f",
    "Great Slum" -> "#df711f",
    "Green Shore" -> "#68967f",
    "Headwaters" -> "#d5c529",
    "Hidden Place" -> "#dfce1f",
    "Mines" -> "#ab5853",
    "Narrow Pass" -> "#de7120",
    "Painted Towers" -> "#dfb11f",
    "Riverbank" -> "#ad9c51",
    "Rocky Coast" -> "#a29e5c",
    "Salt Flats" -> "#dd7f21",
    "Shrouded Woods" -> "#9b5ba3",
    "Solitary Pillar" -> "#c7ae37",
    "Standing Stones" -> "#b2df1f",
    "Steppe" -> "#dfaf1f",
    "Sunken Isles" -> "#1f7edf",
    "Tidal Marshes" -> "#7c936b")

  /** The tint of the site named `label`, if the catalog knows it. */
  def of(label: String): Option[String] = tints.get(label)
