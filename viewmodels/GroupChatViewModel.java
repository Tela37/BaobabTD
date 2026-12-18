package td.teladoum.baobab.viewmodels;

import android.app.Application;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.ArrayList;
import java.util.List;

import td.teladoum.baobab.models.Group;
import td.teladoum.baobab.models.GroupMessage;
import td.teladoum.baobab.repositories.GroupRepository;
import td.teladoum.baobab.utils.ImageUtils;

/**
 * ViewModel pour GroupChatActivity suivant l'architecture MVVM.
 */
public class GroupChatViewModel extends AndroidViewModel {

    private final GroupRepository groupRepository;
    private int listeningGroupId = -1;

    private final MutableLiveData<List<GroupMessage>> groupMessagesLiveData = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Group> groupInfoLiveData = new MutableLiveData<>();

    public GroupChatViewModel(@NonNull Application application) {
        super(application);
        this.groupRepository = new GroupRepository(application);
    }

    public LiveData<List<GroupMessage>> getGroupMessagesLiveData() {
        return groupMessagesLiveData;
    }

    public LiveData<Group> getGroupInfoLiveData() {
        return groupInfoLiveData;
    }

    public void loadGroupInfo(int groupId, int currentUserId) {
        if (groupId <= 0) return;
        Group group = groupRepository.getGroupById(groupId);
        if (group != null) {
            groupInfoLiveData.postValue(group);
        } else {
            groupRepository.syncUserGroupsFromCloud(currentUserId, () -> {
                Group fetched = groupRepository.getGroupById(groupId);
                if (fetched != null) groupInfoLiveData.postValue(fetched);
            });
        }
    }

    public void loadMessages(int groupId, int currentUserId) {
        if (groupId <= 0) return;
        List<GroupMessage> list = groupRepository.getGroupMessages(groupId, currentUserId);
        groupMessagesLiveData.postValue(list != null ? list : new ArrayList<>());
    }

    public void listenToCloudMessages(int groupId, int currentUserId) {
        if (groupId <= 0) return;
        if (listeningGroupId == groupId) return;
        if (listeningGroupId > 0) {
            groupRepository.stopListeningGroupMessages(listeningGroupId);
        }
        listeningGroupId = groupId;
        groupRepository.loadGroupMessagesFromCloud(groupId, () -> loadMessages(groupId, currentUserId));
    }

    public void sendTextMessage(int groupId, int senderId, String text, Integer replyId, String replyText) {
        new Thread(() -> {
            boolean sent = groupRepository.sendGroupMessage(groupId, senderId, text, null, replyId, replyText);
            if (sent) {
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> loadMessages(groupId, senderId));
            }
        }).start();
    }

    public void sendMediaMessage(int groupId, int senderId, Uri mediaUri, String caption, boolean isVideo, Integer replyId, String replyText) {
        new Thread(() -> {
            String savedPath;
            if (isVideo) {
                savedPath = ImageUtils.saveVideoToInternalStorage(getApplication(), mediaUri);
                if (savedPath != null) {
                    groupRepository.sendGroupVideoMessage(groupId, senderId, savedPath, replyId, replyText);
                }
            } else {
                String base64Image = ImageUtils.uriToBase64(getApplication(), mediaUri);
                savedPath = (base64Image != null && !base64Image.trim().isEmpty())
                        ? base64Image
                        : ImageUtils.saveImageToInternalStorage(getApplication(), mediaUri);
                if (savedPath != null) {
                    groupRepository.sendGroupMessage(groupId, senderId, caption, savedPath, replyId, replyText);
                }
            }
            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> loadMessages(groupId, senderId));
        }).start();
    }
    @Override
    protected void onCleared() {
        if (listeningGroupId > 0) {
            groupRepository.stopListeningGroupMessages(listeningGroupId);
        }
        super.onCleared();
    }
}
