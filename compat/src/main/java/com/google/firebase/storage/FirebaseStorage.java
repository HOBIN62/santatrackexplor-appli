package com.google.firebase.storage;



/** Remplaçant : aucune image distante n'est disponible, la tâche échoue toujours. */
public final class FirebaseStorage {

    private static final FirebaseStorage INSTANCE = new FirebaseStorage();

    public static FirebaseStorage getInstance() {
        return INSTANCE;
    }

    public StorageReference getReference() {
        return new StorageReference();
    }
}
