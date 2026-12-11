package com.example.chargespot;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.Source;
import com.google.firebase.firestore.Query;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class BackupManager {

    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    private static final String[] COLLECTIONS = {
            "stations",
            "reservations",
            "sessions",
            "historicalRecords",
            "payments",
            "drivers"
    };

    public BackupManager() {
        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();
    }

    public Task<Boolean> isAdmin() {

        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            return Tasks.forResult(false);
        }

        return db.collection("admins")
                .document(user.getUid())
                .get(Source.SERVER)
                .onSuccessTask(document ->
                        Tasks.forResult(document.exists()));
    }

    private Map<String, Object> selectFields(
            Map<?, ?> source, String... fields) {

        Map<String, Object> result = new HashMap<>();

        if (source == null) {
            return result;
        }

        for (String field : fields) {
            if (source.containsKey(field)) {
                Object value = source.get(field);

                if (value == null
                        || value instanceof String
                        || value instanceof Number
                        || value instanceof Boolean
                        || value instanceof com.google.firebase.Timestamp) {

                    result.put(field, value);
                }
            }
        }

        return result;
    }

    private Map<String, Object> stationFields(Map<?, ?> data) {

        return selectFields(data,
                "name", "available", "connectorType",
                "latitude", "longitude", "pricePerKwh",
                "status", "chargingType", "pticePerKwh");
    }

    private Map<String, Object> prepareData(
            String collection, Map<String, Object> data) {

        switch (collection) {

            case "stations":
            case "chargers":
                return stationFields(data);

            case "reservations":
                return selectFields(data,
                        "chargerId", "createdAt", "date",
                        "driverId", "endTime", "startTime",
                        "stationId", "status");

            case "sessions":
                return selectFields(data,
                        "chargerId", "cost", "driverId",
                        "endedAt", "energyKwh", "pricePerKwh",
                        "reservationId", "startedAt",
                        "stationId", "status");

            case "payments":
                return selectFields(data,
                        "amount", "createdAt", "driverId",
                        "paymentMethod", "sessionId", "status");

            case "historicalRecords":

                Map<String, Object> history =
                        selectFields(data,
                                "chargerId", "newStatus",
                                "oldStatus", "stationId",
                                "timestamp", "type",
                                "action", "stationName");

                for (String field :
                        new String[]{"oldData", "newData"}) {

                    if (data.containsKey(field)) {

                        Object value = data.get(field);

                        if (value instanceof Map) {

                            history.put(field,
                                    stationFields((Map<?, ?>) value));

                        } else if (value == null) {

                            history.put(field, null);
                        }
                    }
                }

                return history;

            case "drivers":

                Map<String, Object> driver = new HashMap<>();

                Object vehicle = data.get("vehicle");

                if (vehicle instanceof Map) {

                    driver.put("vehicle",
                            selectFields((Map<?, ?>) vehicle,
                                    "batteryCapacity",
                                    "connectorType"));
                }

                return driver;

            default:
                throw new IllegalArgumentException(
                        "Unsupported collection");
        }
    }

    private Task<Void> writeAndVerify(
            DocumentReference destination,
            Map<String, Object> data,
            boolean verify) {

        return destination.set(data)
                .onSuccessTask(unused -> {

                    if (!verify) {
                        return Tasks.forResult(null);
                    }

                    return destination.get(Source.SERVER)
                            .onSuccessTask(document -> {

                                if (!document.exists()
                                        || !data.equals(document.getData())) {

                                    return Tasks.forException(
                                            new IllegalStateException(
                                                    "Data verification failed"));
                                }

                                return Tasks.forResult(null);
                            });
                });
    }

    private Task<Integer> copyCollection(
            CollectionReference source,
            CollectionReference destination,
            boolean restoring) {

        return source.get(Source.SERVER)
                .onSuccessTask(snapshot -> {

                    List<Task<Void>> writes = new ArrayList<>();

                    for (DocumentSnapshot document :
                            snapshot.getDocuments()) {

                        Map<String, Object> data =
                                restoring
                                        ? document.getData()
                                        : prepareData(
                                        source.getId(),
                                        document.getData());

                        writes.add(writeAndVerify(
                                destination.document(document.getId()),
                                data,
                                restoring));
                    }

                    return Tasks.whenAll(writes)
                            .onSuccessTask(unused ->
                                    Tasks.forResult(snapshot.size()));
                });
    }

    private Task<Integer> copyChargers(
            CollectionReference sourceStations,
            CollectionReference destinationStations,
            boolean restoring) {

        return sourceStations.get(Source.SERVER)
                .onSuccessTask(stations -> {

                    List<Task<Integer>> tasks = new ArrayList<>();

                    for (DocumentSnapshot station :
                            stations.getDocuments()) {

                        tasks.add(copyCollection(
                                station.getReference()
                                        .collection("chargers"),

                                destinationStations
                                        .document(station.getId())
                                        .collection("chargers"),

                                restoring));
                    }

                    return Tasks.whenAll(tasks)
                            .onSuccessTask(unused -> {

                                int count = 0;

                                for (Task<Integer> task : tasks) {
                                    count += task.getResult();
                                }

                                return Tasks.forResult(count);
                            });
                });
    }

    public Task<Void> createBackup() {

        return isAdmin().onSuccessTask(allowed -> {

            FirebaseUser user = auth.getCurrentUser();

            if (!allowed || user == null) {
                return Tasks.forException(
                        new SecurityException("Access denied"));
            }

            String adminId = user.getUid();

            DocumentReference backupRef =
                    db.collection("systemBackups").document();

            Map<String, Task<Integer>> tasks = new HashMap<>();

            for (String collection : COLLECTIONS) {

                tasks.put(collection, copyCollection(
                        db.collection(collection),
                        backupRef.collection(collection),
                        false));
            }

            tasks.put("chargers", copyChargers(
                    db.collection("stations"),
                    backupRef.collection("stations"),
                    false));

            return Tasks.whenAll(tasks.values())
                    .onSuccessTask(unused -> {

                        Map<String, Object> counts = new HashMap<>();

                        for (String collection : tasks.keySet()) {

                            counts.put(collection,
                                    tasks.get(collection).getResult());
                        }

                        Map<String, Object> backup = new HashMap<>();

                        backup.put("createdAt",
                                FieldValue.serverTimestamp());

                        backup.put("createdBy", adminId);
                        backup.put("schemaVersion", 3);
                        backup.put("status", "Completed");
                        backup.put("counts", counts);

                        return backupRef.set(backup);
                    });
        });
    }

    public Task<Void> restoreBackup() {

        return isAdmin().onSuccessTask(allowed -> {

            if (!allowed) {
                return Tasks.forException(
                        new SecurityException("Access denied"));
            }

            return db.collection("systemBackups")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(1)
                    .get(Source.SERVER)
                    .onSuccessTask(snapshot -> {

                        if (snapshot.isEmpty()) {
                            return Tasks.forException(
                                    new IllegalStateException(
                                            "No backup available"));
                        }

                        DocumentSnapshot backup =
                                snapshot.getDocuments().get(0);

                        Long version = backup.getLong("schemaVersion");

                        if (version == null || version != 3L
                                || !"Completed".equals(
                                backup.getString("status"))) {

                            return Tasks.forException(
                                    new IllegalStateException(
                                            "Create a new backup first"));
                        }

                        DocumentReference source =
                                backup.getReference();

                        DocumentReference recovery =
                                db.collection("recoveryTests").document();

                        Map<String, Task<Integer>> tasks =
                                new HashMap<>();

                        for (String collection : COLLECTIONS) {

                            tasks.put(collection, copyCollection(
                                    source.collection(collection),
                                    recovery.collection(collection),
                                    true));
                        }

                        tasks.put("chargers", copyChargers(
                                source.collection("stations"),
                                recovery.collection("stations"),
                                true));

                        return Tasks.whenAll(tasks.values())
                                .onSuccessTask(unused -> {

                                    Object expected = backup.get("counts");

                                    if (!(expected instanceof Map)) {

                                        return Tasks.forException(
                                                new IllegalStateException(
                                                        "Missing backup counts"));
                                    }

                                    Map<?, ?> expectedCounts =
                                            (Map<?, ?>) expected;

                                    Map<String, Object> actualCounts =
                                            new HashMap<>();

                                    for (String collection : tasks.keySet()) {

                                        int actual =
                                                tasks.get(collection)
                                                        .getResult();

                                        Object expectedCount =
                                                expectedCounts.get(collection);

                                        if (!(expectedCount instanceof Number)
                                                || ((Number) expectedCount)
                                                .longValue() != actual) {

                                            return Tasks.forException(
                                                    new IllegalStateException(
                                                            "Recovery count mismatch"));
                                        }

                                        actualCounts.put(collection, actual);
                                    }

                                    Map<String, Object> result =
                                            new HashMap<>();

                                    result.put("backupId", backup.getId());

                                    result.put("restoredAt",
                                            FieldValue.serverTimestamp());

                                    result.put("counts", actualCounts);
                                    result.put("verified", true);
                                    result.put("status", "Restored");

                                    return recovery.set(result);
                                });
                    });
        });
    }
}

