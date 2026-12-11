package com.example.chargespot;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;

import java.util.concurrent.TimeUnit;

public class BackupWorker extends Worker {

    public BackupWorker(
            @NonNull Context context,
            @NonNull WorkerParameters workerParams) {

        super(context, workerParams);
    }

    @NonNull
    @Override
    public Result doWork() {

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            return Result.success();
        }

        try {

            BackupManager manager = new BackupManager();

            boolean isAdmin = Tasks.await(
                    manager.isAdmin(), 30, TimeUnit.SECONDS);

            if (!isAdmin) {
                return Result.success();
            }

            Tasks.await(
                    manager.createBackup(), 60, TimeUnit.SECONDS);

            return Result.success();

        } catch (Exception e) {

            return Result.retry();
        }
    }
}
