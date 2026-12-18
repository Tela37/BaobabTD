package td.teladoum.baobab.viewmodels;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.firebase.auth.AuthResult;

import td.teladoum.baobab.R;
import td.teladoum.baobab.repositories.AuthRepository;

/**
 * ViewModel pour l'écran d'inscription (RegisterActivity) suivant l'architecture MVVM.
 */
public class RegisterViewModel extends AndroidViewModel {

    private final AuthRepository authRepository;

    private final MutableLiveData<Boolean> isLoadingLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<String> errorMessageLiveData = new MutableLiveData<>();
    private final MutableLiveData<AuthResult> registerSuccessLiveData = new MutableLiveData<>();

    public RegisterViewModel(@NonNull Application application) {
        super(application);
        this.authRepository = new AuthRepository(application);
    }

    public LiveData<Boolean> getIsLoadingLiveData() {
        return isLoadingLiveData;
    }

    public LiveData<String> getErrorMessageLiveData() {
        return errorMessageLiveData;
    }

    public LiveData<AuthResult> getRegisterSuccessLiveData() {
        return registerSuccessLiveData;
    }

    public void register(String email, String password, String confirmPassword) {
        if (email == null || email.trim().isEmpty() || password == null || password.trim().isEmpty()) {
            errorMessageLiveData.setValue(getApplication().getString(R.string.login_vm_fill_fields));
            return;
        }

        if (!password.equals(confirmPassword)) {
            errorMessageLiveData.setValue(getApplication().getString(R.string.toast_passwords_dont_match));
            return;
        }

        isLoadingLiveData.setValue(true);
        authRepository.register(email.trim(), password, task -> {
            isLoadingLiveData.setValue(false);
            if (task.isSuccessful() && task.getResult() != null) {
                registerSuccessLiveData.setValue(task.getResult());
            } else {
                String msg = task.getException() != null ? task.getException().getMessage() : getApplication().getString(R.string.register_vm_failure);
                errorMessageLiveData.setValue(msg);
            }
        });
    }
}
