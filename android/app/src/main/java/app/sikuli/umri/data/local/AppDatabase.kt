package app.sikuli.umri.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import app.sikuli.umri.data.local.dao.AttendanceDao
import app.sikuli.umri.data.local.dao.GradeDao
import app.sikuli.umri.data.local.dao.MaterialDao
import app.sikuli.umri.data.local.dao.ScheduleDao
import app.sikuli.umri.data.local.dao.TaskDao
import app.sikuli.umri.data.local.entity.AttendanceEntity
import app.sikuli.umri.data.local.entity.GradeEntity
import app.sikuli.umri.data.local.entity.MaterialEntity
import app.sikuli.umri.data.local.entity.ScheduleEntity
import app.sikuli.umri.data.local.entity.TaskEntity

@Database(
    entities = [
        ScheduleEntity::class,
        AttendanceEntity::class,
        TaskEntity::class,
        MaterialEntity::class,
        GradeEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun scheduleDao(): ScheduleDao
    abstract fun attendanceDao(): AttendanceDao
    abstract fun taskDao(): TaskDao
    abstract fun materialDao(): MaterialDao
    abstract fun gradeDao(): GradeDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "sikuli_umri_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
