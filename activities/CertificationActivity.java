package td.teladoum.baobab.activities;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.NotificationRepository;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.SessionManager;
import td.teladoum.baobab.utils.WindowUtils;

public class CertificationActivity extends AppCompatActivity {

    private RecyclerView rvCertificationRequests;
    private TextView tvEmptyCertification;
    private CertificationAdapter adapter;
    private List<Map<String, Object>> requestsList = new ArrayList<>();
    private UserRepository userRepository;
    private NotificationRepository notificationRepository;
    private SessionManager sessionManager;
    private DatabaseReference certRef;
    private ValueEventListener certListener;

    /**
     * Point d'entrée de l'activité de gestion des demandes de certification des utilisateurs.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowUtils.setupEdgeToEdge(this);
        setContentView(R.layout.activity_certification);

        Toolbar toolbar = findViewById(R.id.toolbarCertification);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.title_certification_requests);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        userRepository = new UserRepository(this);
        notificationRepository = new NotificationRepository(this);
        sessionManager = new SessionManager(this);

        int currentUserId = sessionManager.getUserId();
        User currentUser = userRepository.getUserById(currentUserId);

        // Seuls le fondateur ou Super admin qui peuvent valider / gérer les demandes de certification
        boolean isAuthorized = (currentUser != null && (userRepository.isSuperAdmin(currentUserId) || currentUser.isFondateur() || currentUserId == 1))
                || userRepository.isSuperAdmin(currentUserId);

        if (!isAuthorized) {
            Toasty.error(this, getString(R.string.cert_access_denied), Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        rvCertificationRequests = findViewById(R.id.rvCertificationRequests);
        tvEmptyCertification = findViewById(R.id.tvEmptyCertification);
        rvCertificationRequests.setLayoutManager(new LinearLayoutManager(this));

        adapter = new CertificationAdapter(requestsList, new OnCertificationActionListener() {
            @Override
            public void onApprove(Map<String, Object> req) {
                int targetUserId = getUserIdFromMap(req);
                String targetUserName = (String) req.get("userName");
                if (targetUserName == null || targetUserName.isEmpty()) targetUserName = getString(R.string.default_user);

                if (targetUserId > 0) {
                    userRepository.setUserVerified(targetUserId, true);
                    FirebaseDatabase.getInstance().getReference("certification_requests").child(String.valueOf(targetUserId)).removeValue();
                    notificationRepository.addNotification(targetUserId, sessionManager.getUserId(), "CERTIFICATION_APPROVED", "USER", targetUserId, getString(R.string.cert_notification_approved));
                    Toasty.success(CertificationActivity.this, getString(R.string.cert_approved_format, targetUserName), Toast.LENGTH_SHORT).show();
                    loadRequests();
                } else {
                    Toasty.error(CertificationActivity.this, getString(R.string.cert_invalid_user_id), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onReject(Map<String, Object> req) {
                int targetUserId = getUserIdFromMap(req);
                String targetUserName = (String) req.get("userName");
                if (targetUserName == null || targetUserName.isEmpty()) targetUserName = getString(R.string.default_user);

                if (targetUserId > 0) {
                    FirebaseDatabase.getInstance().getReference("certification_requests").child(String.valueOf(targetUserId)).removeValue();
                    notificationRepository.addNotification(targetUserId, sessionManager.getUserId(), "CERTIFICATION_REJECTED", "USER", targetUserId, getString(R.string.cert_notification_rejected));
                    Toasty.info(CertificationActivity.this, getString(R.string.cert_rejected_format, targetUserName), Toast.LENGTH_SHORT).show();
                    loadRequests();
                }
            }
        });

        rvCertificationRequests.setAdapter(adapter);
        loadRequests();
    }

    /**
     * Extrait l'ID utilisateur à partir d'une map de données de certification.
     */
    private int getUserIdFromMap(Map<String, Object> req) {
        Object uIdObj = req.get("userId");
        if (uIdObj instanceof Number) {
            return ((Number) uIdObj).intValue();
        }
        return 0;
    }

    /**
     * Charge et synchronise la liste des demandes de certification depuis Firebase.
     */
    private void loadRequests() {
        certRef = FirebaseDatabase.getInstance().getReference("certification_requests");
        certListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                requestsList.clear();
                for (DataSnapshot snap : snapshot.getChildren()) {
                    try {
                        Object val = snap.getValue();
                        Map<String, Object> map = new HashMap<>();
                        if (val instanceof Map) {
                            map.putAll((Map<String, Object>) val);
                        } else {
                            Long uIdLong = snap.child("userId").getValue(Long.class);
                            Integer uIdInt = snap.child("userId").getValue(Integer.class);
                            long uId = uIdLong != null ? uIdLong : (uIdInt != null ? uIdInt : 0L);
                            map.put("userId", uId);
                            map.put("userName", snap.child("userName").getValue(String.class));
                            map.put("userEmail", snap.child("userEmail").getValue(String.class));
                            map.put("fullNameOnDoc", snap.child("fullNameOnDoc").getValue(String.class));
                            map.put("docType", snap.child("docType").getValue(String.class));
                            map.put("docNumber", snap.child("docNumber").getValue(String.class));
                            map.put("rectoUri", snap.child("rectoUri").getValue(String.class));
                            map.put("versoUri", snap.child("versoUri").getValue(String.class));
                            map.put("selfieUri", snap.child("selfieUri").getValue(String.class));
                        }

                        int uId = getUserIdFromMap(map);
                        if (uId > 0) {
                            requestsList.add(map);
                        }
                    } catch (Exception e) {
                        android.util.Log.e("CertificationActivity", "Error parsing request: " + e.getMessage());
                    }
                }

                if (adapter != null) {
                    adapter.notifyDataSetChanged();
                }

                if (tvEmptyCertification != null) {
                    tvEmptyCertification.setVisibility(requestsList.isEmpty() ? View.VISIBLE : View.GONE);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toasty.error(CertificationActivity.this, getString(R.string.cert_loading_error_format, error.getMessage()), Toast.LENGTH_SHORT).show();
            }
        };
        certRef.addValueEventListener(certListener);
    }

    /**
     * Nettoie les écouteurs de base de données à la destruction de l'activité.
     */
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (certRef != null && certListener != null) {
            certRef.removeEventListener(certListener);
        }
    }

    interface OnCertificationActionListener {
        void onApprove(Map<String, Object> req);
        void onReject(Map<String, Object> req);
    }

    private static class CertificationAdapter extends RecyclerView.Adapter<CertificationAdapter.ViewHolder> {

        private final List<Map<String, Object>> list;
        private final OnCertificationActionListener listener;

        public CertificationAdapter(List<Map<String, Object>> list, OnCertificationActionListener listener) {
            this.list = list;
            this.listener = listener;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_certification_request, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            android.content.Context context = holder.itemView.getContext();
            Map<String, Object> req = list.get(position);
            String userName = (String) req.get("userName");
            if (userName == null || userName.isEmpty()) userName = context.getString(R.string.default_user);
            String fullName = (String) req.get("fullNameOnDoc");
            String docType = (String) req.get("docType");
            String docNumber = (String) req.get("docNumber");
            String rectoUri = (String) req.get("rectoUri");
            String versoUri = (String) req.get("versoUri");
            String selfieUri = (String) req.get("selfieUri");

            holder.tvCertReqUserName.setText(context.getString(R.string.cert_user_name_format, userName));
            holder.tvCertReqFullName.setText(context.getString(R.string.cert_full_name_format, fullName != null ? fullName : context.getString(R.string.cert_na)));
            holder.tvCertReqDocType.setText(context.getString(R.string.cert_doc_type_format, docType != null ? docType : context.getString(R.string.cert_na)));
            holder.tvCertReqDocNumber.setText(context.getString(R.string.cert_doc_number_format, docNumber != null ? docNumber : context.getString(R.string.cert_na)));

            // d) Recto du document
            if (rectoUri != null && !rectoUri.isEmpty()) {
                Glide.with(context)
                        .load(rectoUri)
                        .placeholder(android.R.drawable.ic_menu_gallery)
                        .into(holder.imgCertReqRecto);

                // Afficher le recto par défaut dans l'agrandisseur (imgCertGrandir)
                Glide.with(context)
                        .load(rectoUri)
                        .placeholder(android.R.drawable.ic_menu_gallery)
                        .into(holder.imgCertGrandir);
            } else {
                holder.imgCertReqRecto.setImageResource(android.R.drawable.ic_menu_gallery);
                if (holder.imgCertGrandir != null) {
                    holder.imgCertGrandir.setImageResource(android.R.drawable.ic_menu_gallery);
                }
            }

            // e) Verso du document
            if (versoUri != null && !versoUri.isEmpty()) {
                Glide.with(context)
                        .load(versoUri)
                        .placeholder(android.R.drawable.ic_menu_gallery)
                        .into(holder.imgCertReqVerso);
            } else {
                holder.imgCertReqVerso.setImageResource(android.R.drawable.ic_menu_gallery);
            }

            // f) Photo selfie du demandeur
            if (selfieUri != null && !selfieUri.isEmpty()) {
                Glide.with(context)
                        .load(selfieUri)
                        .placeholder(android.R.drawable.ic_menu_camera)
                        .into(holder.imgCertReqSelfie);
            } else {
                holder.imgCertReqSelfie.setImageResource(android.R.drawable.ic_menu_camera);
            }

            View.OnClickListener rectoClickListener = v -> {
                if (rectoUri != null && !rectoUri.isEmpty()) {
                    Glide.with(context).load(rectoUri).into(holder.imgCertGrandir);
                }
            };

            View.OnClickListener versoClickListener = v -> {
                if (versoUri != null && !versoUri.isEmpty()) {
                    Glide.with(context).load(versoUri).into(holder.imgCertGrandir);
                }
            };

            View.OnClickListener selfieClickListener = v -> {
                if (selfieUri != null && !selfieUri.isEmpty()) {
                    Glide.with(context).load(selfieUri).into(holder.imgCertGrandir);
                }
            };

            if (holder.layoutRecto != null) holder.layoutRecto.setOnClickListener(rectoClickListener);
            if (holder.imgCertReqRecto != null) holder.imgCertReqRecto.setOnClickListener(rectoClickListener);

            if (holder.layoutVerso != null) holder.layoutVerso.setOnClickListener(versoClickListener);
            if (holder.imgCertReqVerso != null) holder.imgCertReqVerso.setOnClickListener(versoClickListener);

            if (holder.layoutSelfie != null) holder.layoutSelfie.setOnClickListener(selfieClickListener);
            if (holder.imgCertReqSelfie != null) holder.imgCertReqSelfie.setOnClickListener(selfieClickListener);

            holder.btnApproveCert.setOnClickListener(v -> {
                if (listener != null) listener.onApprove(req);
            });

            holder.btnRejectCert.setOnClickListener(v -> {
                if (listener != null) listener.onReject(req);
            });
        }



        @Override
        public int getItemCount() {
            return list.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvCertReqUserName, tvCertReqFullName, tvCertReqDocType, tvCertReqDocNumber;
            ImageView imgCertReqRecto, imgCertReqVerso, imgCertReqSelfie, imgCertGrandir;
            View layoutRecto, layoutVerso, layoutSelfie;
            Button btnApproveCert, btnRejectCert;

            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvCertReqUserName = itemView.findViewById(R.id.tvCertReqUserName);
                tvCertReqFullName = itemView.findViewById(R.id.tvCertReqFullName);
                tvCertReqDocType = itemView.findViewById(R.id.tvCertReqDocType);
                tvCertReqDocNumber = itemView.findViewById(R.id.tvCertReqDocNumber);
                imgCertReqRecto = itemView.findViewById(R.id.imgCertReqRecto);
                imgCertReqVerso = itemView.findViewById(R.id.imgCertReqVerso);
                imgCertReqSelfie = itemView.findViewById(R.id.imgCertReqSelfie);
                imgCertGrandir = itemView.findViewById(R.id.imgCertGrandir);
                layoutRecto = itemView.findViewById(R.id.layout_recto);
                layoutVerso = itemView.findViewById(R.id.layout_verso);
                layoutSelfie = itemView.findViewById(R.id.layout_selfie);
                btnApproveCert = itemView.findViewById(R.id.btnApproveCert);
                btnRejectCert = itemView.findViewById(R.id.btnRejectCert);
            }
        }
    }
}
