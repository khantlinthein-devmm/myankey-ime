package com.myankey.ime

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import java.util.concurrent.ConcurrentHashMap

@Entity(tableName = "learned_words")
data class LearnedWordEntity(
    @PrimaryKey val word: String,
    val frequency: Int,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "learned_bigrams", primaryKeys = ["prevWord", "nextWord"])
data class LearnedBigramEntity(
    val prevWord: String,
    val nextWord: String,
    val frequency: Int
)

@Entity(tableName = "learned_mappings", primaryKeys = ["roman", "myanmar"])
data class LearnedMappingEntity(
    val roman: String,
    val myanmar: String,
    val frequency: Int
)

@Entity(tableName = "custom_shortcuts")
data class CustomShortcutEntity(
    @PrimaryKey val shortcut: String,
    val expansion: String
)

@Dao
interface UserLearningDao {
    @Query("SELECT * FROM learned_words ORDER BY frequency DESC LIMIT 200")
    suspend fun getTopWords(): List<LearnedWordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWord(entity: LearnedWordEntity)

    @Query("SELECT * FROM learned_bigrams ORDER BY frequency DESC LIMIT 300")
    suspend fun getTopBigrams(): List<LearnedBigramEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBigram(entity: LearnedBigramEntity)

    @Query("SELECT * FROM learned_mappings ORDER BY frequency DESC LIMIT 400")
    suspend fun getTopMappings(): List<LearnedMappingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMapping(entity: LearnedMappingEntity)

    @Query("SELECT * FROM custom_shortcuts ORDER BY shortcut ASC")
    suspend fun getAllShortcuts(): List<CustomShortcutEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShortcut(entity: CustomShortcutEntity)

    @Query("DELETE FROM custom_shortcuts WHERE shortcut = :shortcut")
    suspend fun deleteShortcut(shortcut: String)

    @Query("DELETE FROM learned_words")
    suspend fun clearWords()

    @Query("DELETE FROM learned_bigrams")
    suspend fun clearBigrams()

    @Query("DELETE FROM learned_mappings")
    suspend fun clearMappings()
}

@Database(
    entities = [
        LearnedWordEntity::class,
        LearnedBigramEntity::class,
        LearnedMappingEntity::class,
        CustomShortcutEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class UserLearningDatabase : RoomDatabase() {
    abstract fun learningDao(): UserLearningDao

    companion object {
        @Volatile private var INSTANCE: UserLearningDatabase? = null

        fun getInstance(context: Context): UserLearningDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    UserLearningDatabase::class.java,
                    "myankey_learning.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

class UserLearningRepository(db: UserLearningDatabase) {
    private val dao = db.learningDao()

    val cachedUnigrams = ConcurrentHashMap<String, Int>()
    val cachedBigrams = ConcurrentHashMap<String, MutableMap<String, Int>>()
    val cachedMappings = ConcurrentHashMap<String, MutableMap<String, Int>>()
    val cachedShortcuts = ConcurrentHashMap<String, String>()

    suspend fun loadInitialCache() {
        dao.getTopWords().forEach { cachedUnigrams[it.word] = it.frequency }
        dao.getTopBigrams().forEach {
            val map = cachedBigrams.getOrPut(it.prevWord) { ConcurrentHashMap() }
            map[it.nextWord] = it.frequency
        }
        dao.getTopMappings().forEach {
            val map = cachedMappings.getOrPut(it.roman) { ConcurrentHashMap() }
            map[it.myanmar] = it.frequency
        }
        refreshShortcuts()
    }

    suspend fun refreshShortcuts(): List<CustomShortcutEntity> {
        val list = dao.getAllShortcuts()
        cachedShortcuts.clear()
        list.forEach { cachedShortcuts[it.shortcut] = it.expansion }
        return list
    }

    suspend fun saveShortcut(shortcut: String, expansion: String) {
        val cleanKey = shortcut.trim().lowercase()
        val cleanVal = expansion.trim()
        if (cleanKey.isEmpty() || cleanVal.isEmpty()) return
        cachedShortcuts[cleanKey] = cleanVal
        dao.upsertShortcut(CustomShortcutEntity(cleanKey, cleanVal))
    }

    suspend fun removeShortcut(shortcut: String) {
        val cleanKey = shortcut.trim().lowercase()
        cachedShortcuts.remove(cleanKey)
        dao.deleteShortcut(cleanKey)
    }

    suspend fun recordSelection(prevWord: String, chosenWord: String, rawInput: String = "") {
        val cleanChosen = chosenWord.trim()
        if (cleanChosen.isEmpty()) return

        val nextCount = (cachedUnigrams[cleanChosen] ?: 0) + 1
        cachedUnigrams[cleanChosen] = nextCount
        dao.upsertWord(LearnedWordEntity(cleanChosen, nextCount))

        val cleanPrev = prevWord.trim()
        if (cleanPrev.isNotEmpty() && cleanPrev != cleanChosen) {
            val map = cachedBigrams.getOrPut(cleanPrev) { ConcurrentHashMap() }
            val nextPairCount = (map[cleanChosen] ?: 0) + 1
            map[cleanChosen] = nextPairCount
            dao.upsertBigram(LearnedBigramEntity(cleanPrev, cleanChosen, nextPairCount))
        }

        val cleanRoman = rawInput.trim().lowercase().replace(Regex("[^a-z]"), "")
        if (cleanRoman.isNotEmpty() && cleanChosen.any { it in '\u1000'..'\u109F' }) {
            val map = cachedMappings.getOrPut(cleanRoman) { ConcurrentHashMap() }
            val nextMapCount = (map[cleanChosen] ?: 0) + 1
            map[cleanChosen] = nextMapCount
            dao.upsertMapping(LearnedMappingEntity(cleanRoman, cleanChosen, nextMapCount))
        }
    }

    suspend fun clearAll() {
        cachedUnigrams.clear()
        cachedBigrams.clear()
        cachedMappings.clear()
        dao.clearWords()
        dao.clearBigrams()
        dao.clearMappings()
    }
}
