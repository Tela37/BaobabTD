package td.teladoum.baobab.database;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

@Database(entities = {MessageEntity.class}, version = 1, exportSchema = false)
public abstract class BaobabDatabase extends RoomDatabase {
    private static volatile BaobabDatabase INSTANCE;

    public abstract MessageDao messageDao();

    public static BaobabDatabase getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (BaobabDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(
                            context.getApplicationContext(),
                            BaobabDatabase.class,
                            "baobab_database"
                    ).fallbackToDestructiveMigration().build();
                }
            }
        }
        return INSTANCE;
    }
}
