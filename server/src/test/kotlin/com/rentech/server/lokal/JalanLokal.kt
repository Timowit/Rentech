package com.rentech.server.lokal

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.file.Paths

/** Sama dengan port di DATABASE_URL pada task jalanLokal. */
private const val PORT_DB = 54329

/** Postgres dari sesi sebelumnya bisa masih menyala kalau server dihentikan paksa. */
private fun dbMenyala() = runCatching { Socket().use { it.connect(InetSocketAddress("localhost", PORT_DB), 500) } }.isSuccess

/** ./gradlew jalanLokal: server lengkap dengan Postgres lokal. Data tersimpan di data-lokal/. */
fun main() {
    if (!dbMenyala()) {
        EmbeddedPostgres.builder()
            .setPort(PORT_DB)
            .setDataDirectory(Paths.get("data-lokal/postgres").toAbsolutePath())
            .setCleanDataDirectory(false)
            .start()
    }
    com.rentech.server.main()
}
