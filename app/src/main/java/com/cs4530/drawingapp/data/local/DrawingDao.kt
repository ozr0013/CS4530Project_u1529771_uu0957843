package com.cs4530.drawingapp.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DrawingDao {

    @Query("SELECT * FROM drawings ORDER BY updatedAt DESC")
    fun getAllDrawings(): Flow<List<DrawingEntity>>

    /** One account's drawings on this device. `IS` also matches null, i.e. drawings made without an account. */
    @Query("SELECT * FROM drawings WHERE ownerUid IS :ownerUid ORDER BY updatedAt DESC")
    fun getDrawingsFor(ownerUid: String?): Flow<List<DrawingEntity>>

    @Query("SELECT * FROM drawings WHERE id = :id")
    fun getDrawingById(id: Long): DrawingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertDrawing(drawing: DrawingEntity): Long

    @Update
    fun updateDrawing(drawing: DrawingEntity): Int

    @Delete
    fun deleteDrawing(drawing: DrawingEntity): Int

    @Query("UPDATE drawings SET cloudDocId = :cloudDocId, cloudOwnerId = :cloudOwnerId WHERE id = :id")
    fun setCloudLink(id: Long, cloudDocId: String?, cloudOwnerId: String?): Int

    @Query("UPDATE drawings SET cloudDocId = NULL, cloudOwnerId = NULL WHERE cloudDocId = :cloudDocId")
    fun clearCloudLink(cloudDocId: String): Int

    @Query("DELETE FROM drawings WHERE id = :id")
    fun deleteDrawingById(id: Long): Int
}
