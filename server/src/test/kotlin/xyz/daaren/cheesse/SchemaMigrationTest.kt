package xyz.daaren.cheesse

import org.springframework.beans.factory.annotation.Autowired
import org.testcontainers.postgresql.PostgreSQLContainer
import java.sql.Connection
import java.sql.DriverManager
import java.sql.ResultSet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SchemaMigrationTest : ServerIntegrationTest() {
    @Autowired
    private lateinit var postgres: PostgreSQLContainer

    private val schema = javaClass.getResource("/schema.sql")!!.readText()

    @Test
    fun `schema can be applied twice`() =
        withDatabase("schema_twice") { connection ->
            repeat(2) { connection.run(schema) }
            connection.run("INSERT INTO games (join_token) VALUES (gen_random_uuid())")

            connection.run(schema)

            assertEquals(1, connection.query("SELECT count(*) FROM games") { it.getInt(1) }.single())
        }

    @Test
    fun `rows in the old format are backfilled`() =
        withDatabase("schema_legacy") { connection ->
            connection.run(LEGACY_TABLE)
            connection.run("INSERT INTO games (join_token, white_player_id) VALUES (gen_random_uuid(), 1)")
            connection.run("INSERT INTO games (join_token, white_player_id, black_player_id) VALUES (gen_random_uuid(), 1, 2)")

            repeat(2) { connection.run(schema) }

            val statuses =
                connection.query("SELECT * FROM games ORDER BY id") { row ->
                    assertNotNull(row.getTimestamp("created_at"))
                    assertNotNull(row.getTimestamp("updated_at"))
                    assertEquals(0L, row.getObject("version"))
                    assertNull(row.getObject("time_initial_ms"))
                    assertEquals(row.getString("fen"), row.getString("start_fen"))
                    row.getString("status")
                }
            assertEquals(listOf("WAITING", "ACTIVE"), statuses)
        }

    private fun withDatabase(
        name: String,
        block: (Connection) -> Unit,
    ) {
        open(postgres.databaseName).use { it.run("CREATE DATABASE $name") }
        open(name).use(block)
    }

    private fun open(database: String): Connection {
        val url = "jdbc:postgresql://${postgres.host}:${postgres.firstMappedPort}/$database"
        return DriverManager.getConnection(url, postgres.username, postgres.password)
    }

    private fun Connection.run(sql: String) {
        createStatement().use { it.execute(sql) }
    }

    private fun <T> Connection.query(
        sql: String,
        read: (ResultSet) -> T,
    ): List<T> =
        createStatement().use { statement ->
            val rows = statement.executeQuery(sql)
            generateSequence { if (rows.next()) read(rows) else null }.toList()
        }

    private companion object {
        /** The first released version of the table. */
        const val LEGACY_TABLE = """
            CREATE TABLE games (
                id BIGSERIAL PRIMARY KEY,
                fen VARCHAR(255) NOT NULL DEFAULT 'rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1',
                pgn TEXT NOT NULL DEFAULT '',
                join_token UUID NOT NULL UNIQUE,
                white_player_id BIGINT,
                white_player_token UUID,
                black_player_id BIGINT,
                black_player_token UUID
            )
        """
    }
}
