package id.enzy.lokerradar.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JobAnalyzerTest {
    private val analyzer = JobAnalyzer()

    @Test
    fun extractsBasicJobFieldsWithoutInventingUnknowns() {
        val job = analyzer.fromWebResult(
            WebResult(
                title = "Lowongan Admin Finance Jeneponto",
                url = "https://example.org/career/admin-finance",
                content = "Dibutuhkan Admin Finance untuk kantor di Jeneponto. Gaji Rp3.500.000. Persyaratan: minimal SMA dan mampu mengoperasikan Excel."
            )
        )
        assertNotNull(job)
        assertEquals("Administrasi", job?.category)
        assertEquals("Jeneponto", job?.location)
        assertEquals("Tidak dicantumkan", job?.deadline)
        assertEquals("Belum terverifikasi", job?.trustLevel)
    }

    @Test
    fun excludesOrdinaryContentWithoutRecruitmentSignal() {
        val job = analyzer.fromWebResult(
            WebResult("Profil Kabupaten Jeneponto", "https://example.org", "Artikel wisata dan sejarah daerah.")
        )
        assertEquals(null, job)
    }

    @Test
    fun flagsExplicitRecruitmentFeeAsSuspicious() {
        val job = analyzer.fromSharedText("Lowongan kerja admin. Biaya pendaftaran dan transfer biaya diperlukan. https://example.org/job")
        assertNotNull(job)
        assertEquals("Mencurigakan", job?.trustLevel)
        assertTrue(job?.sourceUrl?.startsWith("https://") == true)
    }
}
