package distantlands.gameplay.walker

/** A memo of at most `limit` values: when it is full it is emptied, so one
  * that lives as long as the application never holds more than that. A
  * value must be a pure function of its key, and must not be `null`. Two
  * threads that ask for one missing key may both compute it; they find the
  * same value, so either may be kept. */
private[gameplay] final class BoundedMemo[K, V](limit: Int):
  private val entries = new java.util.concurrent.ConcurrentHashMap[K, V]

  def get(key: K)(compute: => V): V =
    Option(entries.get(key)).getOrElse:
      val found = compute
      if entries.size >= limit then entries.clear()
      entries.put(key, found)
      found

  def size: Int = entries.size
