/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Isolated Room database (`flex_workspaces.db`) for Canover Flex workspace layout metadata
 * and which normal tab belongs to which workspace.
 */
@Database(
    entities = [
        FlexWorkspaceEntity::class,
        FlexWorkspacePaneEntity::class,
        FlexWorkspaceTabEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class FlexWorkspaceDatabase : RoomDatabase() {
    abstract fun workspaceDao(): FlexWorkspaceDao

    companion object {
        const val DATABASE_NAME = "flex_workspaces.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `flex_workspace_tabs` (" +
                        "`tabId` TEXT NOT NULL, " +
                        "`workspaceId` TEXT NOT NULL, " +
                        "PRIMARY KEY(`tabId`), " +
                        "FOREIGN KEY(`workspaceId`) REFERENCES `flex_workspaces`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_flex_workspace_tabs_workspaceId` " +
                        "ON `flex_workspace_tabs` (`workspaceId`)",
                )
            }
        }

        @Volatile
        private var instance: FlexWorkspaceDatabase? = null

        fun get(context: Context): FlexWorkspaceDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FlexWorkspaceDatabase::class.java,
                    DATABASE_NAME,
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
    }
}
