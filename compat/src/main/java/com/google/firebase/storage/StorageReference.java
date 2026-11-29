package com.google.firebase.storage;

import android.net.Uri;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;

public final class StorageReference {

    public StorageReference child(String path) {
        return this;
    }

    public Task<Uri> getDownloadUrl() {
        return Tasks.forException(new Exception("Firebase Storage indisponible"));
    }
}
