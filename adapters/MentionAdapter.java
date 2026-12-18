package td.teladoum.baobab.adapters;

import android.content.Context;
import android.widget.ArrayAdapter;

import java.util.List;

import td.teladoum.baobab.models.MentionUser;

public class MentionAdapter extends ArrayAdapter<MentionUser> {
    public MentionAdapter(Context context, List<MentionUser> users) {
        super(context, android.R.layout.simple_dropdown_item_1line, users);
    }
}
