package com.example.chargespot;

import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;

public class SavedCardsActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_saved_cards);

        ListView cardsList = findViewById(R.id.savedCardsList);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            finish();
            return;
        }

        FirebaseFirestore.getInstance()
                .collection("drivers")
                .document(user.getUid())
                .collection("savedCards")
                .get()
                .addOnSuccessListener(snapshot -> {
                    ArrayList<String> cards = new ArrayList<>();

                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        String lastFour = document.getString("lastFour");
                        if (lastFour != null && lastFour.matches("[0-9]{4}")) {
                            cards.add("•••• " + lastFour);
                        }
                    }

                    cardsList.setAdapter(new ArrayAdapter<>(
                            this, android.R.layout.simple_list_item_1, cards));
                    cardsList.setEmptyView(findViewById(R.id.emptySavedCards));
                    cardsList.setOnItemClickListener((parent, view, position, id) -> {
                        String selectedCardLabel = cards.get(position);

                        android.content.Intent result = new android.content.Intent();
                        result.putExtra("selectedCardLabel", selectedCardLabel);
                        setResult(RESULT_OK, result);
                        finish();
                    });
                })
                .addOnFailureListener(error ->
                        Toast.makeText(this, "Could not load saved cards.",
                                Toast.LENGTH_LONG).show());
    }
}