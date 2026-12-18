package td.teladoum.baobab.database;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "messages")
public class MessageEntity {
    @PrimaryKey
    public int id;
    public int conversationId;
    public int senderId;
    public String message;
    public String imagePath;
    public String videoPath;
    public String audioPath;
    public String createdAt;
    public boolean isRead;
    public boolean isDelivered;
    public boolean isDeleted;
    public boolean isPinned;
    public boolean isCallMessage;
    public boolean isVideoCall;
    public String callStatus;
    public int callDurationSeconds;
    public Integer replyToMessageId;
    public String replyToText;
    public String reaction;
    public long lastModifiedAt;
    public long deletedAt;
    public boolean deletionSynced;
}
