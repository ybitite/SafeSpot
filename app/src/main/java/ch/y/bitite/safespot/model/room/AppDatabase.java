package ch.y.bitite.safespot.model.room;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

import ch.y.bitite.safespot.model.ReportValidated;
import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.android.qualifiers.ApplicationContext;
import dagger.hilt.components.SingletonComponent;

import javax.inject.Singleton;

/**
 * This class defines the Room database for the application.
 */
@Database(entities = {ReportValidated.class}, version = 7, exportSchema = false)
public abstract class AppDatabase extends RoomDatabase {
    /**
     * Abstract method to get the ReportDao.
     *
     * @return The ReportDao instance.
     */
    public abstract ReportDao reportDao();

    private static final String DATABASE_NAME = "app_database";

    /**
     * This module provides database-related dependencies using Dagger Hilt.
     */
    @Module
    @InstallIn(SingletonComponent.class)
    public static class DatabaseModule {

        /**
         * Provides a singleton instance of AppDatabase.
         *
         * @param context The application context.
         * @return An AppDatabase instance.
         */
        @Provides
        @Singleton
        public static AppDatabase provideAppDatabase(@ApplicationContext Context context) {
            return Room.databaseBuilder(
                            context,
                            AppDatabase.class,
                            DATABASE_NAME)
                    // The table is only an offline cache of server data: on a schema change it is simply rebuilt.
                    .fallbackToDestructiveMigration()
                    .build();
        }

        /**
         * Provides a ReportDao instance.
         *
         * @param appDatabase The AppDatabase instance.
         * @return A ReportDao instance.
         */
        @Provides
        public static ReportDao provideReportDao(AppDatabase appDatabase) {
            return appDatabase.reportDao();
        }
    }
}