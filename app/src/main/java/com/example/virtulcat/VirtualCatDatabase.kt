package com.example.virtulcat

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CatEntity::class,
        CatFactCacheEntity::class,
        CatCareEventEntity::class
    ],
    version = 4,
    exportSchema = true
)
abstract class VirtualCatDatabase : RoomDatabase() {

    abstract fun catDao(): CatDao
    abstract fun catFactDao(): CatFactDao
    abstract fun catCareEventDao(): CatCareEventDao

    companion object {

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                if (!getColumns(database, "cats").contains("note")) {
                    database.execSQL(
                        "ALTER TABLE cats ADD COLUMN note TEXT NOT NULL DEFAULT ''"
                    )
                }

                if (!tableExists(database, "cat_facts")) {
                    database.execSQL(
                        """
                        CREATE TABLE cat_facts (
                            id INTEGER NOT NULL,
                            fact TEXT NOT NULL,
                            updatedAt INTEGER NOT NULL,
                            PRIMARY KEY(id)
                        )
                        """.trimIndent()
                    )
                }

                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS cat_care_events (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        catId INTEGER NOT NULL,
                        action TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        hungerAfter INTEGER NOT NULL,
                        energyAfter INTEGER NOT NULL,
                        happinessAfter INTEGER NOT NULL,
                        FOREIGN KEY(catId) REFERENCES cats(id)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )

                if (tableExists(database, "care_events")) {
                    val oldColumns = getColumns(database, "care_events")
                    if (oldColumns.containsAll(
                            setOf("id", "catId", "action", "createdAt", "hunger", "energy", "happiness")
                        )
                    ) {
                        database.execSQL(
                            """
                            INSERT INTO cat_care_events (
                                id, catId, action, createdAt,
                                hungerAfter, energyAfter, happinessAfter
                            )
                            SELECT
                                id, catId, action, createdAt,
                                hunger, energy, happiness
                            FROM care_events
                            WHERE catId IN (SELECT id FROM cats)
                            """.trimIndent()
                        )
                    }
                    database.execSQL("DROP TABLE care_events")
                }

                database.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS
                    index_cat_care_events_catId
                    ON cat_care_events(catId)
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                if (tableExists(database, "cats") &&
                    !getColumns(database, "cats").contains("note")
                ) {
                    database.execSQL(
                        "ALTER TABLE cats ADD COLUMN note TEXT NOT NULL DEFAULT ''"
                    )
                }

                rebuildCatFactsTable(database)
                rebuildCareEventsTable(database)
            }
        }

        private fun tableExists(
            database: SupportSQLiteDatabase,
            tableName: String
        ): Boolean {
            val cursor = database.query(
                "SELECT name FROM sqlite_master WHERE type = 'table' AND name = ?",
                arrayOf(tableName)
            )

            return cursor.use { it.moveToFirst() }
        }

        private fun getColumns(
            database: SupportSQLiteDatabase,
            tableName: String
        ): Set<String> {
            if (!tableExists(database, tableName)) return emptySet()

            val cursor = database.query("PRAGMA table_info(`$tableName`)")
            return cursor.use {
                val nameIndex = it.getColumnIndex("name")
                buildSet {
                    while (it.moveToNext()) {
                        add(it.getString(nameIndex))
                    }
                }
            }
        }

        private fun columnOrDefault(
            columns: Set<String>,
            column: String,
            defaultValue: String
        ): String {
            return if (columns.contains(column)) {
                "COALESCE(`$column`, $defaultValue)"
            } else {
                defaultValue
            }
        }

        private fun rebuildCatFactsTable(database: SupportSQLiteDatabase) {
            val exists = tableExists(database, "cat_facts")
            val columns = getColumns(database, "cat_facts")

            database.execSQL("DROP TABLE IF EXISTS cat_facts_new")
            database.execSQL(
                """
                CREATE TABLE cat_facts_new (
                    id INTEGER NOT NULL,
                    fact TEXT NOT NULL,
                    updatedAt INTEGER NOT NULL,
                    PRIMARY KEY(id)
                )
                """.trimIndent()
            )

            if (exists) {
                val id = columnOrDefault(columns, "id", "1")
                val fact = columnOrDefault(columns, "fact", "''")
                val updatedAt = columnOrDefault(columns, "updatedAt", "0")

                database.execSQL(
                    """
                    INSERT OR REPLACE INTO cat_facts_new (id, fact, updatedAt)
                    SELECT $id, $fact, $updatedAt FROM cat_facts
                    """.trimIndent()
                )
                database.execSQL("DROP TABLE cat_facts")
            }

            database.execSQL(
                "ALTER TABLE cat_facts_new RENAME TO cat_facts"
            )
        }

        private fun rebuildCareEventsTable(database: SupportSQLiteDatabase) {
            val exists = tableExists(database, "cat_care_events")
            val columns = getColumns(database, "cat_care_events")

            database.execSQL("DROP TABLE IF EXISTS cat_care_events_new")
            database.execSQL(
                """
                CREATE TABLE cat_care_events_new (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    catId INTEGER NOT NULL,
                    action TEXT NOT NULL,
                    createdAt INTEGER NOT NULL,
                    hungerAfter INTEGER NOT NULL,
                    energyAfter INTEGER NOT NULL,
                    happinessAfter INTEGER NOT NULL,
                    FOREIGN KEY(catId) REFERENCES cats(id)
                        ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )

            if (exists && columns.contains("catId")) {
                val id = columnOrDefault(columns, "id", "NULL")
                val catId = columnOrDefault(columns, "catId", "0")
                val action = columnOrDefault(columns, "action", "''")
                val createdAt = columnOrDefault(columns, "createdAt", "0")
                val hunger = columnOrDefault(columns, "hungerAfter", "0")
                val energy = columnOrDefault(columns, "energyAfter", "0")
                val happiness = columnOrDefault(columns, "happinessAfter", "0")

                database.execSQL(
                    """
                    INSERT INTO cat_care_events_new (
                        id, catId, action, createdAt,
                        hungerAfter, energyAfter, happinessAfter
                    )
                    SELECT
                        $id, $catId, $action, $createdAt,
                        $hunger, $energy, $happiness
                    FROM cat_care_events
                    WHERE $catId IN (SELECT id FROM cats)
                    """.trimIndent()
                )
                database.execSQL("DROP TABLE cat_care_events")
            } else if (exists) {
                database.execSQL("DROP TABLE cat_care_events")
            }

            database.execSQL(
                "ALTER TABLE cat_care_events_new RENAME TO cat_care_events"
            )
            database.execSQL(
                """
                CREATE INDEX IF NOT EXISTS
                index_cat_care_events_catId
                ON cat_care_events(catId)
                """.trimIndent()
            )
        }
    }
}
