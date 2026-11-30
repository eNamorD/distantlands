package distantlands.persistence

import java.nio.file.Path

import distantlands.application._

/** Explicit standalone owner used by focused journal tests. */
final class OwnedHsqldbEventStreamRepository private (
    val owner: HsqldbDatabaseOwner
) extends EventStreamRepository with AutoCloseable:
  private val adapter = owner.eventStreams
  override def load(gameId: String) = adapter.load(gameId)
  override def append(gameId: String, expected: ExpectedStream,
      records: Vector[String]) = adapter.append(gameId, expected, records)
  def initializeSchema() = owner.initializeSchema()
  def schemaVersion = owner.schemaVersion
  override def close(): Unit = owner.close()

object OwnedHsqldbEventStreamRepository:
  def open(path: Path): Either[RepositoryFailure, OwnedHsqldbEventStreamRepository] =
    HsqldbDatabaseOwner.open(path).map(new OwnedHsqldbEventStreamRepository(_))

/** Explicit standalone owner used by focused identity tests. */
final class OwnedHsqldbIdentityRepository private (
    val owner: HsqldbDatabaseOwner
) extends IdentityRepository with AutoCloseable:
  private val adapter = owner.identities
  override def createUser(id: UserId, name: String, now: Long) =
    adapter.createUser(id, name, now)
  override def linkExternalIdentity(identity: ExternalIdentity, userId: UserId) =
    adapter.linkExternalIdentity(identity, userId)
  override def findUser(identity: ExternalIdentity) = adapter.findUser(identity)
  override def createGame(gameId: String, ownerId: UserId, now: Long) =
    adapter.createGame(gameId, ownerId, now)
  override def addMembership(membership: GameMembership, now: Long) =
    adapter.addMembership(membership, now)
  override def findMembership(gameId: String, userId: UserId) =
    adapter.findMembership(gameId, userId)
  override def listMemberships(gameId: String) =
    adapter.listMemberships(gameId)
  override def createSession(session: StoredSession) =
    adapter.createSession(session)
  override def resolveSession(digest: SessionTokenDigest, now: Long) =
    adapter.resolveSession(digest, now)
  override def revokeSession(digest: SessionTokenDigest, now: Long) =
    adapter.revokeSession(digest, now)
  override def touchSession(digest: SessionTokenDigest, seen: Long, idle: Long) =
    adapter.touchSession(digest, seen, idle)
  override def resolveTrustedSeat(digest: SeatCodeDigest) =
    adapter.resolveTrustedSeat(digest)
  private[persistence] def createGameWithBeforeOwnerMembership(
      gameId: String,
      ownerId: UserId,
      now: Long
  )(before: java.sql.Connection => Either[IdentityFailure, Unit]) =
    adapter.createGameWithBeforeOwnerMembership(gameId, ownerId, now)(before)
  private[persistence] def sessionColumnNames = adapter.sessionColumnNames
  private[persistence] def trustedSeatColumnNames = adapter.trustedSeatColumnNames
  def initializeSchema(): Either[IdentityFailure, Unit] =
    owner.initializeSchema().left.map(failure =>
      IdentityFailure.StorageFailure(failure.toString))
  def schemaVersion: Either[IdentityFailure, Int] =
    owner.schemaVersion.left.map(failure =>
      IdentityFailure.StorageFailure(failure.toString))
  override def close(): Unit = owner.close()

object OwnedHsqldbIdentityRepository:
  def open(path: Path): Either[IdentityFailure, OwnedHsqldbIdentityRepository] =
    HsqldbDatabaseOwner.open(path)
      .left.map(failure => IdentityFailure.StorageFailure(failure.toString))
      .map(new OwnedHsqldbIdentityRepository(_))
