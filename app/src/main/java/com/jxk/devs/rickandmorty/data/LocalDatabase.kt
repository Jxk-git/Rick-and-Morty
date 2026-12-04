package com.jxk.devs.rickandmorty.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase

@Entity(tableName = "users", primaryKeys = ["username"])
data class LocalUser(val username: String, val passwordHash: String, val passwordSalt: String)

@Entity(tableName = "favorites", primaryKeys = ["username", "characterId"])
data class FavoriteEntity(val username: String, val characterId: Int)

@Entity(tableName = "watched_episodes", primaryKeys = ["username", "episodeId"])
data class WatchedEpisodeEntity(val username: String, val episodeId: Int)

@Dao
interface AppDao {
    @Query("SELECT * FROM users WHERE username = :username LIMIT 1")
    suspend fun findUser(username: String): LocalUser?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun addUser(user: LocalUser)

    @Query("SELECT characterId FROM favorites WHERE username = :username")
    suspend fun favoriteIds(username: String): List<Int>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE username = :username AND characterId = :id)")
    suspend fun isFavorite(username: String, id: Int): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addFavorite(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE username = :username AND characterId = :id")
    suspend fun removeFavorite(username: String, id: Int)

    @Query("SELECT episodeId FROM watched_episodes WHERE username = :username")
    suspend fun watchedIds(username: String): List<Int>

    @Query("SELECT EXISTS(SELECT 1 FROM watched_episodes WHERE username = :username AND episodeId = :id)")
    suspend fun isWatched(username: String, id: Int): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun markWatched(episode: WatchedEpisodeEntity)

    @Query("DELETE FROM watched_episodes WHERE username = :username AND episodeId = :id")
    suspend fun unmarkWatched(username: String, id: Int)
}

@Database(
    entities = [LocalUser::class, FavoriteEntity::class, WatchedEpisodeEntity::class],
    version = 1,
    exportSchema = false
)
abstract class LocalDatabase : RoomDatabase() {
    abstract fun dao(): AppDao

    companion object {
        @Volatile private var instance: LocalDatabase? = null
        fun get(context: Context): LocalDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                LocalDatabase::class.java,
                "rick_and_morty.db"
            ).build().also { instance = it }
        }
    }
}
