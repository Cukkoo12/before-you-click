package com.cukkoo.beforeyouclick.client.preview;

final class SnapshotRevisionTracker {
    private Object snapshot;
    private long revision;

    long update(Object requestedSnapshot) {
        if (snapshot != requestedSnapshot) {
            snapshot = requestedSnapshot;
            revision++;
        }
        return revision;
    }

    long revision() {
        return revision;
    }

    void clear() {
        snapshot = null;
        revision = 0L;
    }
}
