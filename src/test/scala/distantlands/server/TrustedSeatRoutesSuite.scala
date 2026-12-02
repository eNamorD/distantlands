package distantlands.server

import distantlands.gameplay.cards.AncientCitySite
import distantlands.model.{PlayerColor, PlayerId}

import java.net.{CookieManager, CookiePolicy, URI}
import java.net.http.{HttpClient, HttpRequest, HttpResponse => JavaResponse}
import java.nio.file.{Files, Path}
import scala.jdk.CollectionConverters._
import distantlands.application._
import distantlands.application.chronicle.ChronicleEntries
import distantlands.gameplay.chronicle.EvolvedChronicleFixture
import distantlands.gameplay.setup.FirstGameSetupFixture._
import distantlands.gameplay.setup.FirstGameSetupFixture.chronicle
import distantlands.gameplay.setup.SetupProcedure
import distantlands.protocol._
import distantlands.testkit.HttpTestServer
import distantlands.testkit.ChronicleShuffles.reversing
import distantlands.testkit.Table.p2
import distantlands.testkit.Unwrap.{accepted, present}

class TrustedSeatRoutesSuite extends munit.FunSuite:
  /** The server generates game IDs. These tests name the ID each creation
    * receives, like `alpha:one` for the path-encoding tests, by queueing it
    * before the POST; an empty queue falls back to a generated ID. */
  private val nextGameIds = new java.util.concurrent.ConcurrentLinkedQueue[String]()
  private val gameIds: () => String = () =>
    Option(nextGameIds.poll()).getOrElse(TrustedGameProvisioning.generateGameId())

  /** The seat cookie's lifetime: one year, in seconds. */
  private val oneYearSeconds = 365 * 24 * 3600

  /** "trusted", begun with p2 first and parked on p2's Setup pawn
    * placement, behind the gateway; `afterBegin` is the sequence after
    * Begin. It starts from the real Begin command, since the routes serving
    * a game from GameStarted onward are the subject. */
  private final case class TrustedGatewayGame(service: GameApplicationService,
      gateway: GameGateway, afterBegin: Long)

  private def begunTrustedGame(): TrustedGatewayGame =
    val service = new GameApplicationService(catalog,
      new InMemoryEventStreamRepository)
    val begun = accepted(service.handle("trusted", 0L,
      GameCommand.Begin(chronicle, orders.copy(firstPlayer = p2))))
    TrustedGatewayGame(service,
      new GameGateway(service, new GameProjector(catalog)),
      begun.nextSequence)

  private val p2Seat = GameAccess.Seat(p2)
  private val p3Seat = GameAccess.Seat(PlayerId("p3"))

  /** p2's answer to its pawn placement: Ancient City. */
  private def placeP2Pawn(afterBegin: Long): ActorlessCommandRequest =
    val pawnDecision = SetupProcedure.pawnDecisionId(p2)
    val ancientCity = AncientCitySite.id.value
    accepted(GameHttpWire.decodeCommand(
      s"""{"expectedNextSequence":$afterBegin,""" +
        s""""intent":{"type":"resolveWalker",""" +
        s""""decisionId":"$pawnDecision","payload":{"kind":"choose-one",""" +
        s""""optionKind":"site","optionId":"$ancientCity"}}}"""))

  test("the gateway projects only the seat's own view, and names it"):
    val TrustedGatewayGame(service, gateway, _) = begunTrustedGame()
    assertEquals(
      accepted(gateway.load("trusted", p3Seat)).viewerPlayerId, Some("p3"))
    val bare = new GameProjector(catalog).project("trusted",
      present(accepted(service.load("trusted")), "the trusted game"), p2)
    assertEquals(bare.viewerPlayerId, None)
    assertEquals(ujson.read(distantlands.protocol.projection
      .GameProjectionCodec.encode(bare))("viewerPlayerId"), ujson.Null)
    assert(accepted(gateway.load("trusted", p2Seat)).walkerDecision.nonEmpty)
    assert(accepted(gateway.load("trusted", p3Seat)).walkerDecision.isEmpty)

  test("the gateway binds the command actor to the seat"):
    val TrustedGatewayGame(service, gateway, afterBegin) = begunTrustedGame()
    val placed = accepted(
      gateway.submit("trusted", p2Seat, placeP2Pawn(afterBegin)))
    assertEquals(placed.viewerPlayerId, Some("p2"))
    assertEquals(placed.walkerDecision.map(_.decisionId),
      Some("setup.legacy-choice.p2"))
    assertEquals(
      present(accepted(service.load("trusted")), "the trusted game")
        .nextSequence,
      placed.nextSequence)
    // A fresh load after the answer shows p2's next decision to p2 only.
    assertEquals(accepted(gateway.load("trusted", p2Seat))
      .walkerDecision.map(_.decisionId), Some("setup.legacy-choice.p2"))
    assertEquals(accepted(gateway.load("trusted", p3Seat)).walkerDecision,
      None)
    assertEquals(GameHttpWire.decodeCommand("""{"expectedNextSequence":2,"intent":{"type":"resolveWalker","playerId":"p3","decisionId":"setup.pawn-placement.p3","payload":{"kind":"choose-one","optionKind":"site","optionId":"S1"}}}"""),
      Left(HttpInputError("$.intent.playerId",
        "actor identity is bound by the server")))

  test("the seat cookie resolves its own game and seat only, and a stale " +
      "position is refused"):
    val TrustedGatewayGame(_, gateway, afterBegin) = begunTrustedGame()
    val code = SeatCode.generate(new java.security.SecureRandom())
    // Stub of IdentityRepository: the one seat is p2's in "trusted".
    val identities = new distantlands.testkit.IdentityRepositoryStub:
      override def resolveTrustedSeat(digest: SeatCodeDigest) =
        Either.cond(digest == code.digest, TrustedSeat("trusted", "p2"),
          IdentityFailure.TrustedSeatNotFound)
    val seats = new SeatCookieActor(identities,
      scala.concurrent.ExecutionContext.global)
    def resolved(cookie: String, gameId: String, playerId: String = "p2") =
      scala.concurrent.Await.result(seats.at(playerId).resolve(
        akka.http.scaladsl.model.HttpRequest(headers = List(
          akka.http.scaladsl.model.headers.Cookie("distantlands_seat", cookie))),
        gameId), scala.concurrent.duration.Duration(5, "s"))
    assertEquals(resolved(code.raw, "trusted"), Right(p2Seat))
    assertEquals(resolved(code.raw, "other"), Left(AccessRefusal.Forbidden))
    assertEquals(resolved(code.raw, "trusted", "p3"),
      Left(AccessRefusal.Forbidden))
    assertEquals(resolved("not-a-code", "trusted"),
      Left(AccessRefusal.Forbidden))
    assertEquals(resolved(SeatCode.generate(new java.security.SecureRandom())
      .raw, "trusted"), Left(AccessRefusal.Forbidden))
    val command = placeP2Pawn(afterBegin)
    val placed = accepted(gateway.submit("trusted", p2Seat, command))
    assertEquals(gateway.submit("trusted", p2Seat, command),
      Left(GatewayFailure.Application(GameApplicationError.StaleClientPosition(
        afterBegin, placed.nextSequence))))

  private val conversionEntries = ChronicleEntries()

  test("convert answers a Chronicle's JSON with its entry and TTS string"):
    withServer() { (server, _) =>
      val json = conversionEntries.entry(chronicle).json
      val response = send(server, "/chronicles/convert", Some(
        ChronicleConvertRequestCodec.encode(
          ChronicleConvertRequest.FromJson(json))))
      assertEquals(response.statusCode(), 200, response.body())
      val converted = accepted(ChronicleConvertResponseCodec.decode(
        response.body()))
      assertEquals(converted.entry, conversionEntries.entry(chronicle))
      assert(converted.tts.nonEmpty)
    }

  test("convert refuses a Chronicle it cannot read with the reason, and " +
      "a malformed body as malformed"):
    withServer() { (server, _) =>
      val refused = send(server, "/chronicles/convert", Some(
        ChronicleConvertRequestCodec.encode(
          ChronicleConvertRequest.FromTts("nonsense", "Imported"))))
      assertEquals(refused.statusCode(), 422, refused.body())
      assert(refused.body().contains("invalid-chronicle"), refused.body())
      val malformed = send(server, "/chronicles/convert", Some("""{"x":1}"""))
      assertEquals(malformed.statusCode(), 400, malformed.body())
    }

  test("creation refuses a Chronicle game start refuses, with its reason"):
    withServer() { (server, _) =>
      // The crowned winner's sites go back to the atlas: an Empire with
      // no site, which game start refuses (R28).
      val record = EvolvedChronicleFixture.record
      val body = TrustedGameCreateRequestCodec.encode(TrustedGameCreateRequest(
        Vector(BootstrapParticipantRequest("p1", PlayerColor.Red),
          BootstrapParticipantRequest("p2", PlayerColor.Blue)),
        ChronicleRequest.Saved(conversionEntries.entry(record.copy(
          atlasBox = record.world ++ record.atlasBox,
          world = Vector.empty)).json)))
      val response = send(server, "/games", Some(body))
      assertEquals(response.statusCode(), 422, response.body())
      assert(response.body().contains("chronicle-refused"), response.body())
    }

  test("creation returns ordered public links"):
    withServer() { (server, _) =>
      val created = create(server, "game-a")
      assertEquals(created.gameId, "game-a")
      assertEquals(created.seats.map(_.playerId), Vector("p1", "p2"))
      assert(created.seats.forall(_.url.startsWith("http://127.0.0.1:8080/s/")))
    }

  test("a seat link exchanges for an HttpOnly cookie scoped to its seat and " +
      "redirects without the code"):
    withServer() { (server, _) =>
      val code = codeOf(create(server, "game-a"), "p2")
      val entry = send(server, s"/s/$code")
      assertEquals(entry.statusCode(), 303, entry.body())
      assertEquals(entry.headers().firstValue("Location").orElse(""),
        "/games/game-a/seats/p2")
      assert(!entry.body().contains(code))
      assert(!entry.headers().firstValue("Location").orElse("").contains(code))
      val cookie = entry.headers().firstValue("Set-Cookie").orElse("")
      assertCookie(cookie, code, "/games/game-a/seats/p2", secure = false)
    }

  test("the seat's cookie loads its seat page and the private API"):
    withServer() { (server, _) =>
      val code = codeOf(create(server, "game-a"), "p2")
      val canonical = send(server, "/games/game-a/seats/p2",
        cookie = Some(s"distantlands_seat=$code"))
      assertEquals(canonical.statusCode(), 200, canonical.body())
      assert(canonical.body().contains("/assets/main.js"))
      assert(!canonical.body().contains(code))
      val loaded = send(server, "/games/game-a/seats/p2/api",
        cookie = Some(s"distantlands_seat=$code"))
      assertEquals(loaded.statusCode(), 200, loaded.body())
    }

  /** p2's seat code in "game-a", p1's seat code, the sequence p2's seat
    * loaded at, and the command that answers p2's parked pawn placement with
    * the first offered site. */
  private final case class SeatPark(code: String, p1Code: String,
      currentSequence: Long, command: String)

  /** The command that answers the decision parked in `loaded`, the response
    * to a seat's API load, with its first offered site. */
  private def answerFirstOfferedSite(loaded: JavaResponse[String]): String =
    val projection = ujson.read(loaded.body())
    val decision = projection("walkerDecision")
    ujson.write(ujson.Obj(
      "expectedNextSequence" -> projection("nextSequence"),
      "intent" -> ujson.Obj("type" -> "resolveWalker",
        "decisionId" -> decision("decisionId").str,
        "payload" -> ujson.Obj("kind" -> "choose-one", "optionKind" -> "site",
          "optionId" -> decision("query")("options")(0)("id").str))))

  /** Creates "game-a" and loads p2's seat, the first player under
    * `reversing`. */
  private def p2SeatParked(server: HttpTestServer): SeatPark =
    val created = create(server, "game-a")
    val code = codeOf(created, "p2")
    val loaded = send(server, "/games/game-a/seats/p2/api",
      cookie = Some(s"distantlands_seat=$code"))
    assertEquals(loaded.statusCode(), 200, loaded.body())
    val currentSequence = ujson.read(loaded.body())("nextSequence").num.toLong
    SeatPark(code, codeOf(created, "p1"), currentSequence,
      answerFirstOfferedSite(loaded))

  test("a seat's commands refuse a spoofed actor and a stale position, then " +
      "accept the seat's answer"):
    withServer() { (server, _) =>
      val SeatPark(code, _, currentSequence, command) = p2SeatParked(server)
      val api = "/games/game-a/seats/p2/api"
      val spoofed = command.replace("\"type\":\"resolveWalker\"",
        "\"type\":\"resolveWalker\",\"playerId\":\"p1\"")
      assertEquals(send(server, api + "/commands", Some(spoofed),
        Some(s"distantlands_seat=$code")).statusCode(), 400)
      val stale = send(server, api + "/commands", Some(command.replace(
        s""""expectedNextSequence":$currentSequence,""", """"expectedNextSequence":0,""")),
        Some(s"distantlands_seat=$code"))
      assertEquals(stale.statusCode(), 409, stale.body())
      assertEquals(ujson.read(send(server, api,
        cookie = Some(s"distantlands_seat=$code")).body())("nextSequence").num,
        currentSequence.toDouble)
      val answered = send(server, api + "/commands", Some(command),
        Some(s"distantlands_seat=$code"))
      assertEquals(answered.statusCode(), 200, answered.body())
      // p2 is next asked to keep one of the two legacies it drew.
      def legacyChoice(response: JavaResponse[String]) =
        val decision = ujson.read(response.body())("walkerDecision")
        (decision("decisionId").str, decision("query")("options").arr.size)
      assertEquals(legacyChoice(answered), ("setup.legacy-choice.p2", 2))
      val reloaded = send(server, api, cookie = Some(s"distantlands_seat=$code"))
      assertEquals(legacyChoice(reloaded), ("setup.legacy-choice.p2", 2))
    }

  test("the other seat sees no decision, and no seat response leaks the code " +
      "or the plan"):
    withServer() { (server, _) =>
      val SeatPark(code, p1Code, _, command) = p2SeatParked(server)
      val api = "/games/game-a/seats/p2/api"
      val answered = send(server, api + "/commands", Some(command),
        Some(s"distantlands_seat=$code"))
      assertEquals(answered.statusCode(), 200, answered.body())
      val reloaded = send(server, api, cookie = Some(s"distantlands_seat=$code"))
      val other = send(server, "/games/game-a/seats/p1/api",
        cookie = Some(s"distantlands_seat=$p1Code"))
      assertEquals(other.statusCode(), 200)
      assert(ujson.read(other.body())("walkerDecision").isNull)
      Vector(answered.body(), reloaded.body(), other.body()).foreach { body =>
        assert(!body.contains(code))
        assert(!body.contains("denizenOrder"))
        assert(!body.contains("relicOrder"))
      }
    }

  test("the log route pages for the seat's cookie and checks the cursor"):
    withServer() { (server, _) =>
      val code = codeOf(create(server, "log-game"), "p2")
      val cookie = Some(s"distantlands_seat=$code")
      val page = send(server, "/games/log-game/seats/p2/api/log/0", cookie = cookie)
      assertEquals(page.statusCode(), 200, page.body())
      assertEquals(page.headers().firstValue("Cache-Control").orElse(""), "no-store")
      val decoded = accepted(distantlands.protocol.projection.LogPageCodec
        .decode(page.body()))
      assertEquals(decoded.after, 0L)
      assertEquals(send(server, "/games/log-game/seats/p2/api/log/0").statusCode(), 403)
      assertEquals(send(server, "/games/log-game/seats/p2/api/log/-1",
        cookie = cookie).statusCode(), 400)
      assertEquals(send(server,
        s"/games/log-game/seats/p2/api/log/${decoded.nextSequence + 1}",
        cookie = cookie).statusCode(), 400)
      assertEquals(send(server, "/games/log-game/seats/p2/api/log/0?x=1",
        cookie = cookie).statusCode(), 400)
    }

  test("HTTPS public origin sets Secure even when the proxy connection uses HTTP"):
    withServer(Some("https://games.example.test")) { (server, _) =>
      val created = create(server, "tls")
      assert(created.seats.forall(_.url.startsWith("https://games.example.test/s/")))
      val code = codeOf(created, "p1")
      val exchanged = send(server, s"/s/$code")
      assertEquals(exchanged.statusCode(), 303)
      assertCookie(exchanged.headers().firstValue("Set-Cookie").orElse(""), code, "/games/tls/seats/p1", secure = true)
    }

  test("invalid links are generic and seat pages recover absent, malformed, " +
      "wrong-game, wrong-seat and missing-game cookies"):
    withServer() { (server, _) =>
      val created = create(server, "private-game")
      val code = codeOf(created, "p1")
      val invalid = send(server, "/s/malformed-secret")
      val unknown = send(server, "/s/AAAAAAAAAAAAAAAAAAAAAA")
      assertEquals(invalid.statusCode(), 404)
      assertEquals(invalid.body(), unknown.body())
      assert(!invalid.body().contains("malformed-secret"))
      assert(!invalid.body().contains("private-game"))
      assert(invalid.headers().firstValue("Set-Cookie").isEmpty)
      val recovery = send(server, "/games/private-game/seats/p1")
      assertEquals(recovery.statusCode(), 403)
      assert(recovery.body().contains("assigned seat link"))
      val p1Cookie = Some(s"distantlands_seat=$code")
      // The game's bare path names no seat, so even its own seat's cookie
      // is sent to the seat link.
      assertEquals(send(server, "/games/private-game", cookie = p1Cookie).body(),
        recovery.body())
      Vector(
        "/games/another-game/seats/p1" -> Vector(None,
          Some("distantlands_seat=broken"), p1Cookie),
        "/games/private-game/seats/p2" -> Vector(p1Cookie)
      ).foreach { (seatPath, cookies) =>
        cookies.foreach { cookie =>
          val response = send(server, seatPath, cookie = cookie)
          assertEquals(response.statusCode(), 403)
          assertEquals(response.body(), recovery.body())
          assert(!response.body().contains(code))
          assertEquals(send(server, seatPath + "/api",
            cookie = cookie).statusCode(), 403)
        }
      }
    }

  /** "origin-game", created from the configured HTTPS origin, with p2's
    * seat cookie and a beginRest command expecting sequence 0. The game is
    * at 2 (GameStarted and WalkerParked), so the command is stale. */
  private final case class OriginGame(code: String, cookie: Option[String],
      command: String)

  private def originGame(server: HttpTestServer): OriginGame =
    val created = send(server, "/games", Some(creationBody("origin-game")),
      origin = Some("https://games.example.test"))
    assertEquals(created.statusCode(), 201, created.body())
    val code = codeOf(
      accepted(TrustedGameCreateResponseCodec.decode(created.body())), "p2")
    OriginGame(code, Some(s"distantlands_seat=$code"),
      """{"expectedNextSequence":0,"intent":{"type":"undo"}}""")

  test("trusted endpoints reject queries and cross-origin mutations"):
    withServer(Some("https://games.example.test")) { (server, _) =>
      Vector("https://evil.example.test", "null", "https://games.example.test.evil", "http://games.example.test").foreach { origin =>
        assertEquals(send(server, "/games", Some(requestBody),
          origin = Some(origin)).statusCode(), 403)
      }
      val OriginGame(code, cookie, command) = originGame(server)
      Vector("/games", s"/s/$code", "/games/origin-game/seats/p2", "/games/origin-game/seats/p2/api",
        "/games/origin-game/seats/p2/api/commands").foreach { path =>
        val payload =
          if path == "/games" then Some(requestBody)
          else if path.endsWith("commands") then Some(command)
          else None
        val result = send(server, path + "?playerId=p1", payload, cookie)
        assertEquals(result.statusCode(), 400, result.body())
        assert(!result.body().contains(code))
      }
      assertEquals(send(server, "/games/origin-game/seats/p2/api/commands",
        Some(command), cookie,
        Some("https://evil.example.test")).statusCode(), 403)
    }

  test("stale commands are refused with 409 under the configured Origin or " +
      "none"):
    withServer(Some("https://games.example.test")) { (server, _) =>
      val OriginGame(_, cookie, command) = originGame(server)
      assertEquals(send(server, "/games/origin-game/seats/p2/api/commands",
        Some(command), cookie,
        Some("https://games.example.test")).statusCode(), 409)
      assertEquals(send(server, "/games/origin-game/seats/p2/api/commands",
        Some(command), cookie).statusCode(), 409)
    }

  test("colon game IDs use the same encoded cookie redirect and API paths"):
    withServer() { (server, _) =>
      val created = create(server, "alpha:one")
      val entry = send(server, URI.create(seatLink(created, "p2")).getPath)
      assertEquals(entry.statusCode(), 303)
      assertEquals(entry.headers().firstValue("Location").orElse(""),
        "/games/alpha%3Aone/seats/p2")
      val cookie = entry.headers().firstValue("Set-Cookie").orElse("")
      assert(cookie.contains("Path=/games/alpha%3Aone/seats/p2;"), cookie)
      val credential = cookie.takeWhile(_ != ';')
      assertEquals(send(server, "/games/alpha%3Aone/seats/p2",
        cookie = Some(credential)).statusCode(), 200)
      val loaded = send(server, "/games/alpha%3Aone/seats/p2/api",
        cookie = Some(credential))
      assertEquals(loaded.statusCode(), 200, loaded.body())
      assertEquals(ujson.read(loaded.body())("gameId").str, "alpha:one")
      assertEquals(ujson.read(loaded.body())("viewerPlayerId").str, "p2")
    }

  test("a trailing seat slash redirects to the same encoded seat page"):
    withServer() { (server, _) =>
      Vector("alpha", "alpha:one").foreach { game =>
        val created = create(server, game)
        val entry = send(server, URI.create(seatLink(created, "p1")).getPath)
        val cookie = entry.headers().firstValue("Set-Cookie").orElse("").takeWhile(_ != ';')
        val path = (if game == "alpha" then "/games/alpha"
          else "/games/alpha%3Aone") + "/seats/p1"
        val redirected = send(server, path + "/", cookie = Some(cookie))
        assertEquals(redirected.statusCode(), 303, redirected.body())
        assertEquals(redirected.headers().firstValue("Location").orElse(""), path)
        assertEquals(send(server, path, cookie = Some(cookie)).statusCode(),
          200)
      }
    }

  /** A GET from a browser-like client on `server`: one that stores the
    * cookies it is set and sends each back on the paths it is scoped to. */
  private final class CookieKeepingBrowser(server: HttpTestServer):
    private val cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL)
    private val client = HttpClient.newBuilder().cookieHandler(cookies).build()
    def get(path: String): JavaResponse[String] = client.send(
      HttpRequest.newBuilder(URI.create(server.base + path)).GET().build(),
      JavaResponse.BodyHandlers.ofString())
    def cookiePaths: Set[String] =
      cookies.getCookieStore.getCookies.asScala.map(_.getPath).toSet

  test("same-name cookies for two game paths coexist and restore each seat"):
    withServer() { (server, _) =>
      val browser = new CookieKeepingBrowser(server)
      Vector("one", "two").foreach { game =>
        val created = create(server, game)
        val path = URI.create(seatLink(created, "p2")).getPath
        assertEquals(browser.get(path).statusCode(), 303)
      }
      assertEquals(browser.cookiePaths,
        Set("/games/one/seats/p2", "/games/two/seats/p2"))
      Vector("one", "two").foreach { game =>
        assertEquals(browser.get(s"/games/$game/seats/p2").statusCode(), 200)
        val loaded = browser.get(s"/games/$game/seats/p2/api")
        assertEquals(loaded.statusCode(), 200, loaded.body())
        assertEquals(ujson.read(loaded.body())("gameId").str, game)
      }
    }

  test("one browser holds two seats of the same game, each on its own page"):
    withServer() { (server, _) =>
      val browser = new CookieKeepingBrowser(server)
      val created = create(server, "shared")
      Vector("p1", "p2").foreach { player =>
        assertEquals(browser.get(URI.create(seatLink(created, player)).getPath)
          .statusCode(), 303)
      }
      assertEquals(browser.cookiePaths,
        Set("/games/shared/seats/p1", "/games/shared/seats/p2"))
      Vector("p1", "p2").foreach { player =>
        assertEquals(browser.get(s"/games/shared/seats/$player").statusCode(),
          200)
        val loaded = browser.get(s"/games/shared/seats/$player/api")
        assertEquals(loaded.statusCode(), 200, loaded.body())
        assertEquals(ujson.read(loaded.body())("viewerPlayerId").str, player)
      }
    }

  test("seat links and cookies restore private seats after the runtime reopens"):
    val database = Files.createTempDirectory("trusted-seat-restart-").resolve("database")
    var current = openTrustedServer(database)
    try
      val created = create(current.server, "restart-game")
      val firstCode = codeOf(created, "p1")
      val secondCode = codeOf(created, "p2")
      val secondEntry = send(current.server, s"/s/$secondCode")
      assertEquals(secondEntry.statusCode(), 303)
      val retainedCookie = secondEntry.headers().firstValue("Set-Cookie").orElse("")
        .takeWhile(_ != ';')
      assertEquals(retainedCookie, s"distantlands_seat=$secondCode")
      val beforeRestart = send(current.server, "/games/restart-game/seats/p2/api",
        cookie = Some(retainedCookie))
      assertEquals(beforeRestart.statusCode(), 200, beforeRestart.body())
      assertEquals(ujson.read(beforeRestart.body())("viewerPlayerId").str, "p2")

      current.close()
      current = openTrustedServer(database)

      val originalLink = send(current.server, s"/s/$secondCode")
      assertEquals(originalLink.statusCode(), 303)
      assertEquals(originalLink.headers().firstValue("Location").orElse(""),
        "/games/restart-game/seats/p2")
      val reenteredCookie = originalLink.headers().firstValue("Set-Cookie").orElse("")
        .takeWhile(_ != ';')
      val api = "/games/restart-game/seats/p2/api"
      val restored = send(current.server, api, cookie = Some(retainedCookie))
      assertEquals(restored.statusCode(), 200, restored.body())
      assertEquals(ujson.read(restored.body())("viewerPlayerId").str, "p2")
      val reentered = send(current.server, api, cookie = Some(reenteredCookie))
      assertEquals(reentered.statusCode(), 200, reentered.body())
      assertEquals(ujson.read(reentered.body())("viewerPlayerId").str, "p2")

      val otherCookie = s"distantlands_seat=$firstCode"
      val otherApi = "/games/restart-game/seats/p1/api"
      val otherSeat = send(current.server, otherApi, cookie = Some(otherCookie))
      assertEquals(otherSeat.statusCode(), 200, otherSeat.body())
      assertEquals(ujson.read(otherSeat.body())("viewerPlayerId").str, "p1")
      assert(ujson.read(otherSeat.body())("walkerDecision").isNull)
      val currentSequence = ujson.read(restored.body())("nextSequence").num.toLong
      val command = answerFirstOfferedSite(restored)
      // 403: p1's cookie does not open p2's seat path.
      assertEquals(send(current.server, api + "/commands", Some(command),
        Some(otherCookie)).statusCode(), 403)
      // 422: p1 does not own the parked pawn decision.
      assertEquals(send(current.server, otherApi + "/commands", Some(command),
        Some(otherCookie)).statusCode(), 422)
      assertEquals(ujson.read(send(current.server, api,
        cookie = Some(retainedCookie)).body())("nextSequence").num,
        currentSequence.toDouble)
      assertEquals(send(current.server, api + "/commands", Some(command),
        Some(retainedCookie)).statusCode(), 200)
    finally current.close()

  test("storage failures never expose seat credentials in responses or log events"):
    withServer() { (server, runtime) =>
      val code = codeOf(create(server, "failure"), "p1")
      // The seat routes and the shared API routes log under this package.
      val logger = org.slf4j.LoggerFactory.getLogger("distantlands.server")
        .asInstanceOf[ch.qos.logback.classic.Logger]
      val captured = new ch.qos.logback.core.read.ListAppender[ch.qos.logback.classic.spi.ILoggingEvent]
      captured.start(); logger.addAppender(captured)
      try
        runtime.close()
        Vector(s"/s/$code", "/games/failure/seats/p1",
            "/games/failure/seats/p1/api").foreach { path =>
          val failed = send(server, path, cookie = Some(s"distantlands_seat=$code"))
          assertEquals(failed.statusCode(), 500)
          assert(!failed.body().contains(code))
          assert(!failed.body().toLowerCase.contains("closed"))
        }
        assertEquals(captured.list.size(), 3)
        captured.list.asScala.foreach { event =>
          assert(!event.getFormattedMessage.contains(code))
          assertEquals(event.getThrowableProxy, null)
          assert(!Option(event.getArgumentArray).toVector.flatMap(_.toVector).mkString.contains(code))
        }
      finally { logger.detachAppender(captured); captured.stop() }
    }

  private def assertCookie(raw: String, code: String, path: String, secure: Boolean): Unit =
    val attributes = raw.split(";\\s*").toSet
    val expected = Set(s"distantlands_seat=$code", s"Path=$path", "HttpOnly",
      "SameSite=Lax",
      s"Max-Age=$oneYearSeconds")
    assertEquals(attributes, if secure then expected + "Secure" else expected)

  /** A two-seat create request, p1 Red and p2 Blue. */
  private val requestBody: String =
    TrustedGameCreateRequestCodec.encode(TrustedGameCreateRequest(Vector(BootstrapParticipantRequest("p1", PlayerColor.Red),
      BootstrapParticipantRequest("p2", PlayerColor.Blue)),
      ChronicleRequest.New("Route Chronicle")))

  /** `requestBody`, with `gameId` queued as the ID its creation receives. */
  private def creationBody(gameId: String): String =
    nextGameIds.add(gameId)
    requestBody

  private def create(server: HttpTestServer,
    gameId: String): TrustedGameCreateResponse =
    val response = send(server, "/games", Some(creationBody(gameId)))
    assertEquals(response.statusCode(), 201, response.body())
    accepted(TrustedGameCreateResponseCodec.decode(response.body()))

  /** `player`'s public seat link in `created`. */
  private def seatLink(created: TrustedGameCreateResponse,
    player: String): String =
    present(created.seats.find(_.playerId == player), s"$player's seat").url

  /** The raw seat code in `player`'s link. */
  private def codeOf(created: TrustedGameCreateResponse,
    player: String): String =
    URI.create(seatLink(created, player)).getPath.stripPrefix("/s/")

  /** A GET, or a POST of `body`, with an optional seat cookie and Origin; no
    * CSRF token, which the seat routes do not use. */
  private def send(server: HttpTestServer, path: String,
    body: Option[String] = None,
      cookie: Option[String] = None, origin: Option[String] = None): JavaResponse[String] =
    body.fold(server.get(path, cookie = cookie))(value =>
      server.post(path, value, origin = origin, csrf = None, cookie = cookie))

  /** A started trusted-alpha server and the runtime behind it; `close` stops
    * both. */
  private final case class TrustedServer(server: HttpTestServer,
      runtime: ServerRuntime):
    def close(): Unit =
      try server.close()
      finally runtime.close()

  /** The production routes over a runtime opened on `database`, trusted-alpha
    * and configured for 127.0.0.1:8080 with `publicOrigin` as the public base
    * URL. The server binds a free port, so 8080 shows only in origins and
    * seat links. */
  private def openTrustedServer(database: Path,
      publicOrigin: Option[String] = None): TrustedServer =
    // Generated games shuffle seating and make the first seat the first
    // player; reversing the two requested seats makes p2 first.
    val runtime = accepted(ServerRuntime.open(database, reversing, gameIds))
    val config = ServerConfig("127.0.0.1", 8080, publicOrigin.map(URI.create),
      database, ServerMode.TrustedAlpha, "test")
    try
      TrustedServer(HttpTestServer.start("trusted-seat-route-test")(blocking =>
        ServerRoutes.route(runtime, blocking, config,
          ServerReadiness.starting("test"))), runtime)
    catch
      case error: Throwable =>
        runtime.close()
        throw error

  private def withServer(publicOrigin: Option[String] = None)(
      body: (HttpTestServer, ServerRuntime) => Unit): Unit =
    val trusted = openTrustedServer(
      Files.createTempDirectory("trusted-seat-routes-").resolve("database"),
      publicOrigin)
    try body(trusted.server, trusted.runtime)
    finally trusted.close()
