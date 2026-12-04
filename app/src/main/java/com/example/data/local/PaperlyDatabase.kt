package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [PdfRecordEntity::class], version = 2, exportSchema = false)
abstract class PaperlyDatabase : RoomDatabase() {
    abstract fun pdfRecordDao(): PdfRecordDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_pdf_records_createdAtMillis` ON `pdf_records` (`createdAtMillis`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_pdf_records_filePath` ON `pdf_records` (`filePath`)"
                )
            }
        }

        @Volatile
        private var instance: PaperlyDatabase? = null

        fun getInstance(context: Context): PaperlyDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PaperlyDatabase::class.java,
                    "paperly_local.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}

