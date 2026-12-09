package com.splitbill.repository;

import com.splitbill.model.BillGroup;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;

/** In-memory store. Swap for a JPA repository without touching the service layer. */
@Repository
public class GroupRepository {
    private final Map<UUID, BillGroup> groups = new ConcurrentHashMap<>();

    public BillGroup save(BillGroup group) {
        groups.put(group.getId(), group);
        return group;
    }

    public Optional<BillGroup> findById(UUID id) {
        return Optional.ofNullable(groups.get(id));
    }
}
