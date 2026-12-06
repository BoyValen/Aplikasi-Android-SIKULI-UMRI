package app.sikuli.umri.data.local.dao

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import app.sikuli.umri.data.local.entity.MaterialEntity

@Dao
interface MaterialDao {
    @Query("SELECT * FROM materials ORDER BY meetingNumber DESC, courseName ASC, title ASC")
    fun getAllMaterials(): LiveData<List<MaterialEntity>>

    @Query("SELECT * FROM materials ORDER BY meetingNumber DESC, courseName ASC, title ASC")
    suspend fun getMaterialsSync(): List<MaterialEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMaterials(materials: List<MaterialEntity>)

    @Transaction
    suspend fun replaceAll(materials: List<MaterialEntity>) {
        deleteAll()
        if (materials.isNotEmpty()) {
            insertMaterials(materials)
        }
    }

    @Query("DELETE FROM materials")
    suspend fun deleteAll()
}
