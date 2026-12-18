package td.teladoum.baobab.helpers;

import android.content.Context;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;

import androidx.appcompat.app.AlertDialog;

import java.util.ArrayList;
import java.util.List;

import td.teladoum.baobab.R;

/**
 * Helper pour la gestion des pays, indicatifs téléphoniques,
 * dialogue de sélection avec recherche intégrée et validation stricte des numéros locaux.
 */
public class CountryPhoneHelper {

    public static class Country {
        public String name;
        public String code;
        public int localDigits;

        public Country(String name, String code, int localDigits) {
            this.name = name;
            this.code = code;
            this.localDigits = localDigits;
        }

        @Override
        @androidx.annotation.NonNull
        public String toString() {
            return name + " (" + code + ")";
        }
    }

    public static List<Country> getCountries() {
        List<Country> list = new ArrayList<>();
        // Afrique
        list.add(new Country("Tchad", "+235", 8));
        list.add(new Country("Cameroun", "+237", 9));
        list.add(new Country("Côte d'Ivoire", "+225", 10));
        list.add(new Country("Sénégal", "+221", 9));
        list.add(new Country("Mali", "+223", 8));
        list.add(new Country("Burkina Faso", "+226", 8));
        list.add(new Country("Niger", "+227", 8));
        list.add(new Country("Congo", "+242", 9));
        list.add(new Country("RDC", "+243", 9));
        list.add(new Country("Algérie", "+213", 9));
        list.add(new Country("Maroc", "+212", 9));
        list.add(new Country("Tunisie", "+216", 8));
        list.add(new Country("Bénin", "+229", 8));
        list.add(new Country("Togo", "+228", 8));
        list.add(new Country("Gabon", "+241", 7));
        list.add(new Country("Guinée", "+224", 9));
        list.add(new Country("Madagascar", "+261", 9));
        list.add(new Country("Mauritanie", "+222", 8));
        list.add(new Country("Maurice", "+230", 7));
        list.add(new Country("Rwanda", "+250", 9));
        list.add(new Country("Afrique du Sud", "+27", 9));
        list.add(new Country("Égypte", "+20", 10));
        list.add(new Country("Nigéria", "+234", 10));
        list.add(new Country("Ghana", "+233", 9));
        list.add(new Country("Kenya", "+254", 9));
        list.add(new Country("Angola", "+244", 9));
        list.add(new Country("Burundi", "+257", 8));
        list.add(new Country("Djibouti", "+253", 8));
        list.add(new Country("Érythrée", "+291", 7));
        list.add(new Country("Éthiopie", "+251", 9));
        list.add(new Country("Gambie", "+220", 7));
        list.add(new Country("Guinée-Bissau", "+245", 7));
        list.add(new Country("Guinée équatoriale", "+240", 9));
        list.add(new Country("Liberia", "+231", 7));
        list.add(new Country("Libye", "+218", 9));
        list.add(new Country("Malawi", "+265", 9));
        list.add(new Country("Mozambique", "+258", 9));
        list.add(new Country("Namibie", "+264", 9));
        list.add(new Country("Ouganda", "+256", 9));
        list.add(new Country("République centrafricaine", "+236", 8));
        list.add(new Country("Seychelles", "+248", 7));
        list.add(new Country("Sierra Leone", "+232", 8));
        list.add(new Country("Somalie", "+252", 8));
        list.add(new Country("Soudan", "+249", 9));
        list.add(new Country("Soudan du Sud", "+211", 9));
        list.add(new Country("Tanzanie", "+255", 9));
        list.add(new Country("Zambie", "+260", 9));
        list.add(new Country("Zimbabwe", "+263", 9));

        // Europe
        list.add(new Country("France", "+33", 9));
        list.add(new Country("Belgique", "+32", 9));
        list.add(new Country("Suisse", "+41", 9));
        list.add(new Country("Allemagne", "+49", 10));
        list.add(new Country("Royaume-Uni", "+44", 10));
        list.add(new Country("Italie", "+39", 9));
        list.add(new Country("Espagne", "+34", 9));
        list.add(new Country("Portugal", "+351", 9));
        list.add(new Country("Pays-Bas", "+31", 9));
        list.add(new Country("Luxembourg", "+352", 9));
        list.add(new Country("Autriche", "+43", 10));
        list.add(new Country("Pologne", "+48", 9));
        list.add(new Country("Suède", "+46", 9));
        list.add(new Country("Norvège", "+47", 8));
        list.add(new Country("Danemark", "+45", 8));
        list.add(new Country("Finlande", "+358", 9));
        list.add(new Country("Irlande", "+353", 9));
        list.add(new Country("Grèce", "+30", 10));
        list.add(new Country("Turquie", "+90", 10));
        list.add(new Country("Russie", "+7", 10));
        list.add(new Country("Ukraine", "+380", 9));
        list.add(new Country("Roumanie", "+40", 9));

        // Amériques
        list.add(new Country("Canada", "+1", 10));
        list.add(new Country("États-Unis", "+1", 10));
        list.add(new Country("Brésil", "+55", 11));
        list.add(new Country("Mexique", "+52", 10));
        list.add(new Country("Argentine", "+54", 10));
        list.add(new Country("Chili", "+56", 9));
        list.add(new Country("Colombie", "+57", 10));
        list.add(new Country("Pérou", "+51", 9));
        list.add(new Country("Venezuela", "+58", 10));

        // Asie & Moyen-Orient
        list.add(new Country("Chine", "+86", 11));
        list.add(new Country("Inde", "+91", 10));
        list.add(new Country("Japon", "+81", 10));
        list.add(new Country("Corée du Sud", "+82", 10));
        list.add(new Country("Émirats arabes unis", "+971", 9));
        list.add(new Country("Arabie saoudite", "+966", 9));
        list.add(new Country("Israël", "+972", 9));
        list.add(new Country("Liban", "+961", 8));
        list.add(new Country("Qatar", "+974", 8));
        list.add(new Country("Vietnam", "+84", 9));
        list.add(new Country("Thaïlande", "+66", 9));
        list.add(new Country("Singapour", "+65", 8));
        list.add(new Country("Malaisie", "+60", 9));
        list.add(new Country("Indonésie", "+62", 10));
        list.add(new Country("Philippines", "+63", 10));
        list.add(new Country("Pakistan", "+92", 10));
        list.add(new Country("Bangladesh", "+880", 10));

        // Océanie
        list.add(new Country("Australie", "+61", 9));
        list.add(new Country("Nouvelle-Zélande", "+64", 9));

        return list;
    }

    public interface OnCountrySelectedListener {
        void onSelected(Country country);
    }

    public static void showCountrySelectorDialog(Context context, OnCountrySelectedListener listener) {
        List<Country> allCountries = getCountries();
        List<Country> filteredCountries = new ArrayList<>(allCountries);

        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(32, 16, 32, 16);

        EditText etSearch = new EditText(context);
        etSearch.setHint(context.getString(R.string.hint_search_country));
        etSearch.setInputType(InputType.TYPE_CLASS_TEXT);
        etSearch.setPadding(16, 16, 16, 16);
        layout.addView(etSearch);

        ListView listView = new ListView(context);
        ArrayAdapter<Country> adapter = new ArrayAdapter<>(context, android.R.layout.select_dialog_item, filteredCountries);
        listView.setAdapter(adapter);
        layout.addView(listView);

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(context.getString(R.string.select_country_title))
                .setView(layout)
                .setNegativeButton(context.getString(R.string.cancel), null)
                .create();

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String query = s.toString().toLowerCase().trim();
                filteredCountries.clear();
                if (query.isEmpty()) {
                    filteredCountries.addAll(allCountries);
                } else {
                    for (Country c : allCountries) {
                        if (c.name.toLowerCase().contains(query) || c.code.contains(query)) {
                            filteredCountries.add(c);
                        }
                    }
                }
                adapter.notifyDataSetChanged();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        listView.setOnItemClickListener((parent, view, position, id) -> {
            Country selected = filteredCountries.get(position);
            dialog.dismiss();
            if (listener != null) {
                listener.onSelected(selected);
            }
        });

        dialog.show();
    }

    public static Country detectCountryFromInput(String input) {
        if (input == null) return null;
        String clean = input.trim();
        if (clean.startsWith("00")) {
            clean = "+" + clean.substring(2);
        }
        
        List<Country> sortedCountries = new ArrayList<>(getCountries());
        sortedCountries.sort((a, b) -> Integer.compare(b.code.length(), a.code.length()));

        for (Country c : sortedCountries) {
            String codeDigits = c.code.replace("+", "");
            if (clean.startsWith(c.code) || clean.startsWith(codeDigits)) {
                return c;
            }
        }

        String cleanDigits = clean.replace("+", "");
        for (Country c : sortedCountries) {
            String codeDigits = c.code.replace("+", "");
            if (codeDigits.startsWith(cleanDigits) || cleanDigits.startsWith(codeDigits)) {
                return c;
            }
        }

        if (cleanDigits.matches("^[2679][0-9]{0,7}$")) {
            for (Country c : getCountries()) {
                if (c.code.equals("+235")) return c;
            }
        }

        return null;
    }

    public static boolean validateLocalNumber(String localNumber, int expectedDigits) {
        if (localNumber == null) return false;
        String clean = localNumber.replaceAll("[^0-9]", "");
        return clean.length() == expectedDigits;
    }
}
