package distantlands.frontend

import distantlands.protocol.reference.ReferenceAid
import org.scalajs.dom

/** The player aid's preference, its slot and its `?` (player aid design,
  * "The Player aid setting" and "The `?` buttons"). Runs under jsdom. */
class PlayerAidSuite extends munit.FunSuite:
  override def afterEach(context: AfterEach): Unit = PlayerAid.reset()

  test("the aid is on by default, with no store or an empty one"):
    assert(PlayerAid.enabled)
    PlayerAid.start(None)
    assert(PlayerAid.enabled)
    PlayerAid.start(Some(new MemoryChronicleStorage()))
    assert(PlayerAid.enabled)

  test("a stored off turns it off; anything else leaves it on"):
    PlayerAid.start(Some(new MemoryChronicleStorage(
      Map(PlayerAid.PreferenceKey -> "off"))))
    assert(!PlayerAid.enabled)
    PlayerAid.start(Some(new MemoryChronicleStorage(
      Map(PlayerAid.PreferenceKey -> "maybe"))))
    assert(PlayerAid.enabled)

  test("flipping it saves the preference and tells the listener"):
    val store = new MemoryChronicleStorage()
    PlayerAid.start(Some(store))
    var told = 0
    PlayerAid.onChange(() => told += 1)
    PlayerAid.setEnabled(false)
    assertEquals(store.read(PlayerAid.PreferenceKey), Some("off"))
    assert(!PlayerAid.enabled)
    PlayerAid.setEnabled(true)
    assertEquals(store.read(PlayerAid.PreferenceKey), Some("on"))
    assertEquals(told, 2)

  test("a ? is named, carries its note as markup, and opens its anchor " +
      "without reaching what holds it"):
    var opened = Vector.empty[(String, dom.html.Element)]
    PlayerAid.onOpen((anchor, origin) => opened :+= (anchor, origin))
    val holder = dom.document.createElement("div")
    var bubbled = false
    holder.addEventListener("click", (_: dom.Event) => bubbled = true)
    val aidButton = PlayerAid.button("Rules for Recover",
      ReferenceAid.actions("recover"))
    holder.appendChild(aidButton)
    dom.document.body.appendChild(holder)
    try
      assertEquals(aidButton.textContent, "?")
      assertEquals(aidButton.getAttribute("aria-label"), "Rules for Recover")
      assert(aidButton.classList.contains("aid-button"))
      assertEquals(aidButton.getAttribute(HoverTip.Attribute),
        ReferenceAid.actions("recover").text)
      assert(aidButton.hasAttribute(HoverTip.MarkupAttribute))
      assert(!aidButton.disabled)
      aidButton.click()
      assertEquals(opened, Vector(("recover", aidButton)))
      assert(!bubbled)
    finally holder.remove()

  test("with nothing registered a ? does nothing"):
    PlayerAid.clear()
    PlayerAid.button("Rules for Search", ReferenceAid.actions("search"))
      .click()
