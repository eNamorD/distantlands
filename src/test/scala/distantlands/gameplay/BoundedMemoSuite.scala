package distantlands.gameplay

import distantlands.gameplay.walker.BoundedMemo

/** The bounded memo every walker cache stores through (walker menu
  * performance design, "One memo shape"). */
class BoundedMemoSuite extends munit.FunSuite:
  test("a key is computed once"):
    val memo = new BoundedMemo[String, Int](limit = 4)
    var computed = 0
    def length(word: String): Int = memo.get(word) { computed += 1; word.length }
    assertEquals(length("oath"), 4)
    assertEquals(length("oath"), 4)
    assertEquals(computed, 1)

  test("a full memo is emptied before the next value is kept"):
    val memo = new BoundedMemo[Int, Int](limit = 2)
    memo.get(1)(1)
    memo.get(2)(2)
    assertEquals(memo.size, 2)
    memo.get(3)(3)
    assertEquals(memo.size, 1)
