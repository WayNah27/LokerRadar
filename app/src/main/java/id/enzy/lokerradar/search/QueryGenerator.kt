package id.enzy.lokerradar.search

class QueryGenerator {
    private val templates = listOf(
        "lowongan kerja admin administrasi staff administrasi {location}",
        "rekrutmen staff kantor office assistant data entry {location}",
        "lowongan BUMN rekrutmen resmi Sulawesi Selatan {location}",
        "lowongan kerja komputer IT finance akuntansi customer service {location}",
        "loker Jeneponto Binamu Bangkala Tamalatea Bontoramba {location}",
        "lowongan kerja fresh graduate SMA SMK D3 S1 {location}",
        "site:instagram.com (loker OR lowongan OR rekrutmen) {location}",
        "site:facebook.com (loker OR lowongan kerja OR dibutuhkan) {location}",
        "site:t.me (loker OR lowongan OR rekrutmen) {location}",
        "site:jobstreet.co.id OR site:glints.com lowongan kerja {location}",
        "site:karirhub.kemnaker.go.id lowongan kerja {location}",
        "career recruitment hiring jobs South Sulawesi Indonesia {location}"
    )

    fun nextBatch(cursor: Int, count: Int, location: String): List<String> {
        val safeCount = count.coerceIn(1, templates.size)
        return (0 until safeCount).map { offset ->
            templates[(cursor + offset) % templates.size].replace("{location}", location)
        }
    }

    fun nextCursor(cursor: Int, count: Int): Int = (cursor + count) % templates.size
    fun totalTemplates(): Int = templates.size
}
