package com.futboltv.espn.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.futboltv.espn.data.local.entities.ChannelEntity
import kotlinx.coroutines.flow.Flow

data class CategoryCount(
    val category: String,
    val count: Int
)

@Dao
interface ChannelDao {
    @Query("SELECT * FROM channels ORDER BY isFavorite DESC, orderIndex ASC, name ASC LIMIT :limit OFFSET :offset")
    suspend fun getChannelsPaged(limit: Int, offset: Int): List<ChannelEntity>

    @Query("SELECT * FROM channels WHERE category = :category ORDER BY isFavorite DESC, orderIndex ASC, name ASC LIMIT :limit OFFSET :offset")
    suspend fun getChannelsByCategoryPaged(category: String, limit: Int, offset: Int): List<ChannelEntity>

    @Query("SELECT * FROM channels WHERE isFavorite = 1 ORDER BY orderIndex ASC, name ASC LIMIT :limit OFFSET :offset")
    suspend fun getFavoriteChannelsPaged(limit: Int, offset: Int): List<ChannelEntity>

    @Query(
        "SELECT * FROM channels WHERE name LIKE '%' || :query || '%' OR groupTitle LIKE '%' || :query || '%' OR category LIKE '%' || :query || '%' " +
            "ORDER BY isFavorite DESC, orderIndex ASC, name ASC LIMIT :limit OFFSET :offset"
    )
    suspend fun searchChannelsPaged(query: String, limit: Int, offset: Int): List<ChannelEntity>

    @Query(
        "SELECT COUNT(*) FROM channels WHERE name LIKE '%' || :query || '%' OR groupTitle LIKE '%' || :query || '%' OR category LIKE '%' || :query || '%'"
    )
    suspend fun searchChannelsCount(query: String): Int

    @Query(
        "SELECT * FROM channels WHERE category = :category AND (name LIKE '%' || :query || '%' OR groupTitle LIKE '%' || :query || '%') " +
            "ORDER BY isFavorite DESC, orderIndex ASC, name ASC LIMIT :limit OFFSET :offset"
    )
    suspend fun searchChannelsByCategoryPaged(category: String, query: String, limit: Int, offset: Int): List<ChannelEntity>

    @Query(
        "SELECT COUNT(*) FROM channels WHERE category = :category AND (name LIKE '%' || :query || '%' OR groupTitle LIKE '%' || :query || '%')"
    )
    suspend fun searchChannelsByCategoryCount(category: String, query: String): Int

    @Query(
        "SELECT * FROM channels WHERE isFavorite = 1 AND (name LIKE '%' || :query || '%' OR groupTitle LIKE '%' || :query || '%' OR category LIKE '%' || :query || '%') " +
            "ORDER BY orderIndex ASC, name ASC LIMIT :limit OFFSET :offset"
    )
    suspend fun searchFavoriteChannelsPaged(query: String, limit: Int, offset: Int): List<ChannelEntity>

    @Query(
        "SELECT COUNT(*) FROM channels WHERE isFavorite = 1 AND (name LIKE '%' || :query || '%' OR groupTitle LIKE '%' || :query || '%' OR category LIKE '%' || :query || '%')"
    )
    suspend fun searchFavoriteChannelsCount(query: String): Int

    @Query("SELECT COUNT(*) FROM channels WHERE category NOT IN (:allowedCategories)")
    suspend fun countChannelsOutsideCategories(allowedCategories: List<String>): Int

    @Query("SELECT * FROM channels ORDER BY rowid ASC LIMIT :limit OFFSET :offset")
    suspend fun getChannelsBatchRaw(limit: Int, offset: Int): List<ChannelEntity>

    @Query("SELECT * FROM channels WHERE playlistId = :playlistId ORDER BY orderIndex ASC, name ASC LIMIT :limit OFFSET :offset")
    suspend fun getChannelsByPlaylistPaged(playlistId: String, limit: Int, offset: Int): List<ChannelEntity>

    @Query("SELECT id FROM channels WHERE playlistId = :playlistId AND isFavorite = 1")
    suspend fun getFavoriteIdsByPlaylist(playlistId: String): List<String>

    @Query("SELECT category, COUNT(*) as count FROM channels GROUP BY category")
    fun getCategoryCountsFlow(): Flow<List<CategoryCount>>

    @Query("SELECT COUNT(*) FROM channels")
    fun getChannelCountFlow(): Flow<Int>

    @Query("SELECT COUNT(*) FROM channels WHERE isFavorite = 1")
    fun getFavoriteCountFlow(): Flow<Int>

    @Query("SELECT * FROM channels WHERE isFavorite = 1 ORDER BY orderIndex ASC, name ASC LIMIT 500")
    fun getFavoriteChannelsFlow(): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE isFootballChannel = 1 ORDER BY orderIndex ASC, name ASC LIMIT 500")
    fun getFootballChannelsFlow(): Flow<List<ChannelEntity>>

    @Query("SELECT DISTINCT groupTitle FROM channels WHERE groupTitle IS NOT NULL AND groupTitle != '' ORDER BY groupTitle ASC")
    fun getAllGroupsFlow(): Flow<List<String>>

    @Query("SELECT * FROM channels WHERE id = :id LIMIT 1")
    suspend fun getChannelById(id: String): ChannelEntity?

    @Query("SELECT * FROM channels WHERE name LIKE '%' || :query || '%' OR groupTitle LIKE '%' || :query || '%' OR category LIKE '%' || :query || '%' ORDER BY name ASC LIMIT 200")
    suspend fun searchChannels(query: String): List<ChannelEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(channels: List<ChannelEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(channel: ChannelEntity)

    @Query("UPDATE channels SET isFavorite = :isFavorite WHERE id = :channelId")
    suspend fun updateFavoriteStatus(channelId: String, isFavorite: Boolean)

    @Query("DELETE FROM channels WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM channels WHERE playlistId = :playlistId")
    suspend fun deleteByPlaylistId(playlistId: String)

    @Query("DELETE FROM channels")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM channels")
    suspend fun getChannelCount(): Int
}
