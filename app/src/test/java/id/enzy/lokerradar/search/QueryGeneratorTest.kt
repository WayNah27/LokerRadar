package id.enzy.lokerradar.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QueryGeneratorTest {
    @Test
    fun queryBatchRotatesWithoutGoingOutOfRange() {
        val generator = QueryGenerator()
        val first = generator.nextBatch(0, 4, "Kabupaten Jeneponto")
        val second = generator.nextBatch(4, 4, "Kabupaten Jeneponto")
        assertEquals(4, first.size)
        assertEquals(4, second.size)
        assertTrue(first.all { it.contains("Kabupaten Jeneponto") })
        assertTrue(first.none { it in second })
    }
}
