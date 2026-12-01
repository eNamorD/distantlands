package distantlands.model

/** The three task cards a player can hold in the Chronicle (CR p. 36). The
  * Sun and the Stars are resolved by no holder. `name` is the task as
  * questions and log lines name it. */
enum ChronicleTask(val key: String, val name: String):
  case Throne extends ChronicleTask("throne", "Throne")
  case World extends ChronicleTask("world", "World")
  case Beacon extends ChronicleTask("beacon", "Beacon")
object ChronicleTask:
  val all: Vector[ChronicleTask] = Vector(Throne, World, Beacon)
  def fromKey(key: String): Option[ChronicleTask] = all.find(_.key == key)
