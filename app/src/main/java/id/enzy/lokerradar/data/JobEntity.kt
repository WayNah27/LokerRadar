package id.enzy.lokerradar.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "jobs",
    indices = [Index(value = ["fingerprint"], unique = true), Index(value = ["isSaved"])]
)
data class JobEntity(
    @PrimaryKey val id: String,
    val fingerprint: String,
    val title: String,
    val company: String = "Tidak dicantumkan",
    val category: String = "Lainnya",
    val description: String = "",
    val location: String = "Tidak dicantumkan",
    val salary: String = "Tidak dicantumkan",
    val requirements: String = "Tidak dicantumkan",
    val deadline: String = "Tidak dicantumkan",
    val sourceUrl: String,
    val sourceUrls: String = "",
    val sourceName: String = "Web publik",
    val trustLevel: String = "Belum terverifikasi",
    val status: String = "Aktif belum dikonfirmasi",
    val score: Int = 0,
    val isSaved: Boolean = false,
    val applicationStatus: String = "Belum dilamar",
    val notes: String = "",
    val foundAt: Long = System.currentTimeMillis(),
    val lastCheckedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "scan_logs")
data class ScanLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val source: String,
    val query: String,
    val status: String,
    val resultCount: Int = 0,
    val message: String = ""
)
