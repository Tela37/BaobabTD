package td.teladoum.baobab.database;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface MessageDao {
    @Query("SELECT * FROM messages WHERE conversationId = :convId ORDER BY createdAt ASC")
    List<MessageEntity> getMessagesForConversation(int convId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertMessages(List<MessageEntity> messages);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertMessage(MessageEntity message);

    @Query("DELETE FROM messages WHERE conversationId = :convId")
    void deleteMessagesForConversation(int convId);

    @Query("DELETE FROM messages WHERE id = :msgId")
    void deleteMessage(int msgId);
}
