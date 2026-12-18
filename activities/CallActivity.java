package td.teladoum.baobab.activities;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.zegocloud.uikit.prebuilt.call.ZegoUIKitPrebuiltCallConfig;
import com.zegocloud.uikit.prebuilt.call.ZegoUIKitPrebuiltCallFragment;

import td.teladoum.baobab.R;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.SessionManager;

/**
 * 📚 [GUIDE PÉDAGOGIQUE - CallActivity]
 * Cette activité gère les appels vocaux et vidéo en temps réel via l'SDK ZegoCloud.
 * Elle configure et intègre le fragment d'appel ZegoUIKitPrebuiltCallFragment.
 */
public class CallActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_call);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(false);
            controller.setAppearanceLightNavigationBars(false);
        }

        addCallFragment();
    }

    public void addCallFragment() {
        long appID = 384411590L;
        String appSign = "340379f0d83fde2c97552b9fa9cc9f786d1620b53820af62badc99055fd71c67";

        SessionManager sessionManager = new SessionManager(this);
        String currentUserId = String.valueOf(sessionManager.getUserId());
        String currentUserName = sessionManager.getName() != null && !sessionManager.getName().isEmpty() ? sessionManager.getName() : "User " + currentUserId;

        String callID = getIntent().getStringExtra("call_id");
        int targetId = getIntent().getIntExtra("target_id", getIntent().getIntExtra("receiver_id", 0));
        boolean isVideoCall = getIntent().getBooleanExtra("is_video_call", true);
        boolean isGroupCall = getIntent().getBooleanExtra("is_group_call", callID != null && callID.startsWith("group_call_"));

        if (callID == null || callID.isEmpty()) {
            if (targetId != 0 && sessionManager.getUserId() != -1) {
                callID = "call_" + Math.min(sessionManager.getUserId(), targetId) + "_" + Math.max(sessionManager.getUserId(), targetId);
            } else {
                callID = "call_" + System.currentTimeMillis();
            }
        }

        UserRepository userRepository = new UserRepository(this);
        User targetUser = targetId > 0 ? userRepository.getUserById(targetId) : null;
        String targetName = getIntent().getStringExtra("receiver_name");
        if ((targetName == null || targetName.isEmpty()) && targetUser != null) {
            targetName = targetUser.getName();
        }
        if (targetName == null || targetName.isEmpty()) {
            targetName = getIntent().getStringExtra("target_user_name");
        }
        if (targetName == null || targetName.isEmpty()) {
            targetName = "Correspondant";
        }

        ZegoUIKitPrebuiltCallConfig config;
        if (isGroupCall) {
            config = isVideoCall ? ZegoUIKitPrebuiltCallConfig.groupVideoCall() : ZegoUIKitPrebuiltCallConfig.groupVoiceCall();
        } else {
            config = isVideoCall ? ZegoUIKitPrebuiltCallConfig.oneOnOneVideoCall() : ZegoUIKitPrebuiltCallConfig.oneOnOneVoiceCall();
        }

        ZegoUIKitPrebuiltCallFragment fragment = ZegoUIKitPrebuiltCallFragment.newInstance(
                appID, appSign, currentUserId, currentUserName, callID, config);

        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, fragment)
                .commitNow();
    }
}
