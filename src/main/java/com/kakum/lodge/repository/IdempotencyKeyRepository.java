package com.kakum.lodge.repository;

import com.kakum.lodge.model.IdempotencyRecord;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Idempotency records by key. Expiry is decided by the caller, not here. */
@Repository
public class IdempotencyKeyRepository {

    private final Map<String, IdempotencyRecord> store = new ConcurrentHashMap<>();

    public Optional<IdempotencyRecord> findByKey(String key) {
        return Optional.ofNullable(store.get(key));
    }

    /** @throws IllegalStateException if a record with this key is already stored */
    public void save(IdempotencyRecord record) {
        IdempotencyRecord earlier = store.putIfAbsent(record.key(), record);
        if (earlier != null) {
            throw new IllegalStateException("A record for this key is already stored");
        }
    }

    /** Removes the record only if it is still the one stored under its key. */
    public void remove(IdempotencyRecord record) {
        store.remove(record.key(), record);
    }
}
